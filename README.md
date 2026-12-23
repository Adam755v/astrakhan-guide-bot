# VEIL BAR: PANDÆMONIUM — Android 3D adventure

An original, offline gothic-fantasy exploration game built as a native Android shell with a WebGL scene and an animated vector character. It is an independent project, not a reconstruction of another game's proprietary art, code, dialogue, music, or mechanics.

## Version 0.3.0

- Native Android app (minSdk 24, Java 17, hardware-accelerated WebView).
- First-person WebGL bar scene with walls, tiled floor, bar counter, shelves, columns, furniture, lamps, a minimap and collision detection.
- Walk, turn, sprint and touch-drag camera controls; camera bob while moving.
- An original inline SVG hostess rig, separated into hair, head, body and arm groups, with idle movement, blinking, mouth movement, talking, happy, surprised and annoyed states.
- Dialogue scenes and proximity-based interaction.
- Collectible seal fragments, a mirror, music box, book, secret door, hidden room, painting, memory shard and a small spirit.
- Quest journal, local autosave/manual save, and optional synthesized sound effects.
- No network permission or external runtime asset downloads.

## Controls

- ▲ / ▼ — move forward / backward.
- ◀ / ▶ — turn.
- БЕГ — sprint while held.
- Drag the view — turn the camera.
- E / on-screen E — interact with a nearby object.
- ЖУРНАЛ — view objectives.
- ЗВУК — toggle synthesized sound effects.
- СОХРАНИТЬ — save progress.

Desktop testing: WASD or arrow keys, Shift to sprint, E to interact.

## Build

GitHub Actions workflow: `.github/workflows/android.yml`

It runs `gradle clean assembleDebug` and uploads the debug APK as `Veil-Bar-Android-debug`.

## Scope

This is a playable vertical slice with an explorable main room and one unlockable secret room. The vector hostess has procedural rig-style movement and expression states; it does not contain a full hand-drawn frame-by-frame animation set or recorded voice acting. Additional zones, more quests and more elaborate character animation can be added in later versions.
