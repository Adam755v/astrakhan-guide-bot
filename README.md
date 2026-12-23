# PUKEY GODDESS SHOT TRICK — Native Android engine

Version 0.8.0 replaces the old HTML/WebView prototype with a small custom Java/OpenGL ES 2.0 game engine.

## Native architecture
- Android Activity + GLSurfaceView; no WebView, browser runtime, HTML, or JavaScript game.
- Own 3D renderer, perspective camera, room geometry, GPU shader program, and first-person movement.
- Own collision and world interaction logic, local save/load, dialogue state, and quest progression.
- Own 2D portrait renderer and character animation state controller.
- Native Canvas HUD for controls, dialogue, minimap indicator, and rune puzzle.
- The supplied Famm portrait is loaded from Android assets.
- Fantasy elixir vessels are collectible keys for a mirror puzzle; they are not consumed.

## Controls
Left virtual stick: move and strafe. Drag the right side: look around. Sprint and E buttons: run/interact.

## Build
GitHub Actions runs Gradle 8.9 and assembles the Android debug APK.
