# Pandæmonium: Mirror of Memories — Native Android game

**Version:** 0.45.0  
**Application ID:** `com.agent.gothic`  
**Platform:** Android 7.0+ (API 24+)  
**Engine:** Java 17 + OpenGL ES 2.0

A native first-person fantasy exploration adventure. Rendering, input, character state, dialogue, puzzle logic, gallery and save data run directly on Android. There is no WebView or browser-game layer.

## Gameplay

- Explore a 3D gothic lounge with collision and first-person camera controls.
- Talk to Famm and inspect environmental objects.
- Find three hidden seals to activate the mirror.
- Explore the newly opened chamber and recover three memories.
- Inspect the old book to discover the three-rune clue; the altar no longer reveals the answer by itself.
- Complete the three-rune puzzle and return to Famm for the ending.
- Progress is saved locally and restored on the next launch, including the current objective and a contextual return dialogue.
- The title screen switches to **Continue Story** when a save exists; older saves are migrated automatically.
- Player position and camera orientation are autosaved every four seconds when the player has moved enough to matter.
- **Start New Story** is available from the title screen with a confirmation prompt; it clears story progress without touching gallery imports or control settings.
- The minimap marks the mirror after the seals are collected, then marks each remaining hidden-room memory and the final altar.
- The rune clue is recorded in the journal only after the player inspects the old book.
- When the hidden-room memories are complete, the objective and minimap guide the player back to the old book; the interaction prompt names it explicitly.
- Short discovery notifications confirm collected seals, opened passages, and recovered memories without covering dialogue or puzzle screens.

## Controls

- **Left virtual stick:** move.
- **Right side drag:** look around.
- **Run:** move faster while held.
- **E / Action:** talk, collect, inspect or interact.
- **Journal icon:** open the objective log and live minimap.
- **Pause icon:** resume, configure camera sensitivity, or save and return to the title menu.
- **Android Back:** closes the current overlay, closes the journal/puzzle, resumes from pause, or opens pause.

## Character animation

The renderer includes all 16 pre-rendered GIF motion clips. The clips are bundled in the APK and play automatically; the gallery now reports available built-in clips separately from imported overrides. Import replacements from the in-game Famm Gallery with **＋ GIF**. The importer accepts these exact uppercase filenames:

`IDLE.gif`, `LISTEN.gif`, `TALK.gif`, `GREET.gif`, `WAVE.gif`, `THINK.gif`, `LAUGH.gif`, `POINT.gif`, `NOD.gif`, `SHRUG.gif`, `SURPRISE.gif`, `ANNOYED.gif`, `WORRIED.gif`, `CELEBRATE.gif`, `SHY.gif`, `INSPECT.gif`.

Select multiple GIF files at once. The app validates each file, copies it unchanged into private app storage, and the renderer detects newly imported overrides without reinstalling the APK. Large source clips are downscaled at runtime for mobile rendering, and texture upload is capped at approximately 30 updates per second.

**Bundled-art status:** all 16 GIF clips are included. They animate the existing portrait with distinct idle, sway, nod, lean, bounce, shake and reaction movements. These are portrait-based motion clips, not frame-by-frame hand animation; detailed arm gestures and changing facial artwork require a layered rig.

## Famm Gallery

- Import multiple still images from the device.
- Import GIF clips for character states.
- Import a layered character rig ZIP containing exactly `famm_rig.json` and `famm_layers_atlas.webp`; the renderer hot-reloads it automatically without reinstalling the app.
- Build the ZIP directly with `python pack_famm_rig.py famm_source rig_output --bundle`; the packer rejects unsupported layer/expression names, excess frames and atlases that exceed Android import limits.
- Tap **RIG ✓** in the gallery to replace or remove the user rig; removing it returns to the bundled portrait/GIF fallback without clearing saved progress.
- The animation state machine uses non-looping clip durations from the imported rig, so custom gestures can finish on their authored final frame.
- JUnit tests cover rig-authored gesture timing, the built-in fallback duration, and looping clips that must not auto-stop.
- Layered-rig clips take priority when present; separately imported GIFs fill only clips missing from the rig. A missing or memory-heavy rig falls back cleanly to GIF/portrait rendering.
- A single render-source resolver selects both the texture and drawing path; JUnit tests cover rig/GIF/flipbook/portrait priority so UV coordinates cannot be taken from a different atlas.
- GIF frame decoding pauses while the layered rig owns the active clip. An install revision marker guarantees reliable hot reload even when replacement bundles have identical file sizes.
- The Famm Gallery can display a rig report with layer IDs, available clips, durations, frame counts, expressions and atlas dimensions.
- Tap the GIF count in the gallery header to see available built-in clips and list/remove individual custom overrides; the renderer automatically falls back to another available source.
- Room collision geometry is covered by JUnit tests for boundaries, furniture, all story interaction points, and the locked/unlocked secret passage.
- The altar puzzle saves each correct rune selection; reopening it after Back or restarting the app resumes from the saved step. A wrong rune resets and saves the sequence.
- Filter still images by category and open them fullscreen.
- Edit title, creator, source, category and permission notes for imported still images.
- Remove gallery entries without deleting the original device file.

## Build from source

Requirements:
- Android Studio with JDK 17.
- Python 3 and Pillow (only needed to create layered character rigs).
- Android SDK Platform 35 and Build Tools 35.0.0.
- Gradle 8.9.

Open the project root in Android Studio and sync the Gradle project. From a terminal, build the debug APK with:

```bash
gradle --no-daemon clean assembleDebug
```

To regenerate the bundled motion clips from the existing portrait, install Pillow and run `python tools/generate_famm_gifs.py`. Validate the complete GIF set with `python tools/validate_animation_assets.py`.

The source ZIP generated by CI includes Gradle Wrapper 8.9 (`gradlew`, `gradlew.bat`, and the wrapper JAR). After extracting it, build with:

```bash
./gradlew assembleDebug
```

On Windows use `gradlew.bat assembleDebug`. The GitHub Actions workflow validates the asset packer, every bundled GIF frame and timing, builds `app/build/outputs/apk/debug/app-debug.apk`, and uploads both the APK and the source project ZIP.

## Source layout

- `app/src/main/java/com/agent/gothic/engine/` — 3D renderer, world state, input, character animation and GIF texture.
- `app/src/main/java/com/agent/gothic/ui/` — HUD, dialogue, journal, puzzle and gallery.
- `app/src/main/assets/` — bundled portraits, animation templates and gallery catalogue.
- `tools/generate_famm_gifs.py` — generates the bundled portrait-motion GIFs.
- `tools/validate_animation_assets.py` — validates all 16 bundled GIF clips, timing, decoding and portrait assets before the Android build.
- `pack_famm_rig.py` — optional layered-atlas packing utility.
