#!/usr/bin/env python3
"""Exercise the layered-rig packer and the exact ZIP contract used by Android import."""

from __future__ import annotations

import json
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
PACKER = ROOT / "pack_famm_rig.py"
EXPECTED_FILES = {"famm_rig.json", "famm_layers_atlas.webp"}


def write_frame(path: Path, rect, color) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    image = Image.new("RGBA", (64, 96), (0, 0, 0, 0))
    ImageDraw.Draw(image).rectangle(rect, fill=color)
    image.save(path, format="PNG")


def main() -> int:
    with tempfile.TemporaryDirectory(prefix="famm-rig-test-") as temp:
        root = Path(temp)
        source = root / "source"
        output = root / "output"

        write_frame(source / "IDLE/body/0001.png", (18, 30, 45, 90), (180, 90, 150, 255))
        write_frame(source / "IDLE/body/0002.png", (17, 29, 46, 90), (190, 95, 155, 255))
        write_frame(source / "IDLE/hair/0001.png", (10, 4, 53, 48), (70, 30, 90, 255))
        write_frame(source / "IDLE/hair/0002.png", (11, 3, 54, 48), (80, 35, 100, 255))
        write_frame(source / "GREET/arm/0001.png", (42, 42, 59, 80), (220, 130, 180, 255))
        write_frame(source / "GREET/arm/0002.png", (39, 36, 59, 76), (225, 140, 190, 255))
        write_frame(source / "TALK/mouth/0001.png", (27, 24, 37, 29), (90, 20, 40, 255))
        write_frame(source / "TALK/mouth/0002.png", (27, 23, 37, 30), (110, 30, 50, 255))
        write_frame(source / "EXPRESSIONS/NEUTRAL/face/0001.png",
                    (18, 12, 45, 42), (235, 190, 205, 255))
        write_frame(source / "EXPRESSIONS/SMILE/face/0001.png",
                    (18, 12, 45, 42), (245, 180, 210, 255))

        subprocess.run(
            [sys.executable, str(PACKER), str(source), str(output),
             "--frame-ms", "100", "--bundle"],
            cwd=ROOT,
            check=True,
        )

        manifest_path = output / "famm_rig.json"
        atlas_path = output / "famm_layers_atlas.webp"
        bundle_path = output / "famm_rig.zip"
        assert manifest_path.is_file() and atlas_path.is_file() and bundle_path.is_file()

        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        assert manifest["atlas"] == "famm_layers_atlas.webp"
        layer_ids = {layer["id"] for layer in manifest["layers"]}
        assert {"body", "hair", "arm", "mouth", "face"}.issubset(layer_ids)
        assert manifest["animations"]["IDLE"]["loop"] is True
        assert manifest["animations"]["TALK"]["loop"] is True
        assert manifest["animations"]["GREET"]["loop"] is False
        assert len(manifest["animations"]["GREET"]["frames"]) == 2
        assert {"NEUTRAL", "SMILE"}.issubset(manifest["expressions"])
        assert "face" in manifest["expressions"]["NEUTRAL"]

        with Image.open(atlas_path) as atlas:
            assert atlas.format == "WEBP"
            assert 0 < atlas.width <= 4096 and 0 < atlas.height <= 4096

        with zipfile.ZipFile(bundle_path) as bundle:
            assert set(bundle.namelist()) == EXPECTED_FILES
            assert bundle.testzip() is None
            bundled_manifest = json.loads(
                bundle.read("famm_rig.json").decode("utf-8")
            )
            assert bundled_manifest["atlas"] == "famm_layers_atlas.webp"
            assert bundle.read("famm_layers_atlas.webp").startswith(b"RIFF")

    print("OK: synthetic rig packed, validated, and bundled with the two-file Android import contract.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
