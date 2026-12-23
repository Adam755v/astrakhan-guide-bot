# PUKEY GODDESS SHOT TRICK — Native Android game engine

Version 0.9.0 continues the custom Java/OpenGL ES 2.0 engine.

## Native architecture
- Android Activity + GLSurfaceView; no WebView, browser runtime, HTML, or JavaScript game.
- Custom OpenGL ES renderer, GLSL programs, perspective camera, 3D room geometry and depth-tested character plane.
- Native Canvas HUD, separate pointer-ID tracking for simultaneous movement, camera look and sprint.
- World interaction, collision, quest state, dialogue, puzzle and local save/load.

## Famm at the bar
- Famm is continuously rendered at a fixed 3D position behind the counter rather than being hidden when the player is far away.
- The front full-body view is cropped from a published Famm character design sheet; the white sheet background is keyed out.
- The sheet is fetched over HTTPS once and cached in app storage. If offline or unreachable, the native character model remains visible.
- Character sheet reference: artwork credited to Odyk / Alliance Arts.

## Touch controls
- Left thumb: move and strafe.
- Right thumb: camera look (visible pad marked ОБЗОР).
- Third finger: sprint or interact.
- Pointer IDs are tracked independently; releasing one finger does not cancel the others.
- Movement is cleared on dialogue, puzzle, pause and Android touch cancellation to avoid stuck input.

## Build
GitHub Actions uses Java 17, Android SDK 35 and Gradle 8.9, then uploads a debug APK as `Pukey-Goddess-Native-Android-debug-v0.9`.

## Known limitations
The 3D room remains primitive-based. The current character design sheet provides a neutral full-body pose; animation is procedural until separate authorized transparent poses/frames are added. This is a native mini-engine prototype, not a finished production game.
