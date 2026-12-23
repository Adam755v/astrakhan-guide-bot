# PUKEY GODDESS SHOT TRICK — Android fan project

An offline Android fantasy-adventure prototype built around the character art supplied by the project owner. The bar is a WebGL 3D environment; Famm Sul is a separate 2D portrait layer.

## Version 0.6.0

- Android landscape app with hardware-accelerated WebView and offline assets.
- First-person WebGL gothic bar with alternating dark floor tiles, pointed-arch neon windows, shelves, counter, columns, furniture, lamps, a minimap and collision detection.
- Walk, turn, sprint and touch-drag camera controls; camera bob while moving and floating ambient particles.
- The supplied Famm Sul portrait is embedded locally and used in the title screen and in-world dialogue.
- Character presentation states: idle, listening, talking, playful, happy, curious, surprised, pout/annoyed and worried; blinking and gentle idle/talk movement.
- Dialogue panel with an ornate frame; proximity-based conversations.
- Three collectible fantasy elixirs are non-consumable magical keys used to activate the mirror.
- Hidden room, painting, memory shard, small spirit, rune-memory puzzle and an ending conversation.
- Quest journal, local autosave/manual save, and optional synthesized interface sounds.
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

It runs `gradle clean assembleDebug` and uploads the debug APK as `Pukey-Goddess-Android-debug-v0.6`.

## Animation scope

The current build uses one supplied portrait image with procedural motion and several mood states. It is not a frame-by-frame animation sheet. For authentic, pose-by-pose animation, the project needs the corresponding authorized transparent frames or sprite sheets; a single still image cannot contain those frames.
