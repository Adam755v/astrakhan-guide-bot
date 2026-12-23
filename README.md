# PUKEY GODDESS SHOT TRICK — Native Android game

A compact custom Android game engine built in Java and OpenGL ES 2.0. The game loop, renderer, world simulation, input, character animation controller and HUD run natively. There is no WebView, browser runtime, HTML or JavaScript game layer.

## Native engine architecture (v0.11.0)

- `MainActivity`: Android lifecycle, immersive landscape mode, pause/resume and save on pause.
- `GameSurfaceView`: hardware-accelerated OpenGL ES 2.0 surface with a continuous frame loop.
- `GameRenderer`: GLSL shaders, perspective camera, depth-buffered 3D room geometry, transparent world-space Famm billboard, HUD portrait cut-in and scene rendering.
- `GameWorld`: player state, collision, proximity interaction, quest progression, mirror/secret-room state and SharedPreferences saves.
- `GameInput`: thread-safe multi-source input, movement, camera yaw/pitch and interact events.
- `GameHudView`: native Canvas HUD with independent pointer IDs for joystick, camera-look and sprint. Two or more fingers can move, look and sprint simultaneously.
- `CharacterAnimator`: procedural state/clip controller for idle, listening, talk, greet, toast/salute, wave, think, laugh, point, nod, shrug, surprise, annoyed, worried, celebrate, shy and inspect.
- `famm_portrait.webp`: supplied portrait used as a masked world-space 2D sprite behind the bar counter and as a dialogue/menu cut-in.

## World and gameplay

- First-person 3D gothic bar with a tiled floor, bar counter, bottle-shaped decorative props, shelves, neon pointed-arch windows, columns, side tables and lighting.
- Famm is drawn in world coordinates behind the bar counter; the depth buffer makes the counter occlude the bottom of her sprite.
- Native joystick movement, sprint, two-axis look and interact action support simultaneous pointers.
- Three fantasy elixir artefacts are non-consumable quest keys. They activate a mirror and reveal a secret chamber.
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

GitHub Actions runs `gradle clean assembleDebug` with Java 17 and Android SDK 35. The artifact is named `Pukey-Goddess-Native-Android-debug-v0.11`.

## Honest animation scope

The renderer now places the supplied Famm artwork inside the actual 3D world instead of drawing a cuboid stand-in. The current portrait is still one image, animated by a procedural clip controller; it is not a full frame-by-frame original sprite atlas. I have not retrieved external animation packs or voice banks. This engine is ready for authorized, safe sprite sheets to be added later; it does not pretend the original animation set is present.
