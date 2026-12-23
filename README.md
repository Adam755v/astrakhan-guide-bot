# PUKEY GODDESS SHOT TRICK — Android fan project

An offline Android fantasy-adventure prototype built around the Famm Sul portrait supplied by the project owner. The bar is a WebGL 3D environment; Famm appears as a separate 2D layer.

## Version 0.7.0

- Android landscape app with hardware-accelerated WebView and offline assets.
- First-person WebGL gothic bar with alternating dark floor tiles, pointed-arch neon windows, shelves, counter, columns, furniture, lamps, a minimap and collision detection.
- Walk, turn, sprint and touch-drag camera controls; camera bob while moving and floating ambient particles.
- Famm portrait embedded locally and used in the title screen and in-world dialogue.
- Character clip controller with 16 procedural states/clips: idle, talk, greet, toast/raised-vessel salute, wave, think, laugh, point, nod, shrug, surprise, annoyed, worried, celebrate, shy and inspect.
- Automatic clip triggers from dialogue, proximity and story events.
- Dialogue panel, quest journal, local autosave/manual save, and optional synthesized interface sounds.
- Three fantasy elixirs are non-consumable magical keys used to activate the mirror.
- Hidden room, painting, memory shard, small spirit, rune-memory puzzle and an ending conversation.
- No network permission, remote asset loading or image-generation dependency.

## Controls

- ▲ / ▼ — move forward / backward.
- ◀ / ▶ — turn.
- **БЕГ** — sprint while held.
- Drag the 3D view — turn the camera.
- E / on-screen E — interact with a nearby object.
- ЖУРНАЛ — view objectives.
- ЗВУК — toggle synthesized sound effects.
- СОХРАНИТЬ — save progress.

Desktop: WASD or arrow keys, Shift to sprint, E to interact.

## Build

GitHub Actions workflow: `.github/workflows/android.yml`

It runs `gradle clean assembleDebug` and uploads the debug APK as `Pukey-Goddess-Android-debug-v0.7`.

## Animation scope and assets

The current build uses one supplied portrait image with CSS/procedural motion and mood-specific clips. The 16 clips are authored presentation states, not 16 separate original animation files. For true frame-by-frame animation, each independent pose/state needs authorized frames or sprite sheets. This version does not include original voice recordings.
