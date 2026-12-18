# Zayi Films

A personal Android film app for one viewer with a large library.
It talks to the owner's films server app API. The server holds
the Jellyfin key. This app holds only its device token.
The server is the source of truth. This app is a client.

Design read: resume a film fast, then find a film for tonight.
Full brief: fuill-vault Projects/zayi-films-design-20261207.md.

## What it does

- Sign in with an ID and password only. The same ID and password
  as the sites. The usual server address is set inside the app
  and is not shown. A small Advanced link reveals the server
  address and a device token fallback. The password is sent to
  the server only and is never stored. The server checks it with
  zayi-auth inside the network and returns a device token,
  stored encrypted with an Android Keystore key.
- Home rows: Continue Watching, Recommended, Random Picks with
  Shuffle, Recently Added. Then All Films A-Z, loading page by
  page as you scroll. Cache first, then the server answer.
  Pull to refresh. One tap on a Continue card plays at the
  saved place. Long press opens the detail.
- All Films: search title, actor, genre, country, studio, year.
  Letter row, filter chips with searchable lists and counts,
  sort, result count, Clear all.
- Detail: cover, year, duration, size, stopped place, chips that
  search, synopsis when known, track facts. Play or Resume is
  the one primary action. Play from start, Download, and Mark
  watched are second actions. Download and watched toggle.
- Player on Media3 ExoPlayer: resume, seek bar with time left,
  back and forward 10 seconds, speed, audio track choice,
  subtitle track choice plus Off, subtitle size, original or
  smaller server copy, picture in picture, turn screen.
  The place saves as it plays and syncs to the server, so the
  site and Jellyfin agree. A finished film marks watched.
- Tabs: Home, All Films, Library, Settings. Library holds
  finished watched films and downloads in every state.
- Downloads for offline, with pause and resume. Manage a
  download from the film page: pause, resume, delete. A download
  resumes after a dropped connection. Wi-Fi only is a toggle.
  Downloaded films play offline. The place still saves and
  syncs when the connection returns.
- Floating continue button, bottom right, one tap resumes the
  last film. A setting toggle hides it.
- Look toggles: light theme, cover size, watched mark, duration,
  progress bar. Toggles hide, they do not remove.
- In-app updates from the films server mirror first, GitHub
  Releases after. A red dot shows on Settings when an update
  waits. The changelog shows before download. Download and
  Install are separate states. The downloaded file is kept,
  size-checked, and hash-checked. It is not fetched twice.
- Errors use plain words. No codes, no host names, no server text.

## Design choices, with reasons

- House tokens match Zayi Reader and the films site: dark
  `#14161a`, panel `#1c1f25`, bar `#262b33`, line `#2c313a`,
  text `#d9d4cb`, muted `#9a948a`, copper `#d08a4e`, radius 12.
  Reason: the apps and the sites are one product.
- The app never talks to Jellyfin directly and never holds its
  key. The films server proxies covers, streams, subtitles,
  progress, and watched marks. Reason: one sign-in, no second
  Jellyfin login, no key on the phone.
- Most films are AV1 with AAC audio and no subtitle tracks
  (measured 2026-12-07: 1,351 films). Direct play is the
  default. The smaller copy is a Jellyfin H.264 HLS transcode
  for slow connections or a device that cannot play the
  original. Reason: original quality first, a working fallback
  second, chosen by the viewer.
- One module, manual navigation, manual wiring. Reason: one
  viewer, one server, v1 scope.

## Server API (films-home app API, 2026-12-07)

JSON keys are snake_case. Unknown fields are ignored.

- `POST /api/app/login` takes `{username, password, device_name}`
  and returns `{token, username}`. A bad ID or password is a
  generic 401. Too many tries is 429.
- Auth is `Authorization: Bearer <token>` on every app call
  except login and the update routes.
- `GET /api/app/home` returns `{total, rows}` with keys
  `continue`, `recommended`, `random`, `recent`.
- `GET /api/app/films?q=&letter=&sort=&year=&actor=&genre=&country=&studio=&page=&per_page=`
  returns `items`, `page`, `pages`, `total`.
- `GET /api/app/filters` returns actor, genre, country, studio
  lists with counts, plus years and total.
- `GET /api/app/films/{id}` returns the card fields plus
  `overview`, `people`, `container`, `audio_tracks`,
  `subtitle_tracks`, `video_codec`, `width`, `height`.
- Card fields: `id`, `title`, `year`, `duration_seconds`,
  `size_bytes`, `actors`, `genres`, `countries`, `studio`,
  `added_at`, `watched`, `position_seconds`, `progress_percent`,
  `has_cover`.
- `GET /api/app/img/{id}?w=` cover. `GET /api/app/stream/{id}`
  the film file with Range. `GET /api/app/subtitle/{id}/{index}`
  one subtitle track as text.
- `GET /api/app/hls/{id}/master.m3u8` the smaller copy.
- `POST /api/app/progress/{id}` takes `{position_seconds,
  finished}`. `POST /api/app/watched/{id}` takes `{watched}`.
- `GET /api/app-update` manifest and
  `GET /api/app-update/download` APK with Range. Public.

## Build

Needs JDK 17, Android SDK platform 35, build-tools 35.
Versions are pinned in `gradle/libs.versions.toml`: Kotlin
2.1.20, AGP 8.9.2, Gradle 8.13, compile and target SDK 35,
min SDK 26, Media3 1.8.0.

```
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Debug builds use application id `id.zayi.films.debug`.

Release signing reads `keystore.properties` in the project root:

```
storeFile=/path/to/release.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

That file and every keystore are git-ignored from commit one.
Without the file, release builds are unsigned. Every release
must use the same signing key, or Android refuses the update.

Before a release: bump `versionCode` and `versionName` in
`app/build.gradle.kts`, build, secret-scan the tree and the
APK, publish on GitHub Releases with the changelog and a
`SHA-256: <hex>` line, then publish the films server mirror.
The update repo is fixed in the app (`zayi0702/zayi-films`).

## Public repo rules

- No tokens, passwords, or keystores in code, config, or commit
  messages. Ever. The public usual server address in
  `data/ServerAddress.kt` is not a secret.
- `.gitignore` covers `local.properties`, `*.keystore`, `*.jks`,
  and env files from commit one.
- Test data uses fake titles and fake servers only.
- Secret-scan before every push and every release.
