# Skin guide

Capri is drawn from a **skin**: a folder of PNG frames. The repo ships the author's own Capri sprites
(the ones in the README screenshots), under the same MIT license as the code. You can swap in your own frames
the same way. If the folder is missing, she falls back to a simple figure drawn in code.

## Where the frames go

```
app/src/main/assets/skin/
    neutral.png
    idle_smirk.png
    ...
    meta.json        (optional)
```

- Every build packs it: debug (Android Studio's **Run**) and release alike.
- `./gradlew assembleDebug -Pstandin` makes a build without the skin, showing the code-drawn figure.
- `-Pemulator` adds the x86_64 libraries so the app runs on a PC emulator (never ship that build).

## The frames

Only `neutral.png` is required. Every other frame is optional: when one is missing, she uses `neutral` (or a close match) instead.

| File | What it's used for |
|---|---|
| `neutral.png` | **Required.** Her normal stance, eyes open, mouth closed |
| `idle_smirk.png` | Smug moments: holding her, plugging in the charger, her brain's replies |
| `hand_on_hip_smirk.png` | Sass: one poke, dropping an app on her |
| `arms_crossed_annoyed.png` | Too many pokes, low battery, standing guard in focus mode |
| `idle_shrug.png` | A second poke, idle moves |
| `idle_thinking.png` | Thinking (her offline brain), idle moves |
| `idle_look_left.png`, `idle_look_right.png` | Looking toward your finger, a new notification, peeking at the widget page |
| `idle_wave_raise.png` | The boot: her hand up as the lightning strikes |
| `idle_blink_half.png` | Heavy eyelids at night |
| `idle_blink_closed.png` | Blinks, dozing at night |
| `idle_mouth_small.png`, `idle_mouth_wide.png` | Talking (the mouth flips between these and `neutral`) |
| `idle_mouth_round.png` | Allowed, not used right now |
| `idle_wave_a.png`, `idle_wave_b.png` | Waving |

**Only these names are ever loaded.** Anything else in the folder is ignored on purpose. The app sticks to
safe standing poses: no sitting, crouching, lying down, leaning or chin-rest frames, and no odd-eyes
expressions. Adding such files does nothing.

The same frames are used everywhere she appears: the home screen, the boot, the mini Capri over other apps,
and her head in the hair-fan app list (`neutral`, the two look frames and `idle_blink_closed`).

## Drawing rules

- **PNG with a transparent background.**
- **Every frame is the same square size.** About 512 to 768 px works well (the frames this was made with are 627 × 627).
  Bigger frames cost memory: each one takes width × height × 4 bytes once loaded, and up to 8 are kept.
- **Same scale and position in every frame.** She stands in the middle with her feet on the same ground line,
  **93% of the way down** the frame. Expressions snap from one frame to the next, so anything that moves
  between frames will look like a jump.
- Change only what the pose needs (the mouth frames should differ from `neutral` only around the mouth,
  the blink frames only around the eyes).

## meta.json (optional)

Tells the app where the top of her head (including hair) is in each frame, from `0` (top edge) to `1`
(bottom edge). The speech bubble sits just above that point. Frames without an entry use `0.09`.

```json
{
  "top": {
    "neutral": 0.0925,
    "idle_smirk": 0.0909,
    "idle_wave_raise": 0.07
  }
}
```

## Check it

1. Put the frames in `app/src/main/assets/skin/` and press **Run** in Android Studio.
2. In her chatbox, type `poses`: she shows every pose once, 2 seconds each.
3. If something jumps when she changes pose, that frame's scale or position is off.

## Art rules

- Only use art you made yourself or have permission to use.
- **Every APK contains the skin.** If you swap in frames you're not allowed to share, keep that build to yourself
  and don't commit those frames.
- Never commit official show art or anyone else's sprites.
