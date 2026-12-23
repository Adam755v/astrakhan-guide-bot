# PUKEY GODDESS SHOT TRICK — Native Android game engine

Version 0.10.0 is a native Java/OpenGL ES 2.0 mini-engine prototype.

## Engine
- Android Activity + GLSurfaceView; no WebView, HTML, JavaScript game runtime, or third-party game engine.
- Custom OpenGL ES scene renderer, shaders, perspective camera, 3D room and interactive world.
- Native Canvas HUD and pointer-ID based multi-touch input.
- The default camera starts closer to the counter so the NPC is framed more clearly.
- The external character-sheet fetch is removed. No internet permission or remote asset dependency.
- The bartender is an independent procedural 3D character model; the user-supplied portrait remains the menu/dialogue close-up.
- Character animation state controller now drives body bounce, arm lift, arm swing, hair sway and pose rotation.
- Local quest state, collision, dialogue, puzzle and save/load remain native.

## Controls
- Left thumb: walk and strafe.
- Right thumb: camera look.
- Third finger: sprint or interact.
- Pointer IDs remain independent; releasing one finger does not cancel the others.

## Build
GitHub Actions uses Java 17, Android SDK 35 and Gradle 8.9; it uploads `Pukey-Goddess-Native-Android-debug-v0.10`.

## Honest scope
This version uses a custom character approximation with procedural neutral gestures. It does not contain proprietary original-game animation frames or voice recordings. The room remains an early prototype and needs on-device visual testing.
