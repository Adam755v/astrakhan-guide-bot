#!/usr/bin/env python3
"""Verify the Android Studio source archive contains a runnable Gradle project."""

from pathlib import Path
import sys
import zipfile

ARCHIVE = Path("dist/Pandemonium-Native-Android-source-v0.26.0.zip")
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
    "app/src/main/java/com/agent/gothic/engine/GameRenderer.java",
    "app/src/main/java/com/agent/gothic/ui/GalleryActivity.java",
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
            ]
            if forbidden:
                print("ERROR: source archive contains build/cache data:", file=sys.stderr)
                for name in forbidden[:20]:
                    print(f"  - {name}", file=sys.stderr)
                return 1
    except (OSError, zipfile.BadZipFile) as error:
        print(f"ERROR: cannot read source archive: {error}", file=sys.stderr)
        return 1

    print(f"OK: verified {len(REQUIRED)} required project files in {ARCHIVE}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
