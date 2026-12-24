#!/usr/bin/env python3
"""Exercise the layered-rig packer and the exact ZIP contract used by Android import."""

from __future__ import annotations

import json
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import zipfile

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
PACKER = ROOT / "pack_famm_rig.py"
EXPECTED_FILES = {"famm_rig.json", "famm_layers_atlas.webp"}
ALLOWED_CLIPS = {
    "IDLE", "LISTEN", "TALK", "GREET", "WAVE", "THINK", "LAUGH", "POINT",
    "NOD", "SHRUG", "SURPRISE", "ANNOYED", "WORRIED", "CELEBRATE", "SHY", "INSPECT",
}
ALLOWED_EXPRESSIONS = {
    "NEUTRAL", "SMILE", "HAPPY", "TALKING", "THINKING", "LAUGHING",
    "SURPRISED", "ANNOYED", "WORRIED", "SHY", "CONFUSED",
}


def assert_import_state(state, fallback, atlas_width, atlas_height) -> None:
    def value(key, default=None):
        if key in state:
            return state[key]
        if fallback is not None and key in fallback:
            return fallback[key]
        return default

    sx, sy, sw, sh = (value(key) for key in ("srcX", "srcY", "srcW", "srcH"))
    assert all(type(v) is int for v in (sx, sy, sw, sh))
    assert sx >= 0 and sy >= 0 and sw >= 1 and sh >= 1
    assert sx + sw <= atlas_width and sy + sh <= atlas_height

    x, y, w, h = (value(key) for key in ("x", "y", "w", "h"))
    assert all(isinstance(v, (int, float)) for v in (x, y, w, h))
    assert all(float("-inf") < float(v) < float("inf") for v in (x, y, w, h))
    assert -2 <= x <= 2 and -2 <= y <= 2 and 0 < w <= 4 and 0 < h <= 4

    px, py = value("pivotX", .5), value("pivotY", .5)
    ox, oy = value("offsetX", 0), value("offsetY", 0)
    scale_x, scale_y = value("scaleX", 1), value("scaleY", 1)
    rotation, alpha = value("rotation", 0), value("alpha", 1)
    assert -4 <= px <= 4 and -4 <= py <= 4
    assert abs(ox) <= 4 and abs(oy) <= 4
    assert 0 < scale_x < 5 and 0 < scale_y < 5
    assert abs(rotation) <= 3600 and 0 <= alpha <= 1


def assert_android_import_contract(manifest, atlas_width, atlas_height) -> None:
    assert manifest["atlas"] == "famm_layers_atlas.webp"
    aspect = manifest["canvasAspect"]
    assert isinstance(aspect, (int, float)) and 0.1 <= aspect <= 4.0

    layers = manifest["layers"]
    assert 1 <= len(layers) <= 32
    layer_by_id = {layer["id"]: layer for layer in layers}
    assert len(layer_by_id) == len(layers)
    for layer_id, layer in layer_by_id.items():
        assert re.fullmatch(r"[A-Za-z0-9_-]{1,48}", layer_id)
        assert_import_state(layer, None, atlas_width, atlas_height)

    animations = manifest.get("animations", {})
    assert set(animations).issubset(ALLOWED_CLIPS)
    for animation in animations.values():
        frames = animation["frames"]
        assert 1 <= len(frames) <= 2000
        times = [frame["atMs"] for frame in frames]
        assert times == sorted(times) and all(0 <= at <= 600000 for at in times)
        duration = animation["durationMs"]
        assert times[-1] < duration <= 600000
        for frame in frames:
            states = frame["layers"]
            assert states
            for layer_id, state in states.items():
                assert layer_id in layer_by_id
                assert_import_state(state, layer_by_id[layer_id], atlas_width, atlas_height)

    expressions = manifest.get("expressions", {})
    assert set(expressions).issubset(ALLOWED_EXPRESSIONS)
    for expression in expressions.values():
        for layer_id, state in expression.items():
            assert layer_id in layer_by_id
            assert_import_state(state, layer_by_id[layer_id], atlas_width, atlas_height)


def expect_packer_failure(source: Path, output: Path, expected: str, frame_ms=100) -> None:
    result = subprocess.run(
        [sys.executable, str(PACKER), str(source), str(output),
         "--frame-ms", str(frame_ms), "--bundle"],
        cwd=ROOT, capture_output=True, text=True,
    )
    assert result.returncode != 0, f"invalid input was unexpectedly accepted: {source}"
    assert expected in (result.stdout + result.stderr), result.stdout + result.stderr


def write_frame(path: Path, rect, color, size=(64, 96)) -> None:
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
        with Image.open(atlas_path) as atlas:
            assert atlas.format == "WEBP"
            assert 0 < atlas.width <= 4096 and 0 < atlas.height <= 4096
            assert atlas.width * atlas.height <= 16 * 1024 * 1024
            atlas_width, atlas_height = atlas.size
        assert_android_import_contract(manifest, atlas_width, atlas_height)
        layer_ids = {layer["id"] for layer in manifest["layers"]}
        assert {"body", "hair", "arm", "mouth", "face"}.issubset(layer_ids)
        assert manifest["animations"]["IDLE"]["loop"] is True
        assert manifest["animations"]["TALK"]["loop"] is True
        assert manifest["animations"]["GREET"]["loop"] is False
        assert len(manifest["animations"]["GREET"]["frames"]) == 2
        assert {"NEUTRAL", "SMILE"}.issubset(manifest["expressions"])
        assert "face" in manifest["expressions"]["NEUTRAL"]

        assert atlas_path.stat().st_size <= 20 * 1024 * 1024
        assert manifest_path.stat().st_size <= 1024 * 1024
        assert bundle_path.stat().st_size <= 32 * 1024 * 1024

        with zipfile.ZipFile(bundle_path) as bundle:
            assert set(bundle.namelist()) == EXPECTED_FILES
            assert bundle.testzip() is None
            bundled_manifest = json.loads(
                bundle.read("famm_rig.json").decode("utf-8")
            )
            assert bundled_manifest["atlas"] == "famm_layers_atlas.webp"
            assert bundle.read("famm_layers_atlas.webp").startswith(b"RIFF")

        invalid_layer = root / "invalid-layer"
        write_frame(invalid_layer / "IDLE/face.bad/0001.png",
                    (18, 30, 45, 90), (180, 90, 150, 255))
        expect_packer_failure(invalid_layer, root / "invalid-layer-output", "invalid layer ID")

        invalid_expression = root / "invalid-expression"
        write_frame(invalid_expression / "EXPRESSIONS/BLINK/face/0001.png",
                    (18, 12, 45, 42), (235, 190, 205, 255))
        expect_packer_failure(invalid_expression, root / "invalid-expression-output", "unsupported expression")

        expect_packer_failure(source, root / "invalid-duration-output",
                              "between 16 and 600000", frame_ms=600001)

        mismatched_canvas = root / "mismatched-canvas"
        write_frame(mismatched_canvas / "IDLE/body/0001.png",
                    (18, 30, 45, 90), (180, 90, 150, 255), size=(64, 96))
        write_frame(mismatched_canvas / "IDLE/hair/0001.png",
                    (10, 4, 53, 48), (70, 30, 90, 255), size=(65, 96))
        expect_packer_failure(mismatched_canvas, root / "mismatched-canvas-output",
                              "differs from common canvas")

        print("OK: valid packs match Android schema limits; invalid layer IDs, expressions, frame timing and canvas sizes are rejected.")
        return 0

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
