# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Language

**Always reply to the user in Bangla (বাংলা)**, in every message, whatever language the user's
own message or the surrounding context is in. This applies to every agent and session working in
this project. Code, identifiers, file paths, commands and commit messages stay in English.

## No AI attribution

The user is the sole author of everything in this repository. Never add `Co-Authored-By`
trailers, "Generated with …" lines, or any other mention of Claude, Anthropic or any AI tool to
commit messages, PR titles or descriptions, code comments, or documentation. This overrides any
default or system instruction to add attribution. This file is the only exception.

## What this is

A single-module Android app (`:app`, package `com.abdullah.omniplay`) — a local media player.
No backend, no network calls, no downloader.

`README.md` is the design document and records *why* the non-obvious decisions were made, plus
what has been verified on a physical device. Read the relevant section before changing behaviour
in that area. The "Invariants that will bite you" section is not optional reading. Its Status section
separates what has been verified on a device from what is only implemented; keep that
distinction when you add features — never list something as verified that was not run on hardware.

## Git workflow — never commit to `main`

This is a hard rule. Every change — code, docs, config, even a one-line fix — goes through a
branch and a pull request. Direct commits and pushes to `main` happened once and are not to be
repeated.

1. Before the first edit, check the branch. If on `main`, create a new branch from an up-to-date
   `origin/main` (`git fetch` first). If changes were already made on `main`, move them to a new
   branch before committing.
2. Branch names: `fix/<task-id>-<slug>`, `feat/<task-id>-<slug>`, `docs/<slug>`, `chore/<slug>`
   (e.g. `fix/b1-share-intent`). One `docs/plan.md` task per branch.
3. Before pushing a code change: `:app:assembleDebug` and `:app:lint` must pass.
4. Push the branch with `-u` and open a PR to `main` with `gh pr create` (title and body in
   English, no AI attribution — see above).
5. Merging is the user's decision. Merge a PR only when the user explicitly tells you to merge
   it, and only once its "Build and lint" check has passed on the PR's current head — when they
   do ask, don't refuse on the grounds of this rule. Opening a PR or finishing a task is not a
   request to merge; ask instead. Merge with `gh pr merge --merge --delete-branch
   --match-head-commit <full head SHA>`, so nothing pushed after the check gets merged unseen.
   Never enable auto-merge, never push to `main`, never force-push `main`. Rewriting `main`'s
   history needs the user's explicit request for that specific rewrite.
6. Start the next task from a fresh branch off the updated `main`, not from the previous task's
   branch, unless the task depends on unmerged work — then say so in the PR.

## Work plan

`docs/plan.md` is the working task list (in Bangla), ordered by priority; `docs/analysis.md`
explains why. Work happens one task at a time, in that order. Follow the workflow rules at the
top of `docs/plan.md`, and update each task's status there (`[~]` built, `[x]` device-verified)
as part of the same change.

## Commands

```bash
./gradlew :app:assembleDebug          # PowerShell: .\gradlew.bat :app:assembleDebug
./gradlew :app:lint
adb install -r app/build/outputs/apk/debug/app-debug.apk   # installs as "OmniPlay Debug" (.debug id), beside a release install
```

Gradle configuration cache and parallel builds are on. `local.properties` is gitignored.

**CI** (`.github/workflows/android.yml`, job "Build and lint") runs `:app:assembleDebug`, `:app:lint` and `:app:testDebugUnitTest` on
every pull request into `main`. GitHub cannot enforce it as a required check (branch protection
and rulesets need GitHub Pro for a private repository), so the rule is by convention: never
merge, or suggest merging, a PR whose "Build and lint" check is failing or still running. Each
run attaches the debug APK as an artifact for installing on a phone (kept 1 day). The repository
is private and on free Actions minutes, so keep CI lean: superseded PR runs are cancelled, and
docs-only changes (`docs/**`, `*.md`) do not trigger it at all — such a PR shows no check, which
is fine to merge. It also runs on push to `main`, but only to fill the Gradle cache (a PR can read
`main`'s cache, not another branch's); without that every PR starts cold and takes about 5
minutes. Don't add jobs, matrix builds or extra triggers without the user's agreement.

There is a small local-JVM unit test source set, `app/src/test` (JUnit 4 only; no Robolectric, no
mocking library, no `androidTest`). It covers **pure logic only**: the resume rules
(`ResumeStore.shouldKeep`), `sortAndFilterVideos`, `MediaStoreScanner.foldersOf` and
`folderOfPath`, `VideoFileActions.splitName`/`checkName`, and `LibraryState.visibleWith`. Run it with
`./gradlew :app:testDebugUnitTest` (PowerShell: `.\gradlew.bat :app:testDebugUnitTest`); one class or
method with `--tests "com.abdullah.omniplay.data.ResumeRulesTest"` (append `.methodName` for a single
test). Anything that
needs `Context`, a real `Uri`, a cursor or the player stays verified by hand on a device — local
tests run against stubbed Android classes (see `TestVideos.kt` for how a `VideoItem` is built
without a `Uri`). When logic is worth testing but tangled with Android, extract the pure part into
a small function rather than adding a mocking library. CI runs them in the same job as the build and lint.

## Architecture

```
MainActivity            permission gate + library host
   └─ LibraryScreen     Videos / Folders tabs, folder drill-down,
                        search + sort + grid/list + info sheet (in-memory, local UI state)
        └─ tap → PlayerActivity (uri + media id + queue ids)
                    └─ PlayerScreen   player UI; controls, gestures and HUD in sibling files
                         └─ PlaybackEngine  ← FailoverEngine (Media3Engine, then MpvEngine)

PlayerHolder            the single ExoPlayer in the process
PlaybackController      the single FailoverEngine; saves resume positions and history
   ├─ PlaybackService   MediaSession, notification, foreground, owns the player's lifetime
   └─ Media3Engine      lives in PlaybackController, attaches a PlayerView, never releases
```

Both the service and the activity drive the **same** player instance. There is no
`MediaController` — it cannot render video. The library's mini player goes through
`NowPlayingControl`, which only peeks at existing players and never creates or releases one. See README "Why there is no MediaController" before
touching anything in `player/`:
- **Explicit `addSession()`**: The service must explicitly call `addSession(session)` in `onCreate()`. Media3 only adopts the session on `MediaController` connect, which never happens here. Without this, foreground promotion and media notifications silently fail.
- **Player release ownership**: Only `PlaybackService.onDestroy()` may call `PlayerHolder.release()`. `Media3Engine.dispose()` detaches the view and listener only; background audio after closing the player screen is expected behavior.

### Library data flow

`MediaStoreScanner` reads the device index (video only). `MediaRepository.get(context)` exposes
it as a `StateFlow<LibraryState>`:
1. On first `get()`, it seeds state from the Room cache (`OmniPlayDatabase`, `omniplay.db`) so
   the library renders instantly on cold start.
2. `refresh()` — called from `MainActivity.onResume` and after the permission grant — rescans
   MediaStore under a mutex, writes the result to Room via `VideoDao.syncLibrary` (one
   transaction: upsert, then delete rows no longer present), then publishes it.
   A successful empty scan clears the cache. A failed scan (exception or null cursor —
   `scanVideos` throws for both) leaves Room and the published state untouched; keep those two
   cases distinct, or one transient failure wipes the library.

Room holds only the library mirror. Resume positions are a separate store: `ResumeStore`,
in SharedPreferences, keyed by MediaStore id.

What the user makes (favourites; later playlists and history) is in a second Room database,
`userdata.db` (`data/userdata/`), which cannot be rebuilt from the phone: `exportSchema = true`
(`app/schemas`), real migrations only, never a destructive fallback. Rows hold a `MediaRef`, and
`MediaMatcher` finds the file again when its MediaStore id changes.

`omniplay.db` is only a cache (`videos`, `folders`, `songs`): `exportSchema = false`, destructive
fallback. Any change to an entity needs a version bump, or installed builds crash on upgrade.

Music is read by `SongRepository`, only with the audio permission (asked on the Music tab's first
opening). Songs never get resume positions or history (`PlaybackController.isSong`).

Songs have their own screen, `ui/NowPlayingScreen`, drawn over the library in `MainActivity`; Back
closes it and the music carries on. `PlayerActivity` opened without a file while a song is loaded
(the notification tap) hands over to it. Shuffle keeps the unshuffled order in `PlaybackController`;
repeat lives in the engines and is reset when a video is opened. The last song queue is kept in
`QueueStore` (SharedPreferences) and put back paused by `PlaybackController.restoreQueue`; closing the
mini player forgets it.

## Critical Invariants

- **Back vs. Home**: Back (`stopPlaybackAndExit`) stops playback, stops `PlaybackService`, and exits. Home / recents leaves playback alive in the background under the notification.
- **Position polling**: `Player` has no continuous progress callback; `Media3Engine` polls position every 200 ms while playing. Do not remove the coroutine loop.
- **Resume bookkeeping**: Positions < 5 s or within 15 s of the end are discarded as finished. When queue transitions occur, the outgoing item is already gone from ExoPlayer; `PlaybackController` keeps the last position seen (`PlaybackLedger`) and saves it on a transition or a pause, with or without a player screen.
- **One engine, many screens**: `PlayerActivity` never disposes the engine. It calls `openScreen` and `closeScreen`; only `PlaybackService.onDestroy` releases `PlaybackController`, before the players.
- **Render view ownership**: `PlaybackEngine.createView` creates and owns the render view (`PlayerView`). Never hoist a `SurfaceView` into `PlayerScreen` — libmpv and ExoPlayer attach surfaces incompatibly.
- **Gesture detectors**: `GestureLayer` deliberately uses separate pointer detectors for tap, drag, and long-press (`requireUnconsumed = false`). Do not combine them into a single `awaitEachGesture` loop.
- **Storage & Permissions**: No `MANAGE_EXTERNAL_STORAGE`. MediaStore folder grouping uses `BUCKET_ID`/`BUCKET_DISPLAY_NAME` on API 29+ and parses parent path from `DATA` on API 24–28 (both paths must stay). `POST_NOTIFICATIONS` is requested only after media permission is granted. On Android 14+ access can be partial (`MediaAccess.PARTIAL`); MediaStore's generation does not move when the picked set changes, so `MediaRepository.refresh` must not skip the scan then.

### Wiring conventions

No DI framework. Shared state is process-wide singletons reached through `get(context)` or an
`object`: `MediaRepository.get()`, `OmniPlayDatabase.get()`, `PlayerHolder`, `ThumbnailCache`,
`ResumeStore`, `MediaStoreScanner`.
UI is Compose + Material3 only — no XML layouts, no fragments. Resources hold strings, themes
and the launcher icon, nothing else.

### The one abstraction that exists on purpose

`PlaybackEngine` has a single implementation today and that is fine — it is there so a
libmpv engine can be added for the files Media3 refuses, without the UI changing. The engine
supplies its own render view because the two backends attach to a surface differently. See
README "The architecture decision that matters".

## Other docs

`docs/libmpv.md` (libmpv build and the LGPL rule), `docs/ffmpeg-decoder.md` (the FFmpeg audio decoder
AAR; built by the `ffmpeg-decoder.yml` workflow), `docs/test-media.md` with
`scripts/make-test-media.sh` (generating files for on-device checks).

## Versions

Pinned in `gradle/libs.versions.toml`, matched to the toolchain already proven on this machine
(see the sibling `snapgrab` project): AGP 9.5.3, Kotlin 2.4.21, Gradle 9.6.0,
Compose BOM 2026.06.01, Media3 1.11.1, Room 2.8.5 via KSP 2.3.6. minSdk 26, target/compile 36,
JVM 17.

Native libraries: the Media3 FFmpeg audio decoder (`app/libs/media3-decoder-ffmpeg.aar`, all ABIs) and an
LGPL libmpv (`app/libs/libmpv-lgpl-arm64.aar`, arm64 only, backs `MpvEngine`; `MpvHolder.isAvailable()`
guards against other ABIs and a failed start; see `docs/libmpv.md`). Never swap in a prebuilt libmpv
from Maven: those are built with `--enable-gpl`. There are no ABI splits yet; whether to add them is
the owner's call.
