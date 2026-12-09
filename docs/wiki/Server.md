# Server

A Ktor server, on its coroutine-based I/O (CIO) engine, on port 8700, wired with Koin, storing the user's library in SQLite through Exposed.
Source: `server/src/main/kotlin/slothstream/server`.

## Routes

| Route | Purpose |
|---|---|
| `GET /health` | `ok`, or `unconfigured` while required settings are missing. `unconfigured` sends the TV app to its Settings screen. |
| `GET /home` | Home's rows: Continue watching, My List, Trending movies, Trending TV, Popular anime |
| `GET /search?q=` | Movies and shows matching a query (The Movie Database (TMDB) multi search, people dropped) |
| `GET /titles/{type}/{tmdbId}` | A title's detail: facts, ratings, seasons, logo, recommendations, resume point |
| `GET /shows/{tmdbId}/seasons/{season}` | One season's episodes, with watched marks and progress |
| `POST /sources` | The ranked releases for a movie or episode |
| `POST /play` | Find a release that plays and return its stream address |
| `GET /stream/{id}` | The video bytes of an opened release, with HTTP byte ranges |
| `POST /progress` | Where playback of a target stopped |
| `POST /watched`, `POST /watched/series` | Mark an item, a season or a whole show watched or unwatched |
| `PUT /my-list`, `DELETE /my-list/{type}/{tmdbId}` | Add to and remove from My List |
| `DELETE /continue-watching/{type}/{tmdbId}` | Hide a title from Continue watching |
| `GET /settings`, `POST /settings` | The settings form |
| `GET /remote`, `POST /remote/query`, `GET /remote/query` | The phone remote page, and the TV's long poll for what was typed |

Services return an `Outcome` (`Ok` or `Unavailable(service, reason)`) instead of throwing. Routes turn
`Unavailable` into `502` naming the upstream service, so no exception from TMDB, the indexer or the provider
reaches a client as a stack trace.

## Catalog

`catalog/` talks to TMDB and, optionally, Open Movie Database (OMDb).

- **Rows.** Trending movies and TV come from TMDB's trending endpoints. TMDB has no anime category, so "Popular
  anime" is a discover query for Japanese animated series (genre 16, original language `ja`).
- **Detail in one call.** A title's detail asks TMDB for `external_ids`, `recommendations` and `images` in the
  same request (`append_to_response`). The Internet Movie Database (IMDb) id feeds OMDb; the recommendations become "More like this";
  the images give the title logo.
- **Ratings.** OMDb supplies the Rotten Tomatoes critics score and IMDb rating by IMDb id. TMDB's own vote
  average is shown as the audience score. Without an OMDb key, titles show TMDB's score only.
- **Logos.** The logo is the English one, else one with no language. TMDB stores some logos as SVG, which Skia
  cannot decode, so the path's `.svg` is swapped for `.png`, which TMDB renders on request.
- **Seasons.** TMDB's season 0 ("Specials") and empty seasons are listed after the regular seasons, never first.

## Library

`library/` keeps the user's own data in one SQLite file (`~/.local/share/slothstream/library.db`, or
`SLOTHSTREAM_DATA_DIR`).

| Table | Holds |
|---|---|
| `progress` | One row per movie or episode played: position, duration, release, watched flag, time. Movies use season and episode 0. |
| `my_list` | Saved titles, with name, year and poster so the row needs no TMDB call |
| `continue_hidden` | Titles removed from Continue watching. Progress newer than the hide brings a title back. |
| `failed_release` | Releases that cannot play, by indexer guid, so they rank last even after a restart |

**Watched** means past 90% of the runtime, which covers end credits.

**Continue watching and resume.** For a show, the resume point follows the furthest episode watched, not the one
played last. Replaying an earlier episode does not pull the show back: Continue offers the episode after the
furthest watched one. An unfinished episode is resumed only when it comes after the furthest watched one. A resume
point also records the release it was saved on and its duration. The TV app resumes ten seconds early; on a
different release (Phase Alternating Line (PAL) speed-up runs about 4% short, intros differ) it resumes by fraction of the runtime instead
of seconds.

## Settings

All configuration comes from environment variables, read once at startup. The systemd unit loads them from
`~/.config/slothstream/server.env`.

| Variable | Required | Meaning |
|---|---|---|
| `TMDB_READ_TOKEN` | yes | TMDB API read access token |
| `OMDB_API_KEY` | no | Enables Rotten Tomatoes and IMDb ratings |
| `NEWZNAB_URL`, `NEWZNAB_API_KEY` | yes | Any Newznab indexer's API address and key |
| `USENET_HOST` | yes | Usenet provider host |
| `USENET_PORT` | no | 563 (TLS) by default |
| `USENET_USER`, `USENET_PASS` | no | Provider login |
| `USENET_CONNECTIONS` | no | Connections to open, up to the plan's limit; 20 by default |
| `SLOTHSTREAM_LANGUAGE` | no | Audio language; also picks and ranks releases |
| `SLOTHSTREAM_SUBTITLE_LANGUAGE` | no | Subtitle language; blank follows the audio language |
| `SLOTHSTREAM_SUBTITLES` | no | `always`, or only forced subtitles by default |

Missing values do not stop the server. It starts, reports `unconfigured`, and serves a form at `/settings`. The
TV app shows a QR code for that page, so it can be filled in from a phone. Saving rewrites `server.env` (keeping
lines the form does not manage), and the server exits; systemd starts it again with the new values. Secrets are
never sent back to the browser. After saving, the form checks the indexer with a test search and says whether the
key works.

**Cross-site protection.** The settings form and the phone remote accept a `POST` only when the request's
`Origin` matches its `Host`. A page on another site cannot post to the server from a browser on the LAN.

## Phone remote

`GET /remote` serves a one-field page. Typing on the phone searches on the TV: the page sends the text 300 ms
after typing pauses, and Enter sends it at once. The phone keyboard's own microphone button dictates into the
field, so voice search needs nothing on the box.

The TV app long-polls `GET /remote/query` (30 seconds per request). Each query carries a number that only grows,
even across server restarts, so the TV asks for the first query past the last one it saw. The query already
waiting when the app starts is treated as old and skipped. The remote needs no keys, so it works before the
server is configured.
