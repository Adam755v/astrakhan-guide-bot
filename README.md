# PUKEY GODDESS SHOT TRICK — Native Android game engine

Version 0.8.0 replaces the earlier HTML/WebView experiment with a native Android application and a small custom Java/OpenGL ES 2.0 engine.

## Engine structure
- `MainActivity`: native landscape Android entry point and lifecycle.
- `GameSurfaceView`: owns the OpenGL ES context and render thread.
- `GameRenderer`: custom GLSL programs, perspective camera, 3D geometry, lighting, portrait texture rendering.
- `GameWorld`: first-person movement, collision, interactive objects, quest state, dialogue, puzzle and local saving.
- `CharacterAnimator`: animation state machine with idle, talking, greet, toast/salute, wave, think, laugh, point, nod, shrug, surprise, annoyed, worried, celebrate, shy and inspect clips.
- `GameHudView`: native Android Canvas UI, virtual joystick, look gesture, sprint, interact, dialogue and rune puzzle.
- `GameInput`: thread-safe touch input handoff.

## Runtime
- No WebView, HTML, JavaScript, or browser runtime.
- No external engine/framework dependency.
- OpenGL ES 2.0 graphics API.
- Native Android lifecycle, local SharedPreferences saves, bundled portrait asset.
- 3D gothic lounge/bar environment, first-person camera, walk/strafe/turn, collisions, magical key vessels, mirror, hidden chamber and dialogue events.
- Famm now has an always-visible full-height stylized 3D NPC model standing on a raised platform behind the bar; the supplied portrait is reserved for menu/dialogue close-ups.
- Fantasy vessels are collectible keys and are not consumed.

## Controls
Left virtual stick: move and strafe. Drag the right side of the screen: look around. Sprint button: run. E button: interact. Dialogue: tap to continue. Rune panel: tap symbols in sequence.

## Build
GitHub Actions uses Java 17, Android SDK 35 and Gradle 8.9 to run `gradle clean assembleDebug`. The output is uploaded as `Pukey-Goddess-Native-Android-debug-v0.8`.

## Known limitations
This is the first native engine slice. Room geometry is primitive-based, the current Famm asset is one supplied portrait texture (so the animator moves the portrait as a whole), and the HUD is native Canvas. A true frame-by-frame character animation needs authorized pose frames or a sprite sheet; the engine's animation controller is ready to support that asset pipeline. The APK has not yet been tested on a physical phone.

## v0.9 improvements
- Fixed pointer-ID tracking so joystick, camera look and sprint can be used simultaneously. Releasing one finger no longer cancels the other fingers' controls.
- Added a full-height, stylized low-poly 3D Famm NPC behind the bar. Her silhouette is visible from the entrance; idle bob and pose sway are driven by the animation state.
- The current NPC is an original primitive-based 3D stand-in, not the game's extracted proprietary full-body sprite sheet. Replace it with properly licensed character frames when those are available.
