# Release Selection

How the server turns "play this episode" into one release that streams. Source:
`server/src/main/kotlin/nzbcast/server/sources` and `playback`.

## Searching the indexer

The indexer is any Newznab indexer. Newznab is the search interface most Usenet indexers offer: an HTTP API that answers in RSS XML.

- **Movies** are searched by Internet Movie Database (IMDb) id: `t=movie&imdbid=...`.
- **Episodes** are searched by TheTVDB (TVDB) id, season and episode: `t=tvsearch&tvdbid=...&season=...&ep=...`.
- Both ids come from the `external_ids` of The Movie Database (TMDB).
- **Anime** gets a second, free-text search for the show's name and the episode's absolute number. Long-running
  anime is released as "Show - 1100" or `S22E1100`, which a season and episode search misses. Only results whose
  names really mean that episode are kept (season and episode, or the absolute number after a dash), and batches
  ("01-12", "Batch") are dropped. Specials (season 0) have no absolute number.
- Results are cached for ten minutes per movie or episode, so the TV app can search ahead before Play is pressed.

## Filtering

Releases that are not one video are dropped: whole discs (release tags such as `DVD9`, `ISO`, `BDMV` and `BD25`), box sets, trilogies
and collections.

Releases dubbed into another language are dropped. A release counts as dubbed when its name carries another
listed language's tag (`FRENCH`, `GERMAN`, `iTALiAN` and so on) or an unlisted foreign tag (`NORDiC`, `VOSTFR`,
`SUBFRENCH`), unless it also carries the chosen language's tag or `MULTi` or `DUAL`.

## Ranking

The remaining releases are sorted by, in order:

1. **Not failed before.** Releases that failed to play rank last (see below).
2. **Language.** Tagged with the chosen language only, then multi-language (`MULTi`, `DUAL`), then untagged.
   Untagged releases count as the chosen language when it is English, since they usually are.
3. **Resolution.** 1080p first, because it streams reliably; then 2160p (4K); then 720p; then unknown.
4. **Age.** Newest first, because older posts are likelier to have lost articles to takedowns.

The Sources screen on the TV shows this list, so a release can be picked by hand.

## Racing releases

`PlaybackService.play()` builds its candidates: the source picked by hand, if any; otherwise the preferred source
(the release a resume point was saved on) followed by the ranked list, skipping known failures, at most 20.

`firstSuccess()` then runs the attempts:

- Three releases are tried at once, in rank order. Each attempt fetches the release's NZB and opens it (see
  [Direct Streaming](Direct-Streaming.md)).
- When an attempt fails, the next candidate starts, for up to three minutes in total. Dead releases usually fail
  within seconds, so a time budget finds a working release faster than a fixed number of tries.
- When a lower-ranked release opens first, better-ranked attempts still running get ten more seconds to open.
  The best one that opens wins, and the others are cancelled.

## Remembering failures

A release is marked failed only when it can never play: missing articles, or packed in a way that cannot stream.
A timeout or an unreachable indexer or provider says nothing about the release, so it stays eligible. Failures
are stored by the indexer's guid (globally unique identifier) in the `failed_release` table, so they rank last
even after a restart.

During playback, the TV app reports a stall (the picture stands still, unpaused, for 30 seconds) by sending the
release as `failedSourceId` with its next `POST /play`. The server marks it failed, and the TV app resumes the next
release from the same spot. A stalled release is never the preferred source again.

## Languages

`NZBCAST_LANGUAGE` chooses English, French, German, Italian, Spanish, Portuguese, Dutch, Polish, Russian,
Czech, Hungarian, Turkish or Hindi. It picks and ranks releases, and gives mpv its preferred audio track codes: the two- and three-letter codes of the International Organization for Standardization (ISO)
standards 639-1 and 639-2, as files tag their tracks.

Subtitles are off by default except forced ones (signs, and dialogue in another language).
`NZBCAST_SUBTITLES=always` turns them on in `NZBCAST_SUBTITLE_LANGUAGE`. Anime ignores both settings: it
plays in Japanese with subtitles on in the subtitle language.

The TV app also remembers the audio and subtitle languages chosen in the player for each title, so the next
episode starts with the same choice. It stores languages, not track numbers, because each release numbers its
own tracks.
