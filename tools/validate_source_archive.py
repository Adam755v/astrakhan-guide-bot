#!/usr/bin/env python3
"""Verify the Android Studio source archive contains a runnable Gradle project."""

from pathlib import Path
import sys
import zipfile

ARCHIVE = Path("dist/Pandemonium-Native-Android-source-v0.45.0.zip")
REQUIRED = {
    "gradlew",
    "gradlew.bat",
    "gradle/wrapper/gradle-wrapper.jar",
    "gradle/wrapper/gradle-wrapper.properties",
    "settings.gradle",
    "build.gradle",
    "app/build.gradle",
    "app/src/main/AndroidManifest.xml",
    "app/src/main/java/com/agent/gothic/MainActivity.java",
    "app/src/main/java/com/agent/gothic/engine/GameWorld.java",
    "app/src/main/java/com/agent/gothic/engine/WorldCollision.java",
    "app/src/main/java/com/agent/gothic/engine/RunePuzzle.java",
    "app/src/main/java/com/agent/gothic/engine/GameRenderer.java",
    "app/src/main/java/com/agent/gothic/engine/AnimatedGifTexture.java",
    "app/src/main/java/com/agent/gothic/ui/GameHudView.java",
    "app/src/main/java/com/agent/gothic/ui/GalleryActivity.java",
    "app/src/main/assets/famm_portrait.webp",
    "app/src/main/assets/famm_dialogue.webp",
    "tools/generate_famm_gifs.py",
    "tools/validate_animation_assets.py",
    "app/src/main/assets/animations/README.md",
    "app/src/main/assets/animations/IDLE.gif",
    "app/src/main/assets/animations/LISTEN.gif",
    "app/src/main/assets/animations/TALK.gif",
    "app/src/main/assets/animations/GREET.gif",
    "app/src/main/assets/animations/WAVE.gif",
    "app/src/main/assets/animations/THINK.gif",
    "app/src/main/assets/animations/LAUGH.gif",
    "app/src/main/assets/animations/POINT.gif",
    "app/src/main/assets/animations/NOD.gif",
    "app/src/main/assets/animations/SHRUG.gif",
    "app/src/main/assets/animations/SURPRISE.gif",
    "app/src/main/assets/animations/ANNOYED.gif",
    "app/src/main/assets/animations/WORRIED.gif",
    "app/src/main/assets/animations/CELEBRATE.gif",
    "app/src/main/assets/animations/SHY.gif",
    "app/src/main/assets/animations/INSPECT.gif",
    "app/src/main/assets/gallery/index.json",
    "tools/test_famm_rig_packer.py",
    "app/src/test/java/com/agent/gothic/engine/CharacterAnimatorTest.java",
    "app/src/main/java/com/agent/gothic/engine/CharacterRenderSource.java",
    "app/src/test/java/com/agent/gothic/engine/CharacterRenderSourceTest.java",
    "app/src/test/java/com/agent/gothic/engine/WorldCollisionTest.java",
    "app/src/test/java/com/agent/gothic/engine/RunePuzzleTest.java",
    "pack_famm_rig.py",
    "README.md",
}


def main() -> int:
    if not ARCHIVE.is_file():
        print(f"ERROR: source archive not found: {ARCHIVE}", file=sys.stderr)
        return 1
    try:
        with zipfile.ZipFile(ARCHIVE) as archive:
            names = {
                name.removeprefix("./").rstrip("/")
                for name in archive.namelist()
                if not name.endswith("/")
            }
            bad_member = archive.testzip()
            if bad_member:
                print(f"ERROR: corrupt ZIP member: {bad_member}", file=sys.stderr)
                return 1

            missing = sorted(REQUIRED - names)
            if missing:
                print("ERROR: source archive is missing required files:", file=sys.stderr)
                for name in missing:
                    print(f"  - {name}", file=sys.stderr)
                return 1
            forbidden = [
                name for name in names
                if name.startswith(".git/")
                or name.startswith(".gradle/")
                or name.startswith("app/build/")
                or name.startswith("dist/")
                or "__pycache__/" in name
                or name.endswith(".pyc")
                or name.endswith(".DS_Store")
            ]
            if forbidden:
                print("ERROR: source archive contains build/cache data:", file=sys.stderr)
                for name in forbidden[:20]:
                    print(f"  - {name}", file=sys.stderr)
                return 1

            wrapper_properties = archive.read("gradle/wrapper/gradle-wrapper.properties").decode("utf-8")
            if "gradle-8.9-bin.zip" not in wrapper_properties:
                print("ERROR: Gradle Wrapper is not pinned to Gradle 8.9", file=sys.stderr)
                return 1
            wrapper_mode = (archive.getinfo("gradlew").external_attr >> 16) & 0o777
            if not (wrapper_mode & 0o111):
                print("ERROR: gradlew is missing its executable bit", file=sys.stderr)
                return 1

            contracts = {
                "app/src/main/java/com/agent/gothic/engine/GameWorld.java": (
                    "public synchronized void resetStory()",
                    "autosaveElapsed >= 4f",
                    'putBoolean("has_progress", hasProgress)',
                    'putBoolean("book_inspected", bookInspected)',
                    "bookInspected = prefs.getBoolean(\"book_inspected\", false)",
                    "private void announceStatus(String message)",
                    "statusTimer > 0f",
                    "ПРОЧИТАТЬ КНИГУ",
                ),
                "app/src/main/java/com/agent/gothic/ui/GameHudView.java": (
                    "confirmResetStory()",
                    "drawMapMarker(c, map",
                    "ПРОДОЛЖИТЬ ИСТОРИЮ",
                    "НАЧАТЬ ЗАНОВО",
                    "private void drawStatusBanner(Canvas c)",
                    "ПОДСКАЗКА СОХРАНЕНА В ЖУРНАЛЕ",
                    "ЗАПИСЬ ИЗ СТАРОЙ КНИГИ",
                    "drawMapMarker(c, map, 2.4f, 10.2f",
                ),
            }
            rig_contracts = {
                "app/src/main/java/com/agent/gothic/ui/GalleryActivity.java": (
                    "private boolean importLayeredRigBundle(Uri uri)",
                    "MAX_RIG_ZIP_BYTES",
                    "private boolean validateRigBundle(File manifest, File atlas)",
                    "ZipInputStream",
                    "Long.toString(System.nanoTime()).getBytes(\"UTF-8\")",
                    "showRigInfo()",
                    "Состав layered rig",
                    "Canvas aspect",
                    "КЛИПЫ",
                    "manageAnimations()",
                    "confirmRemoveAnimation(File animation)",
                    "Пользовательские GIF",
                ),
                "app/src/main/java/com/agent/gothic/engine/LayeredCharacterRig.java": (
                    "installedRigVersion(Context context)",
                    "new FileInputStream(userManifest)",
                    "USER_ATLAS.equals(atlasPath)",
                    "USER_RIG_VERSION_MARKER",
                    "releaseTexture()",
                ),
                "app/src/main/java/com/agent/gothic/engine/GameRenderer.java": (
                    "refreshUserLayeredRig(long nowNs)",
                    "LayeredCharacterRig.installedRigVersion(context)",
                    "hasAnimation(world.getAnimator().getClip())",
                    "layeredRigOwnsClip",
                ),
            }
            rig_contracts["app/src/main/java/com/agent/gothic/engine/LayeredCharacterRig.java"] += (
                "getOneShotDurationMs(CharacterAnimator.Clip clip)",
            )
            rig_contracts["app/src/main/java/com/agent/gothic/engine/LayeredCharacterRig.java"] += (
                "hasAnimation(CharacterAnimator.Clip clip)",
                "catch (OutOfMemoryError | Exception error)",
            )
            rig_contracts["app/src/main/java/com/agent/gothic/ui/GalleryActivity.java"] += (
                "showRigOptions()",
                "confirmRemoveRig()",
                "Удалить layered rig",
            )
            rig_contracts["app/src/main/java/com/agent/gothic/engine/GameRenderer.java"] += (
                "if (version == 0L)",
                "previous.releaseTexture()",
            )
            rig_contracts["app/src/main/java/com/agent/gothic/engine/GameRenderer.java"] += (
                "getCharacterRenderSource()",
                "CharacterRenderSource.choose(",
                "source == CharacterRenderSource.LAYERED_RIG",
            )
            rig_contracts["app/src/test/java/com/agent/gothic/engine/CharacterRenderSourceTest.java"] = (
                "rigClipWinsOverReadyGif()",
                "gifFillsClipMissingFromRig()",
                "portraitIsLastFallback()",
                "noneWhenNoSourceIsReady()",
            )
            rig_contracts["app/src/main/java/com/agent/gothic/engine/GameWorld.java"] = (
                "WorldCollision.isBlocked(x, z, secretOpen)",
            )
            rig_contracts["app/src/test/java/com/agent/gothic/engine/WorldCollisionTest.java"] = (
                "roomBoundsRejectOutsidePositions()",
                "furnitureFootprintsBlockTheirInteriors()",
                "collectiblesAndInteractablesRemainReachable()",
                "secretPassageRemainsClosedUntilMirrorUnlocksIt()",
                "nonFiniteMovementCoordinatesAreRejected()",
            )
            rig_contracts["app/src/main/java/com/agent/gothic/engine/GameWorld.java"] = (
                "RunePuzzle.advance(puzzleIndex, rune)",
                '.putInt("puzzle_index", puzzleIndex)',
                'prefs.getInt("puzzle_index", 0)',
            )
            rig_contracts["app/src/main/java/com/agent/gothic/engine/RunePuzzle.java"] = (
                "public static int advance(int progress, int selectedRune)",
                "public static int clampProgress(int progress)",
            )
            rig_contracts["app/src/test/java/com/agent/gothic/engine/RunePuzzleTest.java"] = (
                "correctSequenceAdvancesThroughAllThreeSteps()",
                "wrongRuneReturnsResetSignal()",
                "partialProgressCanBeRestoredAndContinued()",
                "invalidSavedProgressIsClamped()",
            )
            rig_contracts["app/src/main/java/com/agent/gothic/engine/CharacterAnimator.java"] = (
                "update(float dt, int clipDurationOverrideMs)",
                "clipDurationOverrideMs",
            )
            rig_contracts["app/src/test/java/com/agent/gothic/engine/CharacterAnimatorTest.java"] = (
                "importedOneShotDurationOverridesBuiltinDuration()",
                "builtInOneShotDurationStillWorksWithoutRigOverride()",
                "tooShortImportedDurationIsClamped()",
                "loopingClipDoesNotStopAtImportedDuration()",
                "replayStartsTheGestureTimerFromZero()",
            )
            rig_contracts["app/src/main/java/com/agent/gothic/ui/GalleryActivity.java"] += (
                "hasInstalledRig()",
                "RIG ✓",
            )
            rig_contracts["pack_famm_rig.py"] = (
                '"--bundle", action="store_true"',
                'bundle_path = args.output / "famm_rig.zip"',
                "MAX_RIG_LAYERS = 32",
                "MAX_RIG_FRAMES = 2000",
                "MAX_RIG_ATLAS_BYTES = 20 * 1024 * 1024",
                "MAX_RIG_MANIFEST_BYTES = 1024 * 1024",
                "MAX_RIG_BUNDLE_BYTES = 32 * 1024 * 1024",
            )
            rig_contracts["tools/test_famm_rig_packer.py"] = (
                "EXPECTED_FILES",
                "famm_rig.zip",
                "assert bundle.testzip() is None",
                "assert_android_import_contract(manifest, atlas_width, atlas_height)",
                "invalid layer ID",
                "unsupported expression",
            )
            rig_contracts["app/src/main/java/com/agent/gothic/ui/GalleryActivity.java"] += (
                "countAvailableAnimations()",
                "Встроенные анимации доступны: 16/16",
            )
            rig_contracts["tools/generate_famm_gifs.py"] = (
                '"IDLE": (16, 90, "idle")',
                '"INSPECT": (25, 50, "inspect")',
                "def render_frame(",
                "def make_gif(",
            )
            rig_contracts["tools/validate_animation_assets.py"] = (
                "EXPECTED_DURATION_MS",
                "complete {len(files)}/16 GIF set",
                "famm_portrait.webp",
                "loop_extension",
            )
            contracts.update(rig_contracts)
            for path, required_text in contracts.items():
                source = archive.read(path).decode("utf-8")
                missing_text = [value for value in required_text if value not in source]
                if missing_text:
                    print(f"ERROR: source contract missing from {path}:", file=sys.stderr)
                    for value in missing_text:
                        print(f"  - {value}", file=sys.stderr)
                    return 1
    except (OSError, zipfile.BadZipFile) as error:
        print(f"ERROR: cannot read source archive: {error}", file=sys.stderr)
        return 1

    print(f"OK: verified {len(REQUIRED)} project files, Gradle Wrapper, save/map/notification/puzzle-discovery/map-waypoint/live-rig-import/duration-sync/packer-bundle/bundled-16-GIF-set/portrait-decode/GIF-duration-and-loop/webp-portrait-fix/GIF-fallback/OOM/rig-removal/animator-unit-test/packer-import-limits/render-source/reload-marker/rig-info/collision-geometry/rune-progress contract and ZIP integrity in {ARCHIVE}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
