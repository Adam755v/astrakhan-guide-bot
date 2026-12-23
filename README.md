# PUKEY GODDESS SHOT TRICK — Native Android game

A custom Android game engine built in Java and OpenGL ES 2.0. The game loop, renderer, world simulation, input, character animation controller and HUD run natively. There is no WebView, browser runtime, HTML or JavaScript game layer.

## Native engine architecture (v0.12.0)

- `MainActivity`: Android lifecycle, immersive landscape mode, pause/resume and save on pause.
- `GameSurfaceView`: hardware-accelerated OpenGL ES 2.0 surface with a continuous frame loop.
- `GameRenderer`: GLSL shaders, perspective camera, depth-buffered 3D room geometry, transparent world-space character sprite, HUD portrait cut-in and scene rendering.
- `GameWorld`: player state, collision, proximity interaction, quest progression, mirror/secret-room state and SharedPreferences saves.
- `GameInput`: thread-safe multi-source input, movement, camera yaw/pitch and interact events.
- `GameHudView`: native Canvas HUD with independent pointer IDs for joystick, camera-look and sprint. Two or more fingers can move, look and sprint simultaneously.
- `CharacterAnimator`: procedural state/clip controller for idle, listening, talk, greet, wave, think, laugh, point, nod, shrug, surprise, annoyed, worried, celebrate, shy and inspect.
- `CharacterSpriteAtlas`: optional frame-based animation player. It reads a JSON manifest, selects atlas rectangles by clip, and supports per-frame timing and loop/one-shot playback.
- `famm_portrait.webp`: current still-image fallback used in the world and dialogue/menu cut-ins.

## Sprite atlas import

The renderer now supports one transparent atlas texture plus a manifest. To enable it, place these two files in `app/src/main/assets/`:

1. `character_atlas.webp` — RGBA atlas containing the animation frames.
2. `character_animations.json` — copy and adapt `character_animations.template.json`.

Each animation key must match a `CharacterAnimator.Clip` name. Every frame contains `x`, `y`, `w`, `h`, and optional `durationMs`. An animation has `loop: true` for repeating motion or `loop: false` for a one-shot gesture. If a clip is missing, the player falls back to IDLE; if the atlas itself is absent or invalid, the renderer uses the current portrait without crashing.

The template contains example rectangles only. It is not a real atlas, and this repository currently does **not** contain a full frame-by-frame character pack. The current character image remains a single still image until actual frame art is added.

## World and gameplay

- First-person 3D gothic room with a tiled floor, counter, shelves, neon pointed-arch windows, columns, side tables and lighting.
- The character is drawn in world coordinates behind the counter; the depth buffer makes the counter occlude the lower part of the sprite.
- Native joystick movement, sprint, two-axis look and interact action support simultaneous pointers.
- Three glowing, non-consumable fantasy artefacts act as quest keys. They activate a mirror and reveal a secret chamber.
- The second area includes a painting, memory shard, small spirit, rune puzzle and ending dialogue.
- Local save/load; no network permission and no external runtime downloads.

## Controls

- Left thumb joystick — move and strafe.
- Right thumb — look left/right and up/down.
- **БЕГ** — hold to sprint.
- **E / ДЕЙСТВИЕ** — interact.
- Tap dialogue panel to continue.
- Back button opens pause menu.

## Build

GitHub Actions runs `gradle clean assembleDebug` with Java 17 and Android SDK 35. The artifact is named `Pukey-Goddess-Native-Android-debug-v0.12`.

## Honest animation scope

This update adds the actual atlas renderer/import path, not missing artwork. The atlas manifest and texture are optional; until real frame images are installed, the game deliberately remains on its existing portrait fallback. The procedural pose controller is still available for all current interaction states.
