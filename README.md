# Pandæmonium: Mirror of Memories — Native Android game

**Version:** 0.25.2  
**Application ID:** `com.agent.gothic`  
**Platform:** Android 7.0+ (API 24+)  
**Engine:** Java 17 + OpenGL ES 2.0

A native first-person fantasy exploration adventure. Rendering, input, character state, dialogue, puzzle logic, gallery and save data run directly on Android. There is no WebView or browser-game layer.

## Gameplay

- Explore a 3D gothic lounge with collision and first-person camera controls.
- Talk to Famm and inspect environmental objects.
- Find three hidden seals to activate the mirror.
- Explore the newly opened chamber and recover three memories.
- Complete the three-rune puzzle and return to Famm for the ending.
- Progress is saved locally and restored on the next launch.

## Controls

- **Left virtual stick:** move.
- **Right side drag:** look around.
- **Run:** move faster while held.
- **E / Action:** talk, collect, inspect or interact.
- **Journal icon:** open the objective log and live minimap.
- **Pause icon:** resume, configure camera sensitivity, or save and return to the title menu.
- **Android Back:** closes the current overlay, closes the journal/puzzle, resumes from pause, or opens pause.

## Character animation

The renderer supports pre-rendered GIF clips. Import them from the in-game Famm Gallery with **＋ GIF**. The importer accepts these exact uppercase filenames:

`IDLE.gif`, `LISTEN.gif`, `TALK.gif`, `GREET.gif`, `WAVE.gif`, `THINK.gif`, `LAUGH.gif`, `POINT.gif`, `NOD.gif`, `SHRUG.gif`, `SURPRISE.gif`, `ANNOYED.gif`, `WORRIED.gif`, `CELEBRATE.gif`, `SHY.gif`, `INSPECT.gif`.

Select multiple GIF files at once. The app validates each file, copies it unchanged into private app storage, and the renderer detects newly imported clips without reinstalling the APK. Large source clips are downscaled at runtime for mobile rendering, and texture upload is capped at approximately 30 updates per second.

**Bundled-art status:** the repository includes a still Famm portrait and the connected animation playback/import system. It does not claim to contain missing original animation clips; those can be imported through the gallery.

## Famm Gallery

- Import multiple still images from the device.
- Import GIF clips for character states.
- Filter still images by category and open them fullscreen.
- Edit title, creator, source, category and permission notes for imported still images.
- Remove gallery entries without deleting the original device file.

## Build from source

Requirements:
- Android Studio with JDK 17.
- Android SDK Platform 35 and Build Tools 35.0.0.
- Gradle 8.9.

Open the project root in Android Studio and sync the Gradle project. From a terminal, build the debug APK with:

```bash
gradle --no-daemon clean assembleDebug
```

The GitHub Actions workflow runs Python validation for the asset packer and GIF clips, then builds `app/build/outputs/apk/debug/app-debug.apk`.

## Source layout

- `app/src/main/java/com/agent/gothic/engine/` — 3D renderer, world state, input, character animation and GIF texture.
- `app/src/main/java/com/agent/gothic/ui/` — HUD, dialogue, journal, puzzle and gallery.
- `app/src/main/assets/` — bundled portraits, animation templates and gallery catalogue.
- `tools/validate_animation_assets.py` — validates optional GIF clips before the Android build.
- `pack_famm_rig.py` — optional layered-atlas packing utility.
