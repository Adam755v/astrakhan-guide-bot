# VEIL BAR: PANDÆMONIUM — Android 3D adventure

An original, offline gothic-fantasy exploration game built as a native Android shell with a WebGL scene and an animated inline SVG hostess. This is an independent game concept, not a reconstruction of another game's proprietary characters, art, dialogue, code, music, or unsafe mechanics.

## Version 0.4.0

- Native Android app with hardware-accelerated WebView, portrait-safe UI, and **landscape gameplay**.
- First-person WebGL bar scene with a tiled floor, wall geometry, shelves, counter, columns, furniture, lanterns and a minimap.
- Walk, turn, sprint and touch-drag camera controls; camera bob while moving and animated ambient dust.
- Collision against walls and selected furniture.
- Original 2D SVG character rig with separated head, hair, body and arm groups; idle movement, blinking, mouth movement, talking, happy, surprised and annoyed states.
- Proximity interaction and branching dialogue.
- Main quest: find three seal fragments, activate the mirror, enter a hidden room.
- Hidden-room exploration: painting, memory shard, small spirit and a rune-memory altar puzzle.
- The rune puzzle shows a sequence and asks the player to repeat it; successful completion unlocks the final dialogue.
- Quest journal, local autosave/manual save, and optional synthesized sound effects.
- No network permission, remote asset loading, or image-generation dependency.

## Controls

- ▲ / ▼ — move forward / backward.
- ◀ / ▶ — turn.
- **БЕГ** — sprint while held.
- Drag the 3D view — turn the camera.
- E / on-screen E — interact with a nearby object.
- ЖУРНАЛ — view objectives.
- ЗВУК — toggle synthesized sound effects.
- СОХРАНИТЬ — save progress.

Desktop testing: WASD or arrow keys, Shift to sprint, E to interact.

## Build

GitHub Actions workflow: `.github/workflows/android.yml`

It runs `gradle clean assembleDebug` and uploads the debug APK as `Veil-Bar-Android-debug`.

## Current scope

This is a playable adventure slice with one detailed main bar area and one unlockable secret room. The hostess has procedural rig-style movement and expression states; it does not contain hand-drawn frame-by-frame animation for every action or recorded voice acting. Additional zones, quests, dialogue and animation frames remain future content.
