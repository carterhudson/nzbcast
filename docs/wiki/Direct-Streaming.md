# Direct Streaming

The server plays a release straight from a Usenet provider: no download client, no WebDAV mount, nothing written
to disk. The streaming code is a separate library, [usenet-kotlin](https://github.com/carterhudson/usenet-kotlin),
published as two modules: `usenet-core` (`io.github.carterhudson.usenet`) and `usenet-ktor`. The server builds it
from a checkout beside its own. It is the best-tested part of the project.

The library's public surface is small: `NntpServer`, `Nzb`, `UsenetClient`, `UsenetFile`, `OpenResult` and
`DeadReason`, plus `StreamRegistry` and `streamRoutes` in `usenet-ktor`. Everything else below is `internal`.

## Pieces

| Type | Job |
|---|---|
| `Nzb`, `NzbFile`, `NzbSegment` | Parse the indexer's NZB: posted files, each a list of articles (message id, number, encoded size). A file's name comes from the quoted part of its subject. |
| `NntpConnection` | One logged-in connection: `AUTHINFO USER`/`PASS`, `STAT <id>` (does the article exist), `BODY <id>` (fetch it). TLS unless the port is 119. Blocking and not thread-safe. |
| `NntpPool` | Up to `NntpServer.connections` connections (the server's `USENET_CONNECTIONS`), opened on demand and reused. A failed connection is closed; a reused one that fails is retried once on a fresh connection, since providers drop idle ones. |
| `Yenc` | Decodes yEnc article bodies (`=ybegin`, `=ypart`, `=yend`) into a `YencPart`: bytes, their offset, and the whole file's size. |
| `Rar` | Just enough of RAR 4 and RAR 5 to find a stored video's slice in each volume |
| `PostedFile` | One posted file. Every article but the last decodes to the same size, so a byte offset maps straight to an article. |
| `VideoPiece`, `UsenetFile` | A video as an ordered list of pieces: one for a plain post, one per volume for a RAR set |
| `UsenetClient` | Opens a release and returns any byte range of an opened file as a `Flow<ByteArray>` |
| `StreamRegistry` | `usenet-ktor`: keeps opened files by a random id |
| `streamRoutes` | `usenet-ktor`: `GET /stream/{id}` with `Range` support, so mpv can seek |

## Opening a release

`UsenetClient.open(nzb)` returns `Ready(file)`, `Dead(reason)` or `Unavailable(cause)`. `reason` is a
`DeadReason`: `MissingArticles`, `NoVideo`, `CompressedRar`, `EncryptedRar` or `Incomplete(haveBytes, needBytes)`.
The server registers a ready file in its `StreamRegistry` and hands mpv the `/stream/{id}` URL.

1. **Health check.** Twenty articles, spread evenly across the whole release, are checked with `STAT` in
   parallel. Any missing article means the release was taken down or never fully propagated: `Dead`, in about a
   second, before mpv is ever started.
2. **Plain video.** If the release posts a video file directly (`.mkv`, `.mp4` and similar), the largest one is
   the stream. Its first article's yEnc header gives the file size and the article size.
3. **RAR volumes.** Otherwise the volumes are put in order (`name.part01.rar`, or `name.rar` then `name.r00`,
   `name.r01`, ...) and the first article of each is downloaded in parallel. Each volume's file header gives the
   offset and length of its slice of the video. The release streams only if every volume stores (does not
   compress) the video, nothing is encrypted, each slice fits inside its volume, and the slices add up to the
   video's unpacked size.
4. **Anything else is `Dead`.** A compressed or encrypted RAR cannot be streamed, and short volumes mean the
   release is incomplete. Marking these dead lets the next release be tried at once.

Connection failures, timeouts and malformed articles are `Unavailable`: they say nothing about the release, so
it stays eligible.

## Serving bytes

mpv asks for a byte range. `chunks()` maps the range onto the video's pieces and then onto article slices:
article `i` of a posted file holds bytes `i * partSize` up to the next article. `bytes()` keeps a window of
article downloads in flight ahead of the one being emitted (`readAhead`, eight by default), so playback does not
wait on each round trip. Each article is decoded and only the needed slice is emitted; `streamRoutes` writes each
one to the response as it arrives. Cancelling the collector, as happens when mpv closes the connection, stops the
downloads.

A malformed `Range` header serves the whole file. Seeking is a new request with a new range, so the window
restarts at the new position.

## Limits

- Registered files live in the `StreamRegistry` for the server's lifetime. Each is a few kilobytes of article ids.
- Releases whose file names are obfuscated, with no video or RAR name in the NZB, are treated as dead.
  Recovering the real names would need the release's Parity Archive version 2 (PAR2) files.
- No transcoding or remuxing: mpv plays the original file.
