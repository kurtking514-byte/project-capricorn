# Capri — working notes for Claude

Android launcher built around Capri (Project Capricorn). Kotlin + Jetpack Compose.
Full feature list and roadmap: [ANDROID_PLAN.md](ANDROID_PLAN.md). Windows version (later): [LAPTOP_PLAN.md](LAPTOP_PLAN.md).

## How to work (one small step per prompt)

The user wants **small steps**. One prompt = one step from the checklist below, then stop.

- **Always ask first, with options.** Before any action (editing files, building, installing on the phone,
  publishing the preview, running commands), say what you'd do and give the user options to choose from.
  Never start something on your own, even if it seems obviously helpful. Explaining or answering is fine without asking.

- Do **only** the step the user names (or the next unchecked one). Do not roll into the next step.
- Before starting, say which step you're doing in one line. After finishing, tick it here and stop.
- Keep context small:
  - Read only the files the step needs. Use Grep or read a line range instead of whole files when you can.
  - **Never open the sprite PNGs** in `app/src/debug/assets/skin/` (33 big frames — reading images fills context fast).
  - Don't run a full build after every tiny edit; build once at the end of the step.
  - Don't spawn sub-agents unless the user asks.
- Design changes (how Capri looks or moves): change the **web preview first**
  (https://claude.ai/artifact/RmuNRE6DApvY4ajvwwydrM), get the user's OK, then port to the app as its own step.
- Pure functionality (commands, permissions, bug fixes) can go straight into the app.
- Commits: after each finished step (builds clean, ticked), commit and push to GitHub without asking (user choice 2026-11-25). No Claude/AI attribution lines in commits or PRs.

## Where we are (2026-11-17)

- Phase 0 (setup) and Phase 1 (basic launcher) are **done** and run on the Realme 12 Pro+.
- Phase 2 (Capri appears) is **mostly written** but **not committed and not tested on the phone**.
  Uncommitted files: `CapriOverlayService.kt`, `MiniCapriView.kt`, `BootOverlay.kt`, `CapriSprite.kt`,
  `HomeScreen.kt`, new `CapriMesh.kt`, plus README / ANDROID_PLAN edits.
  These hold the smooth mesh motion, the streak boot, the free-standing home Capri with idle activities,
  the speech bubble above her head, and the HUD clock.

## Building from the terminal

Gradle 8.10 fails on Android Studio's bundled Java 25 (error is just "25.0.4"). Use the JDK 21 instead:

```bash
JAVA_HOME="$HOME/.jdks/jbr-21.0.11" ./gradlew assembleDebug --console=plain
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Key files

| File | What it does |
|---|---|
| `CAPRI_REFERENCE.md` | Measured design + motion reference from the show (colors, timings, effects). Read it for any Capri look/motion work |
| `MainActivity.kt` | Launcher activity (HOME intent) |
| `ui/HomeScreen.kt` | Home: Capri, speech bubble, HUD clock, chatbox, dock |
| `ui/BootOverlay.kt` | Wordless boot animation |
| `ui/CapriSprite.kt` | Loads skin frames, poses, blink, talking mouth |
| `ui/CapriMesh.kt` | Warped-mesh drawing: sway, breathing, hair ripple, squash/stretch |
| `ui/CapriBody.kt`, `ui/CapriFace.kt` | Code-drawn stand-in (used when no skin is present) |
| `ui/AppDrawer.kt` | Swipe-up app list with search |
| `capri/CapriBrain.kt` | Chat command parser + Capri's replies |
| `overlay/CapriOverlayService.kt`, `MiniCapriView.kt`, `QuickActions.kt` | Mini Capri floating over other apps (accessibility service) |
| `data/AppRepository.kt`, `data/Prefs.kt` | Installed apps, dock, settings |

## Phase checklist

Tick `[x]` when a step is finished. Each line is meant to be **one prompt**.

### Phase 2 — Capri appears (finish + verify)
- [x] 2.1 Build the current uncommitted code; fix compile errors only (2026-11-17: builds clean, no fixes needed)
- [x] 2.2 User tests boot on the phone (2026-11-17: it runs, but the animation is wrong → redesign in 2B)
- [x] 2.2a Removed ALL sitting poses (`sit_floor_neutral`, `sit_floor_thinking`, `sit_edge_neutral`) from her idle activities: the user reads them as legs spread. Never add sitting poses back
- [x] 2.2e Idle variety: added standing poses (`hand_on_hip_smirk`, `arms_crossed_annoyed`, `idle_shrug`, `idle_smirk`), she changes every 4–8 s, holds 6–10 s, never the same pose twice in a row
- [x] 2.2c Removed the shard burst ("confetti") from the app entirely: boot landing and every time she speaks. Never add particle bursts back
- [x] 2.2d (built 2026-11-17, not yet seen on the phone; `drawPoseGlitch` in `ui/CapriSprite.kt`) Glitch-out transition on every pose change in the app (sliced, crimson split, ~0.1 s), replacing the crossfade. Same look as the glitch in the Boot Lab
- [x] 2.2f Chat command `poses` shows every pose once, 2 s each (2026-11-18). Why the user saw only 2 poses: after every line she holds the mood 4.5 s + waits 4–8 s, and each poke/message restarts that clock
- [x] 2.2g (2026-11-18) Whitelist: skin loader only keeps `CapriSkin.ALLOWED` frames. Removed crouch, recline ×2, chin rest, lean in, and every odd-eyes frame. Idle rotation is now 7 standing poses; `poses` shows 10
- [ ] ~~2.2b Lean against the screen edge~~ dropped: leaning poses are no longer allowed
- [ ] 2.3 User tests home Capri (motion, idle activities, speech bubble); fix what they report
- [ ] 2.4 User tests the mini overlay; fix what they report
- [ ] 2.5 Commit Phase 2 (when the user asks)

### Phase 2B — Boot redesign (user feedback 2026-11-17)
What's wrong now: the confetti/shard burst, and her full body zooming around the screen (looks fake).
What the user wants: **unpredictable red flashes like in the show** → she brings her hand forward
toward the screen → **red lightning** from her hand makes the **pinned apps** appear → there's a **background**.
Do steps B1–B4 in the **web preview only**; each step is one prompt and needs the user's OK.
Boot preview is its own small page: `preview/boot-lab.html`, published at https://claude.ai/artifact/DLCcXgzW7v2C52C94FDXWs
(republish the same file path to update it). From B2 on it uses an original stand-in figure; the user's real sprites appear only in the app.
- [ ] B1 (built 2026-11-17, waiting for the user's OK) Preview: remove confetti and the body zoom. Black screen, 3–5 hard red flashes at random times and in random shapes (full screen, slash, partial band)
- [ ] B2+B3 (rebuilt 2026-11-18, waiting for the user's OK) Preview: after the flashes she glitches in, **raises her hand up**, then **3–4 red lightning bolts at once strike down from the top of the screen** onto each pinned app, app by app in random order (like thunder hitting the ground); each slot flashes crimson, the app pops in and glitches. Opening flashes stay short (3–5 hits, 30–90 ms): the user does not want the boot longer. (User corrections: no sweep, no hand toward the camera, no fingers, arm must not stretch.) In the app use `idle_wave_raise`
- [ ] B4 ~~Preview: background~~ → replaced by step 4.6 (the phone's own wallpaper). For now the boot just ends on the home screen as it is
- [x] B5a (2026-11-18, compiles; not yet seen on the phone) `ui/BootOverlay.kt` rewritten: random flashes + glitch-through, she glitches in at her home spot, pose-glitch to `idle_wave_raise`, short hold. Old streak boot and the code-drawn boot are gone; with no skin only the flashes play
- [x] B5b (2026-11-18, compiles; not yet seen on the phone) Lightning onto the dock: 3–4 bolts per pinned app from the top, app by app in random order; each dock slot flashes crimson, the app pops in and glitches. `ui/BootDock.kt` shares slot positions + strike times; dock slots use `Modifier.bootSlot(i)`; the boot's black stops above the dock during the strikes
- [x] B5c Chat command `boot` replays the whole boot (the boot otherwise only plays when the app starts; pressing Home does NOT replay it)
- [x] B5h The boot appears instantly (no fade-in: the fade hid the fast flashes when replayed with `boot`); each flash 0.05–0.09 s
- [x] B5f Sync fix: bolts and slot flashes share one clock (`BootDock.time`, set by the boot every frame; `struck` holds exact scheduled hit times). First bolt lands exactly on the hit, others within the flash. Slot crimson flash is 0.07 s (was 0.04 s, too short to see)
- [x] B5e The chatbox is struck by lightning (bolts spread along it), flashes crimson, pops in and glitches, then stays in place (`BootDock.CHAT`)
- [x] B5g (2026-11-18, user was angry about this) **Chatbox and ALL pinned apps are struck at the SAME moment** — never stagger them or put the chatbox first. Boot sped up to about 1 s total (faster flashes, glitch-in 0.12 s, arm up 0.10 s, strike 0.04 s later)
- [x] B5d With no pinned apps, the dock shows 4 empty "+" slots instead of the "long-press any app to pin it here" text (tap one = app list). They're real dock slots, so the lightning reveals them and they stay. (The boot's own drawn placeholders are now only a fallback.)
- [ ] B6 User tests the new boot on the phone. NOTE 2026-11-18: Android Studio's Run was NOT installing new builds (phone still had the 17:12 build); check `adb shell dumpsys package io.github.kurtking514_byte.capricorn | grep lastUpdateTime` after installing

### Phase 2C — Make her feel alive (user picked these 2026-11-18; one step per prompt, ask before each)
- [x] C1 (2026-11-18, compiles; not seen on phone) Follows your finger: any touch on the home screen (`Modifier.trackGaze()` + `CapriGaze`) makes her look toward it for 1.5 s. Left 40% of screen → `idle_look_left`, right 40% → `idle_look_right`, middle → neutral. If the directions look swapped on the phone, swap them
- [x] C2 (2026-11-18, compiles; not seen on phone) Poke reactions, allowed poses only: 1 poke → hand on hip smirk ("sass"), 2 quick pokes → shrug, 3+ quick pokes (within 1.5 s of each other) → arms crossed annoyed, press-and-hold → idle_smirk ("smug"). Each tier has its own original lines in `CapriBrain.poke()` / `hold()`
- [x] C3 (2026-11-18, compiles; not seen on phone) Red hit on commands: when a chat reply actually does something (`CapriBrain.done()` → `consumeActed()` → `commandId`), the home screen shows full-screen crimson 70 ms, gap 40 ms, crimson slash 60 ms; her new pose glitches in. Apps opened from chat launch 180 ms later (`launchSoon`) so the hit is visible
- [x] C4 (2026-11-18, compiles; not seen on phone) Time of day (`CapriTime` / `DayPeriod` in `ui/CapriSprite.kt`, checked once a minute): morning 5–10 brisk (idle timing ×0.7, sway ×1.1), day normal, evening 18–23 slower (×1.3, sway ×0.85), night 0–4 drowsy half-closed eyes (×1.6, sway ×0.6). At night, 25 s with no poke/chat → she dozes standing, eyes closed; a poke wakes her annoyed (`CapriBrain.wakeUp()`). No lying down
- [x] C5 (2026-11-18, compiles; not seen on phone) Phone reactions, home screen only, after the boot: charger plugged in → smug smirk + line; battery 15% or lower (not charging) → arms crossed + line, once until it goes back above 20% or is plugged in; new notification → she looks toward the top (`idle_look_left`) and says which app it is from (never reads the text), at most one every 10 s. Notifications need Notification access: chat command `notifs` opens it (`overlay/CapriNotifListener.kt`). Any reaction wakes her if she was dozing

### Phase 2D — Copy the show's motion (from `CAPRI_REFERENCE.md`, user chose "copy the show" 2026-11-23)
- [x] D1 (2026-11-23, builds; not seen on phone) Stillness + snaps: removed sway, breathing and hair ripple from `CapriMesh.fill` (home + overlay), removed the spring kick on every pose change. Then (same day) also removed the phone-tilt lean (sensor no longer read) and the poke squash. `CapriMesh.fill` is now a flat still grid; pokes still trigger her reaction lines/poses
- [x] D2 (2026-11-23, builds; not seen on phone) Blink: eyes closed 83 ms, no half-lid, gap 2.5–7 s, 30% double blink 333 ms apart (`BLINK_*` constants in `ui/CapriSprite.kt`, overlay uses the same). Blinks snap with no fade/glitch (before, reopening to neutral triggered the pose glitch). Night drowsy half-lid kept
- [x] D3 (2026-11-23, builds; not seen on phone) Talking mouth: `idle_mouth_wide` 167 ms, then `idle_mouth_small` (2 of 3) or closed/neutral (1 of 3) 83 ms, repeat; ends closed. `idle_mouth_round` no longer used (not in the show). Mouth swaps snap, no fade/glitch. Wave keeps its own 105 ms step (`MOUTH_*` constants in `ui/CapriSprite.kt`)
- [x] D4 (2026-11-23, builds; not seen on phone) Glitch: green + crimson horizontal bar bursts, designed in `preview/glitch-lab.html` (https://claude.ai/artifact/U7JnHY6Lbm6AjRuBpRk5oB). User picks: **pose change = "Strips + green"** (150 ms slices with crimson split hide the jump, plus bars in 3 steps of 83 ms at 80/50/25%, 250 ms total; `POSE_*` + `drawGlitchBars` in `ui/CapriSprite.kt`), and **she appears = 0.5 s** ("closest to the show"): in the boot she is a dim crimson silhouette (0–35%), then real colors with heavy bars and eyes dropping out, at 0.3 s she tears into `idle_wave_raise` (0.15 s strips) while the bars fade; lightning lands at ~0.49 s, as the bars end (`APPEAR`, `RAISE_AT`, `TO_RAISED` in `ui/BootOverlay.kt`). Boot is ~0.23 s longer than before. Not done (sprite can't do it): hair boil and face-panel jump

### Phase 3 — Commands & gestures
Gestures (user picked all 11 on 2026-11-23, replacing the old screenshot/lock/flashlight/silent list). Each is useful AND
uses a show moment (red hits, green + crimson bars, lightning, quick blinks, snaps). New looks go to the web preview first;
pure gesture logic goes straight into the app. Taps on her: 1 tap keeps her poke reaction (sass), 3+ quick taps = annoyed;
2 taps is now "do that again" (the double-poke shrug goes away; shrug still appears in idle moves).
On her:
- [x] 3.1 (2026-11-23, builds; not seen on phone) Double-tap her = repeat your last chat command that did something; she snaps to a smirk (`CapriBrain.repeatLast`, `lastCommand`). Double-tap = 2nd tap within 350 ms (`DOUBLE_TAP_MS`); the first tap still shows sass. Nothing to repeat yet → teasing line. A slower 2nd poke (0.35–1.5 s) still shrugs; 3+ quick = annoyed
- [x] 3.2 (2026-11-23, builds; not seen on phone) Long-press her = the show's double blink (`listenTick`/`listenBlink` in `CapriSpriteFigure`), the chatbox gets focus and the keyboard comes up (`chatFocus` in `HomeScreen`). Smug kept: she goes to `idle_smirk` with new "I'm listening" lines in `CapriBrain.hold()`
- [x] 3.3 (2026-11-23, builds; not seen on phone) Drag an app onto her (designed in `preview/grab-lab.html`, https://claude.ai/artifact/4MHr3LRCPQDF4eKDJCNEab; user picked "Beside her"). Press-hold an app in the dock or search row, move = drag (`Modifier.appGesture` in `ui/AppGrab.kt`; hold without moving = old long-press menu; the drawer's apps are not draggable since it covers her). She watches it (gaze), over her = "Gimme." (smug), drop on her (`AppGrab.herBox`, set by `CapriSpriteFigure`) = red command hit + strips/bars to `hand_on_hip_smirk`, app glitches in beside her hand, menu column snaps in at 170 ms (`GrabLayer`). Pin/Unpin (pin = 3 bolts onto the new dock slot), App info, Uninstall (Android's dialog, `REQUEST_DELETE_PACKAGES`), Hide (`Prefs.hidden`; chat `unhide` brings all back until the Vault 5.3), tap elsewhere = cancel
- [x] 3.4 (2026-11-23, builds; not seen on phone) Swipe her sideways (80 dp+) = she glitches out (strips 150 ms + bars 1/0.6/0.3, 250 ms), speech bubble hidden, taps and app drops ignored. Swipe the same spot again = she glitches back in like the boot appear (0.5 s: dim crimson silhouette, then bars thinning out) and teases (`CapriBrain.back()`). `CapriAway` in `ui/CapriSprite.kt`; not saved across restarts
On the empty screen:
- [x] 3.5 (2026-11-23, builds; not seen on phone) Draw a letter on the empty home screen (designed in `preview/letter-lab.html`, https://claude.ai/artifact/8pjvdBWG5c8jeDEC64fDdM; user picked "Lightning while drawing"). `capri/LetterReader.kt` = the preview's reader in Kotlin (same templates, limit 13). `ui/LetterDraw.kt`: `Modifier.homeStrokes` replaces the old swipe-up handler on the home root (straight swipe up = app list; other strokes not starting on her / chatbox / dock and not taken by a child = letter), `LetterTrail` draws the jagged bolt (re-rolls every 83 ms), 70 ms thick flash, 250 ms break into bars. `MainActivity.onLetter`: answers 120 ms after release; one app → `letterOpen` (red hit) + `launchSoon`; several → "STARTS WITH X" pick row above the chatbox (4 max, most used first, hides after 8 s); none / not a letter → she teases. Draw I top to bottom
- [x] 3.6 (2026-11-23, builds; not seen on phone) Double-tap the empty home screen (not her, chatbox or dock; 2 taps within Android's double-tap time and 48 dp) = lock: red command hit (`lockHome`), she glitches out (3.4 glitch-out), screen locks at 320 ms (`LOCK_AFTER_MS`, `MainActivity.lockFromHome`), she's back in place 600 ms later with no glitch (`CapriAway.reset`). Needs the accessibility service; without it she says to say "overlay". App taps now consume their up event so they never count as empty-screen taps
- [x] 3.7 (2026-11-23, builds; not seen on phone) Two-finger swipe down anywhere on the home screen (both fingers 80 dp+ down, mostly straight; `homeStrokes` in `ui/LetterDraw.kt`) = flashlight on/off via `CapriBrain.torch()` (shared with chat "flashlight"). The flash is the normal C3 command hit (full crimson, then the slash), not a slash-only flash
- [x] 3.8 (2026-11-23, builds; not seen on phone) Swipe up = app list with lightning (preview `preview/drawer-lab.html`, https://claude.ai/artifact/8fDQsqgQdiwVmEnV5qmyvm; user picked "Row by row"). `ui/DrawerReveal.kt`: list snaps in black (no slide/fade), BOTTOM full row struck first, climbing up a row every 20 ms, 2 bolts per row shooting UP from the bottom edge; each row crimson 70 ms + crimson split 83 ms. Rows cut off by the screen edge stay hidden until you scroll or search. Closing: 2 steps of green + crimson bars (`DRAWER_CLOSE_MS` 167), then gone
- [x] 3.8b (2026-11-23, builds; not seen on phone; `ui/HairFan.kt`) App list as a **hair fan** (user approved 2026-11-23 in `preview/fan-lab.html`, https://claude.ai/artifact/5j12suowTbgTsfVYjokMrQ; `preview/list-lab.html` = the 4 looks compared). Picks: letter ring ON (outer ring of letters, ★ = most used; apps of the top letter fan out on 2 inner arcs), turned like a **dial** (finger moves around her head, ring follows 1:1; tap a ring letter = it snaps to the top), **Box arrows** bottom-left/right (tap = one letter, hold = repeat 400 ms then 260→110 ms, each shows the letter it goes to), **hair strands** in **Deep red** (fill #3A000D, crimson edge), she watches (eyes snap toward the finger, blinks; tap app = blink + crimson + opens), show motion OFF (smooth turn), **letter glitch** ~125 ms on every letter change (crimson/green split + 3 bars), font **Russo One**. In the app the fan grows from her real head (skin), not the stand-in. In the app: empty search = fan, typing = the old results grid. Her head = real skin frames (neutral / look left / look right / blink closed) drawn 2.6x screen width so the body runs off the bottom; head size/position is a guess (`hf`, `figureTop` in HairFan) and may need tuning. Long-press a fan app = Pin/Unpin + App info. Close = handle tap or Back (no pull-down in fan mode). Font: Russo One (`res/font/russo_one.ttf`, OFL in `third_party/`)
- [x] 3.9 Two-finger hold = status scan, "Readout" style (user approved 2026-11-23 in `preview/scan-lab.html`, https://claude.ai/artifact/F2CtQhMUyWR8RygsxWJVup; classes in `preview/class-lab.html`, https://claude.ai/artifact/3XmPEdJvXdPnibh8Dk9qPm). Hold 0.5 s with two fingers → red hit (C3), black panel (crimson edge, purple offset) snaps in under the clock, status icon strip on top (Wi-Fi, Bluetooth, data, airplane, silent, DND, location; on = bright, airplane/silent/DND crimson when on, off = dim + slash), lines each struck by a bolt from the top + green/crimson split as they snap in (45–60 ms apart), held 3.5 s, then 2 steps of bars. Lines: BATTERY % + 10-block bar + estimate under it ("FULL IN …" from Android while charging; else own drain-rate estimate, "LEARNING…" until enough data), CLASS NOW (+ ends in, crimson ≤ 5 min), NEXT CLASS (+ start time, in X / TOMORROW / weekday, crimson ≤ 10 min), ALARM, NOTIFS (unread count); "More info": SCREEN TIME TODAY, WEATHER. No storage, no network line. She reacts with one line (low battery / charging / class ending / next class soon / alarm soon / 0 unread / done for today). Split into:
  - [x] 3.9a (2026-11-23, builds; not seen on phone; `ui/StatusScan.kt`, `capri/PhoneStatus.kt`) Gesture + readout panel + icon strip + battery % + alarm + unread + her reaction lines (no classes yet)
  - [x] 3.9b (2026-11-23, builds; not seen on phone; `capri/BatteryTracker.kt`, samples kept in SharedPreferences "battery_tracker"; needs ≥ 3% drop over ≥ 15 min in the last 3 h) Battery estimate (charging: `BatteryManager.computeChargeTimeRemaining`; not charging: measured drain rate, LEARNING… first)
  - [x] 3.9c (2026-11-24, builds; not seen on phone; `capri/Timetable.kt` = `Timetable` (SharedPreferences "timetable") + `ClassChat` parser, hooked into `CapriBrain.understand` after `poses`; skips anything with alarm/wake/timer/remind) Classes: saved timetable + chat commands (`<subject> <days> <time>`, move, remove, clear, what's today/tomorrow; 1–6 without am/pm = pm; clash warning) + CLASS NOW / NEXT CLASS lines
  - [x] 3.9d (2026-11-24, builds; not seen on phone; `ui/ClassGrid.kt`, chat `classes` / `timetable` / `schedule` / `week` → `CapriBrain.consumeClasses()` → `classesOpen` in MainActivity; Back / Home / ✕ closes; drag on empty space scrolls; changes save at once) Week grid screen (Mon–Fri 7–18, tap empty = add 1 h, drag = move, bottom edge = longer, tap = rename / copy to days / delete, green now line); opened by chat `classes`
  - [x] 3.9e (2026-11-25, builds; not seen on phone; `capri/ScreenTime.kt`, `capri/Weather.kt`) Screen time today (Usage access, chat `usage`; total + most-used app, crimson at 5 h+) + weather (user picked rough phone location: chat `weather` asks for approximate location; Open-Meteo, position rounded to 0.1 deg, cached 30 min, refreshed on Home and on the scan). Both lines always at the bottom of the readout. New permissions: INTERNET, ACCESS_COARSE_LOCATION, PACKAGE_USAGE_STATS
Moving the phone:
- [x] 3.10 (2026-11-25, builds; not seen on phone; `capri/FaceDown.kt`) Face down = silent mode; picked up = "back online" + glitch-in, sound mode restored. User picks: works everywhere while the screen is on (home while showing + overlay service with screen-on/off receiver; never with the screen off), full silent if Do Not Disturb access (chat `quiet`) else vibrate, pickup on home = `CapriAway.appear()` + `brain.backOnline()` (on face down she `leave()`s), in other apps only the sound comes back. Face down 1 s (z < -8), up 0.3 s (z > -4). Only acts if the ringer was normal; only restores if you didn't change it meanwhile; the muted mark is saved (prefs "face_down")
- [ ] ~~3.11 Shake = heavy glitch bars, she undoes her last action~~ dropped by the user (2026-11-25): no shake-to-undo
Then:
- [x] 3.12 (2026-11-25, builds; not seen on phone; `data/Gestures.kt`, `ui/GestureScreen.kt`; user skipped the preview) Gesture settings screen, opened by chat `gestures` / `settings`: ON/OFF for all 10 gestures (on her: double-tap, hold, drag app, swipe; empty screen: letter, swipe up, double-tap, two down, two-finger hold; phone: face down). The 3 empty-screen triggers can be remapped to lock / flashlight / status scan / app list / week grid (`MainActivity.runGesture`). Saved in prefs "gestures", all on by default. Swiping her back in always works even if the swipe is off; face down off still restores sound if it was muted
- [x] 3.13 (2026-11-25, builds; not seen on phone; `capri/Contacts.kt` + commands in `CapriBrain.understand`) Chat commands: `call|phone|dial|ring <name>` (READ_CONTACTS asked once; opens the DIALER with the number typed in, never calls by itself; several matches = "CALL WHO?" pick row above the chatbox, 4 max, hides after 8 s), music `pause/stop/play/resume/next/skip/previous` (+ music/song/track; media keys), `wifi` / `data` / `internet` (Android quick panel) and `bluetooth` (settings page): apps can't flip them, `silent/mute`, `vibrate`, `sound on/unmute/normal` (silent falls back to vibrate without DND access, chat `quiet`). Help line lists them
- [x] 3.14 (2026-11-25, builds; not seen on phone; `capri/SettingsSearch.kt`, rows in `HomeScreen`) Live search in chatbox also shows contacts and settings. User picks: **labeled rows** (APPS icons as before, CONTACTS chips name + MOBILE/WORK, SETTINGS chips; a label only shows when 2+ kinds match; empty rows hidden) and **Android + Capri pages** (24 Android pages + Gestures, Week grid, Notification / Usage / DND access, overlay; Capri pages go through her chat word). Contacts only appear if Contacts access is already on (typing never asks); `call ` prefix is ignored. Tap contact = dialer (3.13), Android page = opens it + her line (`settingOpened`), falls back to main Settings

### Phase 4 — Her world
- [x] 4.1 (2026-11-25, approved + ported; builds; not seen on phone; `ui/Psyche.kt`: `Psyche.update` once a minute from `CapriSpriteFigure`; idle loop uses `PsycheKind` poses/gap/hold/glance/stare instead of the C4 pace; accent on the clock + speech bubble edge; night dozing still happens in CHAOTIC) Psyches (moods) by time of day / battery — preview first: `preview/psyche-lab.html`, https://claude.ai/artifact/FZixyRvdSHrggbHsHtcxNP. User picked 4 psyches: CALM 5–10:59, NORMAL 11–23:59, CHAOTIC 0–4:59, PROTECTIVE overrides at battery ≤ 15% or screen time ≥ 5 h. Tells: favorite poses, idle rhythm, accent color (user removed the PSYCHE tag under the clock); preview lets the user turn each on/off
- [x] 4.2 (2026-11-25, builds; not seen on phone) Psyche-specific reply lines in `CapriBrain` (`psy(normal, calm, chaotic, protective)`). User picked personality lines only: greeting, pokes 1/2/3+, hold, back after swipe, wake up, hi, thanks, unknown chat. Command confirmations stay the same in every psyche
- [x] 4.3 (2026-11-25, user picked **Bars + color flicker**; ported, builds; not seen on phone; `Psyche.switchedAt` / `Psyche.accent`, `SWITCH_MS` 250 + `SWITCH_BARS` 1/0.6/0.3 in `ui/CapriSprite.kt`; she also snaps to the new psyche's first favorite pose) Glitch effect on psyche switch — preview first: added to `preview/psyche-lab.html` (same link as 4.1). 3 styles to pick from: Bars + color flicker (0.25 s), Out and back in (0.9 s, like 3.4), Red hit (0.2 s, C3 flash + pose snap). Switch now + Slow ×4 buttons
- [x] 4.4 (2026-11-25, approved + ported; builds; not seen on phone; `ui/SetupScreen.kt`: `SetupItem` checks/lines, `Setup.line`, re-checks every 0.5 s; MainActivity `setupAllow` / `closeSetup`, home = RoleManager pop-up, location/contacts = Android pop-up, if Android says no at once it opens the settings page instead; `Prefs.setupSeen`) In-character permission onboarding. User picks: SETUP checklist screen (one row per permission, her line under each, crimson ALLOW → green ON + her reaction), opens once after the first boot + chat `setup`, preview first: `preview/setup-lab.html`, https://claude.ai/artifact/LJobUMgyoKHYfnHVs18czA. Rows: home app (NEEDED), overlay, notifications, usage, DND, rough location, contacts
- [x] 4.5 (2026-11-25, approved + ported; builds; not seen on phone; `SetupItem.BATTERY_SAVER` / `AUTO_LAUNCH` / `RECENTS_LOCK` in `ui/SetupScreen.kt`, ticks saved in prefs "setup" (`Setup.tick`); new permission REQUEST_IGNORE_BATTERY_OPTIMIZATIONS; auto launch opens Capri's app info page) Realme battery / auto-launch guide. User picks: a BATTERY section at the bottom of the setup screen (same preview, `preview/setup-lab.html`), all 3 fixes: Battery saver (Android's ignore-battery-optimization pop-up, turns ON by itself), Auto launch (opens Capri's app info → Battery usage: allow auto launch + background activity; chip becomes DONE? and you tick it yourself), Lock in recents (her instructions only, DONE? to tick)
- [x] 4.6 Phone wallpaper as the home background (user asked 2026-11-18, for later; current background looks bad). Split into:
  - [x] 4.6a (2026-11-25, builds; not seen on phone; `res/values/themes.xml` + `HomeScreen` root) Show the system wallpaper behind the launcher: `android:windowShowWallpaper=true` + transparent window background in the theme, and remove the solid home background in `HomeScreen.kt`. No permission needed, live wallpapers work, nothing is read from storage
  - [x] 4.6b (2026-11-25, approved + ported; builds; not seen on phone; `ui/Panels.kt` (prefs "panels"), `CapriColors.Panel.copy(alpha = Panels.alpha)` in HomeScreen Clock / SpeechBubble / chatbox / Dock, PANELS row on the Gestures screen, chat `panels` in CapriBrain; `preview/panel-lab.html`, https://claude.ai/artifact/Hs21NGnwWhSWPVYJqx9csx. User picks: clock + chatbox + bubble + dock all see-through and matched, cut corners, OFF/LIGHT 40%/MEDIUM 65% (start)/STRONG 85% on the Gestures screen + chat `panels` = next step) Readability: flat semi-transparent ink panels behind the clock, speech bubble and chatbox (flat color, no gradient), with a strength setting
  - [x] 4.6c (2026-11-25, builds; not seen on phone; also "change wallpaper" / "background"; search already had the Wallpaper page) Chat command `wallpaper` that opens Android's wallpaper picker (`Intent.ACTION_SET_WALLPAPER`)
  - [x] 4.6d (2026-11-25, approved + ported; builds; not seen on phone; `drawTear` + `BootPlan.tear` in `ui/BootOverlay.kt`, `BootDock.CLOCK` slot on the clock, home parts hidden while `BootDock.active` until struck, `enter.snapTo(1f)`, boot exit = `ExitTransition.None`; in `preview/boot-lab.html`. User picks: black glitches away in 3 steps of 83 ms (strips + green/crimson bars) right after the last flash while she glitches in; the clock is struck by lightning at the same moment as chatbox + apps; boot ends with a snap, no 250 ms fade. Preview now also strikes everything at once, like the app) Boot: after the last red flash, the wallpaper is what appears behind her
  - Don't read the wallpaper image with `WallpaperManager.getDrawable()`: it needs storage permission on new Android and isn't needed

### Phase 5 — Convenient extras (one feature per step)
- [x] 5.1 (2026-11-25, approved + ported; builds; not seen on phone; `capri/Suggest.kt` (counts app opens from Usage events, cached 10 min per hour slot), `NowRow` + tap-to-open `SpeechBubble` in HomeScreen, `MainActivity.refreshNow` on every Home + after apps load, `CapriBrain.suggestApp`; `preview/suggest-lab.html`, https://claude.ai/artifact/5cfQhvjcjFUoDmMnkM7QXf) Smart suggestions (usage stats). User picks: NOW row of 4 apps above the chatbox (hidden while typing, skips dock apps, snaps with a glitch when picks change) + she sometimes names the top one on Home (max once per 30 min, only a clear favorite; bubble = tap to open); learns from Usage access (last 4 weeks); time of day ±1 h, weekdays and weekends apart
- [x] 5.2 (2026-11-25, builds; not seen on phone; user skipped the preview; `ui/NotifCards.kt` fed by `CapriNotifListener`, `NotifStack` in `CapriStage`, `MainActivity.openNotif`) Notification bubbles. User picks: cards show app + title (usually the sender), never the message text; up to 3 on her right (+N), new ones sit at the top edge for 83 ms then snap down beside her with a green/crimson glitch; tap = red hit + opens its own action (else the app), auto-cancel ones clear; swipe sideways 60 dp = 2 glitch steps, then dismissed on the phone too. Needs Notification access. May overlap her right arm: tune width/position after seeing it
- [x] 5.3 (2026-11-29, approved + ported; builds; not seen on phone; `ui/Vault.kt` (`Vault` state + `VaultPanel` in HomeScreen), `MainActivity.unlockVault`; `preview/vault-lab.html`, https://claude.ai/artifact/Ej9SzRfH4ps6aj2Qnwb6Jo) Vault (hidden apps). User picks: **draw a V** on the empty home screen opens it (V no longer opens V-apps; they're still in search / app list), **Android's own unlock** (BiometricPrompt: fingerprint / face / screen-lock PIN, permission USE_BIOMETRIC; no screen lock = opens anyway + she nags), look **A · Readout** (black panel under the clock like the status scan, each app struck by a bolt one after another, crimson 70 ms + split 83 ms). Tap = red hit + opens (stays hidden); hold = OPEN / UNHIDE (2 glitch steps, back in the app list); tap outside / Back = 2 steps of bars; leaving Home (onStop, Home press) locks it at once. Hidden apps stay out of search, app list, letters, NOW, chat and dock. Chat `unhide` removed; the V is never mentioned in her help line
- [x] 5.4 (2026-11-29, approved + ported; builds; not seen on phone; `capri/Focus.kt` (prefs "focus"), `ui/FocusUi.kt` (`FocusLengths`, `FocusPick`), `overlay/FocusGuardView.kt`, focus clock in `HomeScreen.Clock`, `MainActivity.startFocus/beginFocus/quitFocus`; `preview/focus-lab.html`, https://claude.ai/artifact/Wuu5ntjb4m21C9t46GpAge) Focus mode. User picks: **Guard** (overlay service catches a blocked app however it opens), bounce **B · she appears over it** (mini Capri arms crossed + her line ~1.15 s, then C3 red hit + Home; home then says "Told you."), **she suggests, you pick** (BLOCK THESE list, pre-ticks 30+ min/day avg over 7 days from Usage access, never phone / texts / clock / calendar / music / maps / productivity / Capri; first start shows it, chat `focus apps` or APPS edits), start by **chat** (`focus`, `focus 25`, `focus 1h`), **hold the clock** (15/25/45/60/APPS row) and the remappable gesture job **FOCUS**. While on: clock = crimson countdown + draining bar + ENDS/NOW, **DND** on if DND access (only undone if still hers), **she stands guard** (`arms_crossed_annoyed`, no idle moves, guard poke lines). End: red hit + verdict (counts tries); quit early = chat `focus off` or hold the clock again (no hold-to-end, user skipped it). Ends on time even in other apps (timer in the overlay service + MainActivity)
- [x] 5.5 (2026-11-29, approved + ported; builds; not seen on phone; `ui/WidgetPage.kt` (`Widgets` store in prefs "widgets" + `WidgetPage`, `pageLayer`, `PageSwitchBars`), `AppWidgetHost` + add flow in MainActivity (`addWidget`, `pickWidget`, `configureOrPlace`, `placeWidget`, `widgetAction`); `preview/widget-lab.html`, https://claude.ai/artifact/VUfax9b7VAerLdFJix3FXS) Widgets. User picks: **own page, swipe right** (straight swipe right on the empty home screen, new gesture SWIPE_RIGHT on the Gestures screen; swipe left / Back / Home = back; pages swap with a 2-step glitch + bars, home stays composed but hidden), **in her panels** (PANELS strength, cut corners, thin crimson edge, 72 dp rows, 1–5 rows), she **peeks from the right edge** (`idle_look_left`, `idle_smirk` while a widget is over her), page has its own chatbox + her line box. **Add = chat `widgets`** (Android's ACTION_APPWIDGET_PICK; bind dialog / widget setup screen if needed; struck in with the page's red hit). **Drag a widget onto her** (hold 0.4 s still, then drag; quick taps/scrolls stay the widget's) = red hit + BIGGER / SMALLER / REMOVE / CANCEL. New widgets go at the bottom (no reordering: user didn't pick it)
- [x] 5.6 (2026-11-29, approved + ported; builds; not seen on phone; `ui/MusicCard.kt` (`NowPlaying` follows Android media sessions, started by `CapriNotifListener` while Notification access is on; `MusicCard` in `CapriStage`), `MainActivity.musicTrack/musicTap`, `CapriBrain.musicTrack/musicTap`; `preview/music-lab.html`, https://claude.ai/artifact/6bjppaK9HzrLhyBS5qgcCF) Music controls. User picks: **card in her hand** (her LEFT = left side of the screen, since the notification cards are on her right; position is a guess, `BiasAlignment(-1f, 0.25f)`, 42% wide), **cover art + song/artist + thin crimson progress bar + drawn ⏮ ⏯ ⏭**, **swipe the card** left = next, right = previous. Shows while playing; paused = dimmed, gone after 10 min paused or when stopped (a session already paused when Capri starts stays hidden). Glitch (2 × 83 ms, green + crimson copies) in, out and on every track change. Her **lines**: card taps answered at once; songs changing by themselves get a comment at most every 5 min (`MUSIC_LINE_GAP_MS`), home only. Hidden while she is swiped away. No beat motion
- [x] 5.7 (2026-11-29, approved + ported; builds; not seen on phone; `capri/Backup.kt` (JSON file, `compare` / `apply`), `ui/BackupPanel.kt` (`BackupUi` + `BackupPanel` in HomeScreen), `MainActivity.startBackup/startRestore/restoreNow/restoreCancel` (CreateDocument / OpenDocument "*/*"), `AppGrab.strikeAll` (several dock slots at once); `preview/backup-lab.html`, https://claude.ai/artifact/1N3Y2BBXouvuzkGpPueMYt) Backup / restore. User picks: **a file you pick** (chat `backup` = Android's save screen, default name capri-backup-DATE.json; chat `restore` = file picker; both also in the chatbox search), **dock + settings only** (pinned apps, gesture on/off + remaps, panel strength, battery guide ticks; never hidden apps, classes, focus list or widgets), **readout panel** (backup: red hit once saved, lines struck in + file name, 3.5 s, bars), **show, then confirm** (restore: now -> file per part, crimson = you lose pins / apps not on this phone (skipped); nothing changes until RESTORE = red hit, lines glitch to the new values, changed dock slots struck; CANCEL / tap outside / Back = bars). Not her file = she refuses. Leaving home drops an open RESTORE question

### Phase 6 — Voice
- [ ] 6.1 Add Vosk + model download
- [ ] 6.2 Push-to-talk (long-press Capri) with on/off switch
- [ ] 6.3 "Hey Capri" wake word with its own switch

### Phase 7 — Offline AI
- [ ] 7.1 Add llama.cpp (or MediaPipe) and model download in settings
- [ ] 7.2 Capri personality prompt; unknown chat goes to the AI
- [ ] 7.3 Load on demand, unload when idle

### Phase 8 — GitHub release
- [ ] 8.1 README screenshots with the stand-in skin, skin guide
- [ ] 8.2 Release APK on GitHub

## Ideas backlog (not scheduled yet; the user picks what becomes a step)

Making her feel alive:
- She looks toward your finger when you touch the screen (`idle_look_left` / `idle_look_right`)
- Red flash takeover whenever she runs a command (opening an app, alarm, screenshot)
- Short glitch tear on her sprite when she changes pose
- Phone buzz (haptics) in time with the red flashes
- Optional sound effects with an on/off switch (boot crackle, flash hits)
- Short re-entry animation when you come back home from an app (not the full boot)
- Background that shifts with the time of day
- A "reach toward the screen" frame added to the local skin to make B2 look better

## Rules that never change

- Never bundle official or CapriCore art in the repo. Real sprites live only in the git-ignored `app/src/debug/assets/skin/`.
- **Safe standing poses only, forever.** The app uses only the frames in `CapriSkin.ALLOWED` (`ui/CapriSprite.kt`):
  neutral, smirk, hand on hip, arms crossed, shrug, thinking, look left/right, wave (+ blink/mouth/wave building blocks).
  Never add sitting, crouching, lying-down, leaning or chin-rest poses, or frames with odd eyes
  (surprised, excited, attentive, sleepy, skeptical, laughing, annoyed, point, happy = open grin). Never suggest them again.
- Flat colors, no gradients/glow. Full body on home, no box around her.
- **Motion copies the show** (user choice 2026-11-23, replaces the old "smooth motion, no snaps" rule):
  she mostly holds still, expressions snap (0–83 ms) and hold, blinks are quick, hair is rigid.
  Numbers in `CAPRI_REFERENCE.md`. Don't add constant sway/breathing/hair ripple back without asking.
- Capri's voice: playful, cocky, teasing. Never polite-assistant tone.
- Package ID `io.github.kurtking514_byte.capricorn` must never change.
