# Pandæmonium: Mirror of Memories — Native Android game

A first-person fantasy exploration game built in Java and OpenGL ES 2.0. Rendering, input, character state, dialogue, puzzle logic and save data run natively on Android. There is no WebView or browser game layer.

## Native engine (v0.17.0)

- `MainActivity`: immersive landscape mode, Android lifecycle and pause/resume.
- `GameSurfaceView`: continuous OpenGL ES 2.0 rendering surface.
- `GameRenderer`: GLSL shaders, perspective camera, depth-buffered 3D lounge, rune chandelier, display shelves, world-space character sprite and portrait cut-in.
- `GameWorld`: first-person movement, collision, proximity interaction, dialogue, three memory sigils, mirror gate, secret-room discoveries, rune puzzle and local save/load.
- `GameInput`: movement, sprint, camera yaw/pitch and interact events.
- `GameHudView`: native Canvas controls with independent pointer IDs, so movement, looking and sprinting can be used at the same time.
- `CharacterAnimator`: idle, listening, talk, greet, wave, think, laugh, point, nod, shrug, surprise, annoyed, worried, celebrate, shy and inspect states.
- `CharacterSpriteAtlas`: optional frame-based animation player with per-frame timing and loop/one-shot playback.
- `famm_portrait.webp`: in-world still fallback.
- `famm_dialogue.webp`: dialogue/menu portrait crop.

## Story loop

1. Explore the gothic lounge and talk to Famm.
2. Find three floating memory sigils displayed on stone plinths.
3. Activate the mirror to open the sealed chamber.
4. Discover the painting, memory shard and small light-spirit.
5. Solve the three-symbol rune sequence and return to Famm.

The sigils are non-consumable quest objects. The game loop is focused on exploration, character conversation and a symbolic puzzle.

## Sprite atlas import

To enable frame-by-frame character art, place these files in `app/src/main/assets/`:

- `character_atlas.webp` — transparent RGBA atlas.
- `character_animations.json` — manifest based on `character_animations.template.json`.

Each animation key must match a `CharacterAnimator.Clip` name. Every frame contains `x`, `y`, `w`, `h`, and optional `durationMs`. Animations can loop or play once. Missing clips fall back to IDLE; a missing or invalid atlas falls back to the portrait.

**Honest animation status:** the portrait is a still image, not a frame-by-frame animation sheet. The atlas player is implemented, but this repository still has no full animation artwork. Famm therefore still uses the single portrait until suitable frames are supplied.

## Character gallery (v0.17.0)

- A separate native Android gallery opens from the title screen.
- Multi-select image import uses Android's system document picker.
- Imported files remain available after closing the app when the document provider supports persisted read permission.
- Category filters are generated from the catalogue: portraits, expressions, poses, official art, fan art and any custom category entered by the user.
- Tap a card for full-screen viewing.
- Long-press an imported card to edit its title, artist, source URL, category and permission/usage note, or remove its card from the gallery. The original file on the device is not deleted.
- Preview images are downsampled to reduce memory use; the full-screen viewer uses a larger preview.
- The bundled catalogue is `app/src/main/assets/gallery/index.json`; each item records its file, title, author, source, category, permission note and optional note.
- The gallery is a passive artwork viewer. It does not implement real-money betting, gambling services, or consumption of substances.

External image files are not silently copied into this repository. Add the source files you have cleared from the device picker, then fill in the author, source and permission note for each image. The gallery does not scrape websites or extract assets from another application.

## Reference pages

- Alliance Arts' current fan-content guidance: https://alliance-arts.co.jp/en/news-detail/2794/
- Alliance Arts' Japanese reference/materials page: https://alliance-arts.co.jp/news-detail/2793/

These pages are source references only; the app does not download or bundle their artwork automatically.

## Controls

- Left thumb joystick — move and strafe.
- Right thumb — look horizontally and vertically.
- **БЕГ** — hold to sprint.
- **E / ДЕЙСТВИЕ** — interact.
- Tap the dialogue panel to continue.
- Android Back — pause menu.

## Build

GitHub Actions runs `gradle clean assembleDebug` with Java 17 and Android SDK 35. The debug APK artifact is named `Pandemonium-Native-Android-debug-v0.17.0`.
