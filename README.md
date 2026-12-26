# OmniPlay

A native Android media player. The goal is a player that matches PLAYit feature-for-feature
minus the downloader, and beats it on the two things that actually decide whether people keep a
player installed: **it plays the file**, and **it does not feel heavy on a cheap phone**.

Everything below records *why* a decision was made. Read the relevant section before changing
behaviour in that area.

---

## Status

Phases 0 and 2 are done and verified on hardware (Realme RMX3395, Android 14, arm64-v8a,
density 480). Phase 1 is implemented and partly verified. Work since then (tracks and subtitles,
player controls, library features, a second engine) is built, and most of it has been run on
that one phone; the exact state of each task, verified or only built, is in
[docs/plan.md](docs/plan.md), which is the source of truth. Everything here was checked on a
single device, so treat other Android versions, screen sizes and cheap phones as unverified.

Working today:

- MediaStore video scan — 750 files indexed on the test device, folders grouped, thumbnails,
  durations, sizes, non-Latin filenames.
- Library with folder drill-down (Videos / Folders tabs).
- Fullscreen player: play/pause, seek bar, prev/next, playback speed, resize cycle, lock,
  picture-in-picture, immersive system bars, keep-screen-on.
- Gestures: tap to toggle chrome, double-tap left/right to seek ±10 s, vertical drag for
  brightness (left half) and volume (right half), horizontal drag to scrub, long-press for 2×.
  Settings can switch each one off, swap the halves, and change the double-tap step and the
  sensitivity of the drags (seen on an emulator only).
- Resume: reopening a file returns to where it was left, including across queue transitions.
- A real playback queue in the player, so next/previous and auto-advance are ExoPlayer's job.
- Background playback: audio continues with the screen off, under a media notification with
  working previous / pause / next, and the same controls on the lock screen and in the
  quick-settings media panel.

Verified by hand on the device (Phase 2 and the player basics): notification transport buttons drive playback
(PLAYING → PAUSED → PLAYING), Next advances the queue natively (`active item id` 0 → 1),
playback survives screen-off (36 s → 42 s → 45 s), and Back tears everything down — 0 active
notification records, 0 media sessions, service stopped.

Phase 1 follow-ups verified by hand on the phone (Realme RMX3395, Android 14, 2026-12-12):
the library opens and plays, Home keeps audio alive under the notification and Back from the
player tears it down, volume swipe moves at the same rate slowly and quickly (B2), the 2×
long-press boost returns to the speed that was set (B4), the three resize modes differ and show
their name (B5), and a video opened from a `content://` or `file://` URI resumes and gets the
folder queue (B6). Brightness (B3) and the share intent (B1) are only partly covered on the phone.

Built since Phase 2 (status of each item, including what is still unverified, is in
[docs/plan.md](docs/plan.md)):

- Two playback engines: Media3, and an LGPL libmpv engine (arm64 only) that `FailoverEngine`
  switches to when Media3 cannot play a file. A software FFmpeg audio decoder for AC3, E-AC3,
  DTS and TrueHD.
- Audio and subtitle track menus, loading a subtitle file, subtitle delay and styling, audio delay,
  skipping silence (Media3 only), and a friendly error screen with retry and next-file.
- A `.srt` next to the video with the same name (`film.srt`, then `film.bn.srt`, the phone's
  languages first) is shown by itself; a file picked by hand wins. MediaStore lists these files to a
  holder of the video permission, so no other permission is asked for. That was seen on
  Android 11 and 17 (emulators).
- Settings, Playback: a preferred audio and subtitle language for every new video, and starting new
  videos at the last speed picked. All off by default, and never used for songs. Which subtitle is
  shown, first match wins: the track (or "off") picked in the player for this video; a subtitle file
  picked by hand; one found next to the video; a track inside it in the preferred language; whatever
  the file marks as default. Between several files next to one video, the one in the preferred
  language comes first, before even the plain `film.srt`. With a language set, picks no longer carry
  over to the next file; with none set they still do. The 2x of a long press is never remembered.
  Checked on an emulator (Media3) only; the libmpv side has not been run.
- Settings, Check for updates: opens the latest release page of `omniplay-releases` in the browser
  and shows the installed version; the app still has no `INTERNET` permission and checks nothing
  itself. Checked on an emulator (Android 11): the link reaches Chrome, and with no browser a message
  is shown. The page itself was not loaded there, and it has not been run on a phone.
- Player controls: orientation handling, pinch zoom and pan, volume boost above 100%, sleep
  timer, A-B repeat.
- OmniPlay's own equaliser, opened from Now playing: an on/off switch, ready-made sounds, saved
  sounds (the ten-band curve only), bass, punch and treble, sound space (echo, stereo width, balance), a
  slider for each of the engine's ten bands, "Reset all",
  hold-to-hear-the-original, and a button for the phone's own equaliser. It is off until switched
  on, the choice is remembered, and it applies to videos too. Media3 runs it through the app's own
  sound engine; libmpv runs the same engine written as FFmpeg audio filters. The screen was checked
  on an emulator (Android 11; large font at 320dp, a tablet and a landscape window size, Bangla).
  **Neither has been heard by ear or run on a phone, and the screen has not been tried with
  TalkBack.** The libmpv filters were measured on desktop FFmpeg only. See "One equaliser at a time".
- Library: skipping redundant scans, Continue watching, progress bars on thumbnails,
  share / rename / delete, hiding folders. English and Bangla strings.
- Large screens: when both sides of the window are at least 600dp, a navigation rail replaces the
  bottom bar, the grids get more columns and lists stop growing at 720dp. A phone on its side does
  not count. **Seen only on an emulator set to tablet and foldable sizes, never on a real tablet or
  foldable.**

Phase 1 items, implemented and builds; checked on an emulator and in part on the phone, but
cold-start timing and a full phone pass are still open (task V1 in the plan):

- Room library cache (`omniplay.db`): the library is shown from the cache on cold start, then
  replaced by a fresh MediaStore scan.
- A failed scan keeps the cached library instead of wiping it.
- Search by title, and sort by date added / size / name / duration.
- Grid / list toggle.
- Per-file info sheet: title, path, resolution, codec, duration, size, date.
- No Music tab yet: it was a placeholder and is hidden until Music mode is built.

---

## The architecture decision that matters: two engines

Media3/ExoPlayer is the best hardware path on Android and integrates cleanly with PiP, audio
focus and MediaSession — but it refuses some containers and codecs outright, and "this file
won't play" is the single most common one-star review a player gets.

So playback sits behind `PlaybackEngine`. Media3 implements it now; a libmpv-backed engine will
implement the same interface and take over for the files Media3 rejects. The UI never learns
which engine is running.

The consequence to respect: **the engine owns its render view** (`PlaybackEngine.createView`).
libmpv and ExoPlayer attach to a surface in incompatible ways, so the UI positions a view it
does not construct. Do not "simplify" this by hoisting a `SurfaceView` into `PlayerScreen`.

Decoder fallback is on in `Media3Engine`. When a hardware decoder fails mid-initialisation
ExoPlayer retries in software instead of erroring — that alone recovers a large share of
failures on low-end SoCs, before libmpv is even in the picture.

Audio focus and becoming-noisy are delegated to ExoPlayer (`setAudioAttributes(..., true)` and
`setHandleAudioBecomingNoisy(true)`), which is why unplugging headphones pauses correctly with
no `BroadcastReceiver` of our own.

---

## Why there is no MediaController

The textbook Media3 background-playback shape is: the service owns the `ExoPlayer`, and the UI
talks to it through a `MediaController`. **That shape cannot render video** — `MediaController`
deliberately does not support video surfaces, because the session API has no way to marshal one
across a process boundary.

So OmniPlay shares the player instance in-process instead. `PlayerHolder` holds the single
`ExoPlayer`; `PlaybackService` builds a `MediaSession` around that same instance and owns its
lifetime; `PlaybackController` wraps it in a `Media3Engine`, which `PlayerActivity` uses to attach a `PlayerView` directly.
One player, two consumers.

Two consequences that are easy to get wrong:

- **The service must call `addSession()` explicitly.** Media3 only adopts the session returned
  from `onGetSession` when a `MediaController` connects — and nothing ever connects here. Without
  the explicit call the service never enters the foreground and no notification is ever posted,
  while playback otherwise looks completely fine. That failure mode is invisible except in
  `dumpsys activity services` (`startForegroundCount=0`).
- **Only `PlaybackService` may release the player.** `Media3Engine.dispose()` detaches the view
  and the listener but never touches the player, because closing the player screen while audio
  keeps running is a supported state, not a leak.

## One equaliser at a time

Media3's sound goes through the app's own engine (`player/dsp/`, `SoundChain`) as an
`AudioProcessor` in the sink (`SoundProcessor`, `PcmSoundStream`):

- **Always in the chain.** Media3 asks whether a processor is active only on a flush, so it stays in
  whether the equaliser is on or not. With nothing set the samples come out bit for bit.
- **As many frames out as in.** The limiter looks 3 ms ahead, so that many frames are dropped after a
  flush and fetched with silence at the end of the stream. Skip silence, the audio delay and the
  position rely on this. It comes last, after silence skipping and speed.
- **16-bit only.** Float output is off in the player, so the sink hands over 16-bit PCM. More than
  eight channels pass through untouched.
- **A change is heard a moment late,** once the sound already in the output buffer has played.
- **Punch** (`Punch`, `EqualiserChoice.punch`, 0..1) adds the second and third harmonics of what is
  below 100 Hz, so that small speakers seem to have deep bass. Tested on the JVM, not heard on a
  phone.
- **The volume boost above 100% is in the engine too** (`Boost`), after the automatic headroom, which
  would take part of it back, and before the limiter.

libmpv does not go through the sink, so `MpvFilters.kt` writes the same engine as an FFmpeg filter
graph and `MpvEngine` puts it in mpv's `af`. The phone's `Equalizer` effect is not used.

- **Off means absent.** With nothing set, `af` is empty.
- **The graph follows the engine's order** and works at 48 kHz. The ten bands, shelves and
  high-pass are the same biquads; punch and the low-end limiter are `aeval` expressions; echo is a
  convolution with an impulse made by running `Reverb` itself; width and balance are `pan`.
- **The volume boost is in the graph,** before its limiter. mpv's own `volume` only ducks: it comes
  after the filters, and its scale is cubic, not a factor.
- **Two stages are only close.** Automatic headroom follows the level with one envelope instead of
  the engine's window history, and `alimiter` has no hold, so it has a longer release. On loud
  material the two players can differ by a dB or two; see [docs/libmpv.md](docs/libmpv.md).
- **A change rebuilds the graph,** so it may be heard as a small break. The volume boost moves in
  steps of 5% to keep that rare.

For both:

- **Ours and the phone's take turns,** or they would add up. While ours is on, `EqualiserSession`
  withdraws the player's session from the phone's equaliser, and announces it again when ours goes
  off; opening the phone's equaliser from our screen switches ours off. A phone-wide effect such as
  Dolby is not tied to a session: it may keep working on top of ours.
- **Presets are curves, not band levels,** read off at the engine's ten bands.
- **Comparing with the original is not a setting.** While the button is held,
  `EqualiserStore.heard` hands both players a choice that changes nothing; nothing is stored, and
  the switch stays on, so the phone's equaliser does not take over.

## Invariants that will bite you

- **Position is polled, not pushed.** `Player` has no continuous progress callback, so
  `Media3Engine` ticks every 200 ms while playing. Removing the ticker silently freezes the seek
  bar without breaking playback, so it looks like a UI bug.
- **Folder grouping has two code paths.** API 29+ uses `BUCKET_ID`/`BUCKET_DISPLAY_NAME`;
  24–28 parses the parent directory out of the deprecated `DATA` column, because the bucket
  columns are not public API there. Both paths must stay.
- **Resume treats "near the end" as finished.** A position in the last 15 s (or first 5 s) is
  discarded rather than saved, otherwise every completed video resumes one frame before its end
  and looks broken.
- **The three pointer handlers in `GestureLayer` are deliberately separate.** Tap, drag and
  long-press each use the detector that already implements the right slop and timeout. The
  long-press observer uses `requireUnconsumed = false` and consumes nothing, so it can coexist
  with the other two. Merging them into one hand-rolled `awaitEachGesture` loop is how gesture
  conflicts get introduced.
- **`MANAGE_EXTERNAL_STORAGE` is not an option.** Play will not approve it for a media player.
  Everything reads through MediaStore, and SD-card writes will go through SAF when they arrive.
- **Back means stop; Home means keep playing.** Both the on-screen arrow and the system Back key
  route through the same `onBack`, which stops the player and the service. Leaving via Home or
  recents keeps playback alive. A `BackHandler` that only handles the locked case lets the system
  default finish the activity while audio keeps running under a notification the user thinks they
  dismissed — that bug was in the first cut of this screen.
- **Resume is written for the file being *left*.** By the time a queue transition is reported the
  outgoing item is already gone from the player, so `PlayerActivity` keeps a running copy of the
  last position and banks it when `currentId` changes.
- **`POST_NOTIFICATIONS` is requested after media access, not with it.** Without it the playback
  notification is silently suppressed on Android 13+, which reads as background playback being
  broken rather than as a permission problem.
- **A failed scan is not an empty library.** `MediaStoreScanner.scanVideos` throws when MediaStore
  cannot be queried (including a null cursor), and `MediaRepository.refresh()` then leaves Room
  and the published state alone. Only a scan that *succeeds* with zero videos clears the cache.
  Folding the two together means one transient failure wipes the whole index.
- **Backup is off (`allowBackup="false"`).** Resume positions are keyed by MediaStore id, which
  is different on every phone. A restored backup would resume the wrong videos on a new device.
  Do not turn backup on without keeping `ResumeStore`, `SubtitleStore` and the Room cache out of it.
- **The Room schema has no migrations.** `OmniPlayDatabase` is `version = 1` with no migration and
  no destructive fallback. Changing `VideoEntity` or `FolderEntity` without bumping the version
  and adding a migration (or `fallbackToDestructiveMigration` — it is only a cache) crashes
  installed builds on upgrade.

---

## Commands

```bash
./gradlew :app:assembleDebug          # PowerShell: .\gradlew.bat :app:assembleDebug
./gradlew :app:lint
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions builds the debug APK and runs lint on every pull request into `main`
(`.github/workflows/android.yml`). Do not merge a PR while it is failing or still running — GitHub does not enforce
this on a private repository without GitHub Pro. The APK is attached to the run for one day, for
installing on a test phone before merging.

The Gradle daemon runs on JDK 25 (`gradle/gradle-daemon-jvm.properties`). If that JDK is not
installed, Gradle downloads it on the first build.

The APK now carries native libraries: the FFmpeg audio decoder (all ABIs) and libmpv (arm64
only; `MpvHolder.isAvailable()` guards other ABIs and a failed start, so those devices simply
have no libmpv fallback). There are no ABI splits yet; whether to add them is undecided. See
[docs/libmpv.md](docs/libmpv.md) and [docs/ffmpeg-decoder.md](docs/ffmpeg-decoder.md).

There is a small local unit test source set (`app/src/test`, JUnit 4 only) for the pure logic:
resume rules, sorting and filtering, folder grouping, file-name checks, hidden folders. Run it
with `./gradlew :app:testDebugUnitTest`. CI runs it with the build and lint. Anything that needs a `Context`,
a cursor or the player is verified by hand on a device.

---

## Roadmap

The phases below are the long-range shape. The near-term order of work — bug fixes, error
reporting, FFmpeg audio, track and subtitle selection, ahead of new features — is the task list
in [docs/plan.md](docs/plan.md), with the reasoning in [docs/analysis.md](docs/analysis.md).

**Phase 1 — library depth** — *implemented, phone verification still open*
Room index so a 750-file scan is instant on cold start, search, sort orders, grid/list toggle,
per-file info sheet, Continue watching.

**Phase 2 — the native service layer** ✅ *done*
`MediaSessionService` + foreground service, media notification, lock-screen controls, background
audio, and the playback queue moved into the player.

**Phase 3 — subtitles and audio** — *built (see the plan), except subtitle download*
External SRT/ASS loading, track selection, sync offset, styling; OpenSubtitles auto-download.
Music mode: library, lyrics (`.lrc` + embedded ID3), sleep timer.
Equaliser: first only the phone's own, through `ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL`. It
respects whatever DSP the OEM ships, but some phones have none and it cannot reach libmpv's sound, so
there is one of our own as well.

**Phase 4 — the second engine** — *built, partly verified on the phone*
libmpv behind `PlaybackEngine`, with automatic failover when Media3 reports an unsupported
format. libmpv is arm64 only for now; ABI splits are still undecided.

**Phase 5 — the rest**
Private vault (app-private storage + `local_auth`), MP4→MP3 via an FFmpeg fork (LGPL build —
the original FFmpegKit was retired in Jan 2025 and its binaries pulled in Apr 2025), themes,
network streaming (SMB/FTP/WebDAV).

**Deliberately deferred: the floating overlay window.** PiP covers the same need with a manifest
flag and one API call. `SYSTEM_ALERT_WINDOW` means a permission dance plus OEM battery-killer
whack-a-mole on exactly the Xiaomi/Oppo/Vivo devices this app targets — it is the feature most
likely to generate bad reviews, so it waits until the core is solid.

**Not building: the downloader.**
