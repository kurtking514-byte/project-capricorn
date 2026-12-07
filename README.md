# Project Capricorn

> *A personality construct that lives in your Android home screen.*
> Offline-first, free, fan-made tribute to **Cyberpunk: Edgerunners 2**.

Capri is an Android launcher built around Capri (Project Capricorn). She projects herself onto your home screen,
and you run your phone through her chatbox, gestures and voice. No account, no cloud AI, no ads.
Her voice recognition and her "brain" run on the phone itself.

| Home | App list | Status scan | Setup |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/home.png" width="200" alt="Home screen: Capri, clock, speech bubble, chatbox and dock"> | <img src="docs/screenshots/app-list.png" width="200" alt="Swipe-up app list as a fan of hair strands with a letter ring"> | <img src="docs/screenshots/status-scan.png" width="200" alt="Two-finger hold status readout: battery, classes, alarm, notifications, screen time, weather"> | <img src="docs/screenshots/setup.png" width="200" alt="Setup checklist with a line from Capri under each permission"> |
| Chat with her | Her hair is the app list | Two-finger hold | Permissions, in character |

*Capri's sprites are the author's own drawings (see [Art & skins](#art--skins)).*

## Status

🚧 **In development.** Everything below is built; testing on a real phone is ongoing.
Beta APKs are on the [Releases](https://github.com/kurtking514-byte/project-capricorn/releases) page.

## What she does

**On your home screen**
- She stands over your own wallpaper, mostly still like in the show: expressions snap, blinks are quick, red glitches on every change.
- Wordless boot: red flashes, she glitches in, raises her hand, and lightning strikes the clock, chatbox and dock into place (about 1 second).
- Moods ("psyches") by time of day and battery: calm in the morning, chaotic at night, protective when the battery is low or you've been on your phone for hours.
- Reacts to the phone: charger in, low battery, new notifications (she says which app, never the message).
- Notification cards beside her, a music card in her hand, and a NOW row that suggests the apps you usually open at this time.
- HUD clock, readable see-through panels (strength setting: `panels`).

**Chat** (type in her chatbox)
- Open any app by name. Results show apps, contacts and settings as you type.
- `alarm 7:30`, `timer 10 min`, `photo`, `call mom`, `flashlight`, `screenshot`, `lock`
- Music: `pause`, `play`, `next`, `previous`. Sound: `silent`, `vibrate`, `sound on`. `wifi` and `bluetooth` open their panels.
- Classes: `math mon 8 to 9`, `what's today`, `classes` (week grid you can drag classes around in)
- `focus 25`: focus mode. She blocks the apps you pick and stands guard until the time is up.
- `widgets`, `wallpaper`, `backup`, `restore`, `setup`, `gestures`, `help`
- With her brain downloaded, anything that isn't a command gets a real (short, cocky) reply.

**Gestures**
- On her: tap = she reacts, double-tap = repeat your last command, hold = talk to her, drag an app onto her = pin / info / uninstall / hide, swipe her sideways = send her away (swipe again to bring her back).
- On the empty screen: draw a letter = open an app starting with it, swipe up = app list, swipe right = widget page, double-tap = lock, two fingers down = flashlight, two-finger hold = status scan.
- Phone face down = silent until you pick it up.
- Each gesture can be switched off, and double-tap, two fingers down and two-finger hold can do other jobs (`gestures`).

**Voice** (optional, offline)
- Hold her and speak (push-to-talk), or turn on **"Hey Capri"** (`wake on`, home screen only).
- Uses a 40 MB speech model you download once (`voice`). Nothing you say leaves the phone.

**Her brain** (optional, offline)
- A small AI model (Qwen2.5 0.5B, 547 MB, downloaded once with `brain`) that runs on the phone.
- Only loads when you talk to her and unloads again when you stop. `brain delete` removes it.
- Needs a 64-bit phone with about 3 GB of RAM or more.

**Also:** mini Capri that floats over other apps (`overlay`), a hidden-apps vault behind your fingerprint or PIN,
and backups of your dock and settings to a file you pick.

## Install

1. On your phone, download the latest `Capri-v….apk` from **[Releases](https://github.com/kurtking514-byte/project-capricorn/releases)**.
2. Open it. If Android asks, allow installing apps from your browser or file manager.
3. Press your phone's Home button and pick **Capri** as the default home app. Her setup checklist opens on first start.

Later versions install over it, keeping your settings. If you built Capri yourself before, uninstall that copy first
(a self-built copy has a different signature).

### Build it yourself
1. Install [Android Studio](https://developer.android.com/studio).
2. Clone this repo and open the folder in Android Studio.
3. Connect your phone with USB or wireless debugging, then press **Run**.
4. Press your phone's Home button and pick **Capri** as the default home app. Her setup checklist opens on first start.

Requires Android 9 or newer. If Gradle fails with an error that only shows a Java version (like `25.0.4`),
set **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK** to version 17 or 21.

## Permissions

Everything except the home app is optional. Her setup screen (`setup`) asks for each one, with a line on why.

| Permission | What it's for |
|---|---|
| Home app | Being your home screen (needed) |
| Accessibility service | Mini Capri over other apps, lock screen, screenshot, focus mode's guard. It can't read what's on your screen |
| Notification access | Notification cards and her reactions (app name and title only), music card |
| Usage access | Screen time, app suggestions, focus mode's app picks |
| Do Not Disturb access | Real silence when face down or in focus mode |
| Approximate location | Weather, rounded to about 10 km |
| Contacts | `call <name>` and contacts in search |
| Microphone | Push-to-talk and "Hey Capri", processed on the phone |
| Biometrics | Unlocking the hidden-apps vault |
| Alarms, uninstall dialog, battery optimization | `alarm` / `timer`, uninstalling an app you drop on her, staying alive on phones that kill background apps |
| Internet | The three things below, nothing else |

### What goes online
- **Weather:** your position, rounded to about 10 km, is sent to [Open-Meteo](https://open-meteo.com) (only after you allow location).
- **Voice model** (40 MB, from alphacephei.com) and **brain** (547 MB, from huggingface.co): downloaded once, only when you ask.

No account, no analytics, no cloud AI. Your chats, voice, notifications and usage stay on the phone.

## Art & skins

Capri's sprites (`app/src/main/assets/skin/`) are **drawn by the author** of this repo and released under the
same [MIT License](LICENSE) as the code. No art from the show or the game is included. To swap in your own frames,
see the **[skin guide](SKINS.md)**.

## Credits

- UI look (ink + cyan + crimson + acid, cut corners, transmission panel) is inspired by [CapriCore](https://github.com/CapriChooms), a fan-made Capri desktop companion. No CapriCore code or artwork is included here.
- Fonts: [Exo 2](https://github.com/googlefonts/Exo-2.0) and [Russo One](https://fonts.google.com/specimen/Russo+One), SIL Open Font License (`third_party/`).
- Speech recognition: [Vosk](https://alphacephei.com/vosk/) and its `vosk-model-small-en-us-0.15` model (Apache 2.0). The model is downloaded on request, not bundled.
- On-device AI: [MediaPipe LLM Inference](https://ai.google.dev/edge/mediapipe/solutions/genai/llm_inference) (Apache 2.0) running [Qwen2.5-0.5B-Instruct](https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct) by the Qwen team (Apache 2.0). The model is downloaded on request, not bundled.
- Weather data by [Open-Meteo.com](https://open-meteo.com) (CC BY 4.0).

## Disclaimer

Fan project. Not affiliated with, endorsed by, or connected to CD PROJEKT RED, Studio Trigger, or Netflix. *Cyberpunk*, *Cyberpunk: Edgerunners* and all related characters belong to their respective owners.

## License

Code is released under the [MIT License](LICENSE).
