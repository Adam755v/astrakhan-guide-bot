#!/usr/bin/env python3
"""Pack aligned transparent PNG clips and expression sprites into a WebP atlas."""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path
import zipfile
from PIL import Image

CLIPS = {"IDLE", "LISTEN", "TALK", "GREET", "WAVE", "THINK", "LAUGH",
         "POINT", "NOD", "SHRUG", "SURPRISE", "ANNOYED", "WORRIED",
         "CELEBRATE", "SHY", "INSPECT"}
EXPRESSIONS = {"NEUTRAL", "SMILE", "HAPPY", "TALKING", "THINKING", "LAUGHING",
               "SURPRISED", "ANNOYED", "WORRIED", "SHY", "CONFUSED"}
FRAME_RE = re.compile(r"(\d+)")
LAYER_ID_RE = re.compile(r"[A-Za-z0-9_-]{1,48}")
MAX_RIG_LAYERS = 32
MAX_RIG_FRAMES = 2000
MAX_RIG_DURATION_MS = 600000
MAX_RIG_ATLAS_SIDE = 4096
MAX_RIG_ATLAS_PIXELS = 16 * 1024 * 1024
MAX_RIG_ATLAS_BYTES = 20 * 1024 * 1024
MAX_RIG_MANIFEST_BYTES = 1024 * 1024
MAX_RIG_BUNDLE_BYTES = 32 * 1024 * 1024


def frame_number(path: Path) -> int:
    match = FRAME_RE.search(path.stem)
    if not match or int(match.group(1)) < 1:
        raise ValueError(f"{path}: frame filename must contain a positive numeric index")
    return int(match.group(1))


def crop_alpha(image: Image.Image):
    bounds = image.getchannel("A").getbbox()
    if not bounds:
        return image.crop((0, 0, 1, 1)), (0, 0, 1, 1)
    left, top, right, bottom = bounds
    return image.crop(bounds), (left, top, right-left, bottom-top)


def shelf_pack(items, max_width=4096, padding=2):
    ordered = sorted(items, key=lambda it: (-it["image"].height, -it["image"].width, it["key"]))
    x = y = row_h = used_w = 0
    for item in ordered:
        image = item["image"]
        if image.width + padding * 2 > max_width:
            raise ValueError(f"{item['key']}: crop is wider than the atlas limit")
        if x + image.width + padding * 2 > max_width:
            y += row_h
            x = 0
            row_h = 0
        item["atlas_x"] = x + padding
        item["atlas_y"] = y + padding
        x += image.width + padding * 2
        row_h = max(row_h, image.height + padding * 2)
        used_w = max(used_w, x)
    used_h = y + row_h
    if used_h > max_width:
        raise ValueError(f"Atlas would be {used_w}x{used_h}; split the set into smaller atlases")
    return max(4, used_w), max(4, used_h)


def read_source(source: Path):
    items, canvas_size = [], None
    layer_order, clips, expressions = {}, set(), set()

    def add_folder(folder: Path, kind: str, clip=None, expression=None):
        nonlocal canvas_size
        for layer_dir in sorted(p for p in folder.iterdir() if p.is_dir()):
            layer = layer_dir.name
            if not LAYER_ID_RE.fullmatch(layer):
                raise ValueError(f"{layer_dir}: invalid layer ID; use 1-48 letters, digits, '_' or '-'")
            if layer not in layer_order and len(layer_order) >= MAX_RIG_LAYERS:
                raise ValueError(f"Too many rig layers; Android accepts at most {MAX_RIG_LAYERS}")
            frame_paths = sorted(layer_dir.glob("*.png"), key=frame_number)
            seen_frames = set()
            for path in frame_paths:
                index = frame_number(path)
                if index in seen_frames:
                    raise ValueError(f"{layer_dir}: duplicate frame index {index}")
                seen_frames.add(index)
            for path in frame_paths:
                with Image.open(path) as opened:
                    image = opened.convert("RGBA")
                if canvas_size is None:
                    canvas_size = image.size
                if image.size != canvas_size:
                    raise ValueError(f"{path}: {image.size} differs from common canvas {canvas_size}")
                crop, destination = crop_alpha(image)
                items.append({
                    "key": f"{kind}/{clip or expression}/{layer}/{path.name}",
                    "kind": kind, "clip": clip, "expression": expression,
                    "layer": layer, "frame": frame_number(path),
                    "image": crop, "dst": destination
                })
                layer_order.setdefault(layer, len(layer_order))

    for folder in sorted(p for p in source.iterdir() if p.is_dir()):
        name = folder.name.upper()
        if name == "EXPRESSIONS":
            for expression_dir in sorted(p for p in folder.iterdir() if p.is_dir()):
                expression = expression_dir.name.upper()
                if expression not in EXPRESSIONS:
                    raise ValueError(f"{expression_dir}: unsupported expression {expression}")
                expressions.add(expression)
                add_folder(expression_dir, "expression", expression=expression)
        elif name in CLIPS:
            clips.add(name)
            add_folder(folder, "clip", clip=name)

    if not items or canvas_size is None:
        raise ValueError("No PNG files found in clip directories or EXPRESSIONS/")
    canvas_aspect = canvas_size[0] / canvas_size[1]
    if not 0.1 <= canvas_aspect <= 4.0:
        raise ValueError(f"Canvas aspect {canvas_aspect:.4f} is outside Android's 0.1..4.0 range")
    if len(layer_order) > MAX_RIG_LAYERS:
        raise ValueError(f"Too many rig layers; Android accepts at most {MAX_RIG_LAYERS}")
    return items, canvas_size, layer_order, clips, expressions


def build(items, canvas_size, layer_order, clips, expressions, output: Path, frame_ms: int):
    atlas_w, atlas_h = shelf_pack(items)
    if (atlas_w > MAX_RIG_ATLAS_SIDE or atlas_h > MAX_RIG_ATLAS_SIDE
            or atlas_w * atlas_h > MAX_RIG_ATLAS_PIXELS):
        raise ValueError("Atlas exceeds Android's 4096-side / 16M-pixel limit")
    atlas = Image.new("RGBA", (atlas_w, atlas_h), (0, 0, 0, 0))
    for item in items:
        atlas.alpha_composite(item["image"], (item["atlas_x"], item["atlas_y"]))

    animations = {}
    for clip in sorted(clips):
        by_time = {}
        for item in items:
            if item["kind"] != "clip" or item["clip"] != clip:
                continue
            at_ms = max(0, (item["frame"] - 1) * frame_ms)
            x, y, w, h = item["dst"]
            by_time.setdefault(at_ms, {})[item["layer"]] = {
                "srcX": item["atlas_x"], "srcY": item["atlas_y"],
                "srcW": item["image"].width, "srcH": item["image"].height,
                "x": x / canvas_size[0], "y": y / canvas_size[1],
                "w": w / canvas_size[0], "h": h / canvas_size[1],
                "pivotX": 0.5, "pivotY": 0.5
            }
        ordered = sorted(by_time.items())
        if len(ordered) > MAX_RIG_FRAMES:
            raise ValueError(f"{clip}: Android accepts at most {MAX_RIG_FRAMES} frames per clip")
        if ordered and ordered[-1][0] + frame_ms > MAX_RIG_DURATION_MS:
            raise ValueError(f"{clip}: duration exceeds Android's {MAX_RIG_DURATION_MS} ms limit")
        if ordered:
            animations[clip] = {
                "loop": clip in {"IDLE", "LISTEN", "TALK"},
                "frameDurationMs": frame_ms,
                "durationMs": ordered[-1][0] + frame_ms,
                "frames": [{"atMs": at, "layers": states} for at, states in ordered]
            }

    expression_map = {}
    for expression in sorted(expressions):
        first_by_layer = {}
        for item in items:
            if item["kind"] != "expression" or item["expression"] != expression:
                continue
            old = first_by_layer.get(item["layer"])
            if old is None or item["frame"] < old["frame"]:
                first_by_layer[item["layer"]] = item
        states = {}
        for layer, item in first_by_layer.items():
            states[layer] = {
                "srcX": item["atlas_x"], "srcY": item["atlas_y"],
                "srcW": item["image"].width, "srcH": item["image"].height
            }
        if states:
            expression_map[expression] = states

    layers = []
    for layer, z in sorted(layer_order.items(), key=lambda pair: pair[1]):
        choices = [it for it in items if it["kind"] == "clip" and it["layer"] == layer]
        if not choices:
            choices = [it for it in items if it["kind"] == "expression" and it["layer"] == layer]
        first = min(choices, key=lambda it: (it["frame"], it["key"]))
        x, y, w, h = first["dst"]
        layers.append({
            "id": layer, "z": z,
            "srcX": first["atlas_x"], "srcY": first["atlas_y"],
            "srcW": first["image"].width, "srcH": first["image"].height,
            "x": x / canvas_size[0], "y": y / canvas_size[1],
            "w": w / canvas_size[0], "h": h / canvas_size[1],
            "pivotX": 0.5, "pivotY": 0.5
        })

    output.mkdir(parents=True, exist_ok=True)
    atlas_path = output / "famm_layers_atlas.webp"
    atlas.save(atlas_path, "WEBP", lossless=True, method=6)
    if atlas_path.stat().st_size > MAX_RIG_ATLAS_BYTES:
        raise ValueError(f"Atlas exceeds Android's {MAX_RIG_ATLAS_BYTES // (1024 * 1024)} MiB import limit")
    manifest = {
        "atlas": "famm_layers_atlas.webp",
        "canvasAspect": canvas_size[0] / canvas_size[1],
        "layers": layers,
        "animations": animations,
        "expressions": expression_map
    }
    manifest_path = output / "famm_rig.json"
    manifest_path.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8"
    )
    if manifest_path.stat().st_size > MAX_RIG_MANIFEST_BYTES:
        raise ValueError(f"Manifest exceeds Android's {MAX_RIG_MANIFEST_BYTES // 1024} KiB import limit")
    print(f"Atlas: {atlas_w}x{atlas_h}; layers={len(layers)}; clips={len(animations)}; expressions={len(expression_map)}; frames={len(items)}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--frame-ms", type=int, default=100)
    parser.add_argument(
        "--bundle", action="store_true",
        help="also create famm_rig.zip with only the manifest and WebP atlas"
    )
    args = parser.parse_args()
    if args.frame_ms < 16 or args.frame_ms > MAX_RIG_DURATION_MS:
        parser.error(f"--frame-ms must be between 16 and {MAX_RIG_DURATION_MS}")
    if not args.source.is_dir():
        parser.error(f"Source folder not found: {args.source}")
    try:
        items, canvas, order, clips, expressions = read_source(args.source)
        build(items, canvas, order, clips, expressions, args.output, args.frame_ms)
        if args.bundle:
            bundle_path = args.output / "famm_rig.zip"
            with zipfile.ZipFile(bundle_path, "w", compression=zipfile.ZIP_STORED) as bundle:
                bundle.write(args.output / "famm_rig.json", "famm_rig.json")
                bundle.write(args.output / "famm_layers_atlas.webp", "famm_layers_atlas.webp")
            if bundle_path.stat().st_size > MAX_RIG_BUNDLE_BYTES:
                bundle_path.unlink(missing_ok=True)
                raise ValueError(f"Bundle exceeds Android's {MAX_RIG_BUNDLE_BYTES // (1024 * 1024)} MiB import limit")
            print(f"Bundle: {bundle_path}")
    except ValueError as error:
        parser.error(str(error))


if __name__ == "__main__":
    main()
