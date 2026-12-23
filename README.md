# Pandæmonium: Mirror of Memories — Native Android game

A first-person fantasy exploration game built in Java and OpenGL ES 2.0. Rendering, input, character state, dialogue, puzzle logic and save data run natively on Android. There is no WebView or browser game layer.

## Native engine (v0.16.0)

- `MainActivity`: immersive landscape mode, Android lifecycle and pause/resume.
- `GameSurfaceView`: continuous OpenGL ES 2.0 rendering surface.
- `GameRenderer`: GLSL shaders, perspective camera, depth-buffered 3D lounge, rune chandelier, display shelves, world-space character sprite and portrait cut-in.
- `GameWorld`: first-person movement, collision, proximity interaction, dialogue, three memory sigils, mirror gate, secret-room discoveries, rune puzzle and local save/load.
- `GameInput`: movement, sprint, camera yaw/pitch and interact events.
- `GameHudView`: native Canvas controls with independent pointer IDs, so movement, looking and sprinting can be used at the same time.
- `CharacterAnimator`: idle, listening, talk, greet, wave, think, laugh, point, nod, shrug, surprise, annoyed, worried, celebrate, shy and inspect states.
- `CharacterSpriteAtlas`: optional frame-based animation player with per-frame timing and loop/one-shot playback.
- `famm_portrait.webp`: in-world still fallback.
- `famm_dialogue.webp`: portrait crop from the image supplied for this project, shown on the menu and beside dialogue.

## Story loop

1. Explore the gothic lounge and talk to Famm.
2. Find three floating memory sigils displayed on stone plinths.
3. Activate the mirror to open the sealed chamber.
4. Discover the painting, memory shard and small light-spirit.
5. Solve the three-symbol rune sequence and return to Famm.

The sigils are quest markers and cannot be consumed. The project is focused on exploration, character conversation and a symbolic puzzle.

## Sprite atlas import

To enable frame-by-frame character art, place these files in `app/src/main/assets/`:

- `character_atlas.webp` — transparent RGBA atlas.
- `character_animations.json` — manifest based on `character_animations.template.json`.

Each animation key must match a `CharacterAnimator.Clip` name. Every frame contains `x`, `y`, `w`, `h`, and optional `durationMs`. Animations can loop or play once. Missing clips fall back to IDLE; a missing or invalid atlas falls back to the portrait.

**Honest asset status:** the supplied illustration is a static portrait, not an animation sheet. The atlas player is implemented, but this repository still has no full frame-by-frame artwork. The template rectangles are examples only. Famm therefore still uses the single portrait image until real, suitable animation frames are supplied.

## Controls

- Left thumb joystick — move and strafe.
- Right thumb — look horizontally and vertically.
- **БЕГ** — hold to sprint.
- **E / ДЕЙСТВИЕ** — interact.
- Tap the dialogue panel to continue.
- Android Back — pause menu.

## Build

GitHub Actions runs `gradle clean assembleDebug` with Java 17 and Android SDK 35. The debug APK artifact is named `Pandemonium-Native-Android-debug-v0.16.0`.


## Character gallery (v0.16.0)

- A separate native Android gallery opens from the title screen.
- Cards show image, title, category and author/credit line.
- Tap a card to view the image full-screen with its source and notes.
- The gallery reads `app/src/main/assets/gallery/index.json` and corresponding local files.
- Keep this catalogue limited to artwork that is appropriate for the intended age rating and cleared for this project. External artist work should retain its source and credit; this project does not scrape or redistribute third-party galleries.


## Gallery updates (v0.16.0)

- The native Famm gallery can import multiple images using Android's system file picker.
- Imported images remain available after closing the app through persisted document permissions and local metadata.
- Long-press an imported card to edit its title, artist, source and category.
- Large images are downsampled for gallery previews to reduce memory use.
- No network scraping is performed by the app; only local files selected by the user are added.
- Keep the gallery limited to material appropriate for the intended age rating and cleared for use. Do not add images depicting alcohol use or gambling.
