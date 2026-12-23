# PUKEY GODDESS SHOT TRICK — Android fan-game prototype

An offline Android fan-game prototype focused on a navigable 3D gothic bar and a separate 2D Famm Sul character layer. The supplied portrait crop is embedded locally; no external image requests are made.

## Current prototype (v0.2.0)

- Native Android shell with a full-screen WebView, portrait orientation, and offline assets.
- Real WebGL 3D scene: perspective camera, 3D geometry, bar counter, shelves, columns, lights, furniture, room walls and floor.
- First-person navigation using on-screen directional controls, touch-drag camera turning, or WASD / arrow keys.
- Collision against walls and selected furniture.
- Separate 2D Famm portrait overlay with idle movement, blinking, and speaking-mouth animation.
- Dialogue panel and proximity-based interaction.
- Collectible sigil fragments, a mirror, music box, book, and sealed door as the first exploration objective.
- Minimap and progress display.

## Controls

- ▲ / ▼: walk forward / backward.
- ◀ / ▶: turn.
- Drag the 3D view: look around.
- E / on-screen E: interact with nearby objects.
- Desktop: WASD or arrow keys, E to interact.

## Build

GitHub Actions workflow: `.github/workflows/android.yml`

It runs `gradle clean assembleDebug` and uploads the debug APK as `Pukey-Goddess-Android-debug`.

## Notes

This is an early playable exploration slice, not a finished remake. The current character layer uses the user-supplied portrait with lightweight CSS animation; full multi-frame character animation and additional exploration rooms remain future work. The original game's proprietary models, sprites, voices and soundtrack are not bundled.
