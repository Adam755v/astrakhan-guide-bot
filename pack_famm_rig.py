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
FRAME_RE = re.compile(r"(\d+)")


def frame_number(path: Path) -> int:
    match = FRAME_RE.search(path.stem)
    return int(match.group(1)) if match else 0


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
            for path in sorted(layer_dir.glob("*.png"), key=frame_number):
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
                expressions.add(expression)
                add_folder(expression_dir, "expression", expression=expression)
        elif name in CLIPS:
            clips.add(name)
            add_folder(folder, "clip", clip=name)

    if not items or canvas_size is None:
        raise ValueError("No PNG files found in clip directories or EXPRESSIONS/")
    return items, canvas_size, layer_order, clips, expressions


def build(items, canvas_size, layer_order, clips, expressions, output: Path, frame_ms: int):
    atlas_w, atlas_h = shelf_pack(items)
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
    atlas.save(output / "famm_layers_atlas.webp", "WEBP", lossless=True, method=6)
    manifest = {
        "atlas": "famm_layers_atlas.webp",
        "canvasAspect": canvas_size[0] / canvas_size[1],
        "layers": layers,
        "animations": animations,
        "expressions": expression_map
    }
    (output / "famm_rig.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8"
    )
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
    if args.frame_ms < 16:
        parser.error("--frame-ms must be >= 16")
    if not args.source.is_dir():
        parser.error(f"Source folder not found: {args.source}")
    items, canvas, order, clips, expressions = read_source(args.source)
    build(items, canvas, order, clips, expressions, args.output, args.frame_ms)
    if args.bundle:
        bundle_path = args.output / "famm_rig.zip"
        with zipfile.ZipFile(bundle_path, "w", compression=zipfile.ZIP_STORED) as bundle:
            bundle.write(args.output / "famm_rig.json", "famm_rig.json")
            bundle.write(args.output / "famm_layers_atlas.webp", "famm_layers_atlas.webp")
        print(f"Bundle: {bundle_path}")


if __name__ == "__main__":
    main()
