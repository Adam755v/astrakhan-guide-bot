# PUKEY GODDESS SHOT TRICK — Android fan project

An offline Android fan-game prototype centred on Famm Sul and a walkable gothic neon bar. It uses the character portrait supplied by the project owner. The bar is rendered in WebGL; Famm appears as a separate 2D portrait layer.

## Version 0.5.0

- Android app, landscape gameplay, hardware-accelerated WebView, offline assets.
- First-person WebGL bar: walls, floor, counter, shelves, columns, furniture, lamps, collision, minimap.
- Walk, turn, sprint, touch-drag camera, camera bob, atmospheric particles.
- Famm portrait from the supplied image, displayed in the main menu and during nearby dialogue.
- Character presentation states: idle sway, talking motion, happy, surprised, annoyed, and blink overlay.
- Proximity interaction, dialogue, journal, local autosave/manual save, optional synthesized sound effects.
- Three collectible fantasy elixirs act as magical keys to activate the mirror; they are not consumed.
- Hidden room, painting, memory shard, small spirit, and a rune-memory sequence puzzle.

## Controls

- ▲ / ▼ — move forward / backward.
- ◀ / ▶ — turn.
- **БЕГ** — sprint while held.
- Drag the 3D view — turn the camera.
- E / on-screen E — interact with nearby objects.
- ЖУРНАЛ — view objectives.
- ЗВУК — toggle synthesized sound effects.
- СОХРАНИТЬ — save progress.

Desktop: WASD or arrow keys, Shift to sprint, E to interact.

## Build

GitHub Actions workflow: `.github/workflows/android.yml`

It runs `gradle clean assembleDebug` and uploads the debug APK as `Pukey-Goddess-Android-debug-v0.5`.

## Current scope

This is an early playable adventure slice, not a finished remake. Famm is displayed using the supplied portrait crop with procedural presentation animations; this is not yet a full frame-by-frame animation set. Additional rooms, character poses, expressions, dialogue, sound and story events remain to be implemented.
