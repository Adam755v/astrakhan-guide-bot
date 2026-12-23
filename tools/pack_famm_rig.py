#!/usr/bin/env python3
"""Pack aligned transparent per-layer animation frames into a WebP atlas + rig JSON.

Input layout:
  famm_source/<CLIP>/<LAYER>/<FRAME>.png

Every PNG must use the same full character-canvas dimensions and alignment.
Pillow is required: python -m pip install pillow
"""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path
from PIL import Image

CLIPS = {"IDLE", "LISTEN", "TALK", "GREET", "WAVE", "THINK", "LAUGH",
         "POINT", "NOD", "SHRUG", "SURPRISE", "ANNOYED", "WORRIED",
         "CELEBRATE", "SHY", "INSPECT"}
FRAME_RE = re.compile(r"(\d+)")


def frame_number(path: Path) -> int:
    match = FRAME_RE.search(path.stem)
    return int(match.group(1)) if match else 0


def alpha_bounds(image: Image.Image):
    return image.getchannel("A").getbbox() or (0, 0, 1, 1)


def pack_shelf(items, max_width=4096, padding=2):
    items = sorted(items, key=lambda it: (-it["image"].height, -it["image"].width, it["key"]))
    x = y = shelf_h = 0
    used_w = 0
    for item in items:
        image = item["image"]
        if image.width + padding * 2 > max_width:
            raise ValueError(f"{item['key']}: crop width exceeds {max_width}px")
        if x + image.width + padding * 2 > max_width:
            y += shelf_h
            x = 0
            shelf_h = 0
        item["atlas_x"] = x + padding
        item["atlas_y"] = y + padding
        x += image.width + padding * 2
        shelf_h = max(shelf_h, image.height + padding * 2)
        used_w = max(used_w, x)
    used_h = y + shelf_h
    if used_h > max_width:
        raise ValueError(f"Packed atlas height {used_h}px exceeds {max_width}px. Split into smaller atlases.")
    return max(4, used_w), max(4, used_h)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path, help="famm_source folder")
    parser.add_argument("output", type=Path, help="Android assets folder")
    parser.add_argument("--frame-ms", type=int, default=100)
    parser.add_argument("--atlas-name", default="famm_layers_atlas.webp")
    parser.add_argument("--manifest-name", default="famm_rig.json")
    args = parser.parse_args()
    if args.frame_ms < 16:
        parser.error("--frame-ms must be at least 16")
    if not args.source.is_dir():
        parser.error(f"Source folder not found: {args.source}")

    frames = []
    canvas_size = None
    layer_order = {}
    seen_clips = set()
    for clip_dir in sorted(p for p in args.source.iterdir() if p.is_dir()):
        clip = clip_dir.name.upper()
        if clip not in CLIPS:
            continue
        seen_clips.add(clip)
        for layer_dir in sorted(p for p in clip_dir.iterdir() if p.is_dir()):
            layer = layer_dir.name
            for path in sorted(layer_dir.glob("*.png"), key=frame_number):
                with Image.open(path) as opened:
                    image = opened.convert("RGBA")
                if canvas_size is None:
                    canvas_size = image.size
                if image.size != canvas_size:
                    raise ValueError(f"{path}: canvas {image.size} differs from first frame {canvas_size}")
                left, top, right, bottom = alpha_bounds(image)
                crop = image.crop((left, top, right, bottom))
                key = f"{clip}/{layer}/{path.name}"
                frames.append({
                    "key": key, "clip": clip, "layer": layer,
                    "frame": frame_number(path), "image": crop,
                    "dst": (left, top, right-left, bottom-top)
                })
                layer_order.setdefault(layer, len(layer_order))

    if not frames or canvas_size is None:
        raise ValueError("No PNG frames found under <CLIP>/<LAYER>/")
    atlas_w, atlas_h = pack_shelf(frames)
    atlas = Image.new("RGBA", (atlas_w, atlas_h), (0, 0, 0, 0))
    for item in frames:
        atlas.alpha_composite(item["image"], (item["atlas_x"], item["atlas_y"]))

    clips_json = {}
    for clip in sorted(seen_clips):
        by_time = {}
        for item in frames:
            if item["clip"] != clip:
                continue
            at_ms = max(0, (item["frame"] - 1) * args.frame_ms)
            x, y, w, h = item["dst"]
            by_time.setdefault(at_ms, {})[item["layer"]] = {
                "srcX": item["atlas_x"], "srcY": item["atlas_y"],
                "srcW": item["image"].width, "srcH": item["image"].height,
                "x": x / canvas_size[0], "y": y / canvas_size[1],
                "w": w / canvas_size[0], "h": h / canvas_size[1],
                "pivotX": 0.5, "pivotY": 0.5
            }
        ordered = sorted(by_time.items())
        keyframes = [{"atMs": at_ms, "layers": states} for at_ms, states in ordered]
        duration = max(args.frame_ms, ordered[-1][0] + args.frame_ms)
        clips_json[clip] = {
            "loop": clip in {"IDLE", "LISTEN", "TALK"},
            "frameDurationMs": args.frame_ms,
            "durationMs": duration,
            "frames": keyframes
        }

    layers_json = []
    for layer, z in sorted(layer_order.items(), key=lambda pair: pair[1]):
        first = min((item for item in frames if item["layer"] == layer),
                    key=lambda item: (item["frame"], item["clip"]))
        x, y, w, h = first["dst"]
        layers_json.append({
            "id": layer, "z": z,
            "srcX": first["atlas_x"], "srcY": first["atlas_y"],
            "srcW": first["image"].width, "srcH": first["image"].height,
            "x": x / canvas_size[0], "y": y / canvas_size[1],
            "w": w / canvas_size[0], "h": h / canvas_size[1],
            "pivotX": 0.5, "pivotY": 0.5
        })

    args.output.mkdir(parents=True, exist_ok=True)
    atlas_path = args.output / args.atlas_name
    manifest_path = args.output / args.manifest_name
    atlas.save(atlas_path, "WEBP", lossless=True, method=6)
    manifest = {
        "atlas": args.atlas_name,
        "canvasAspect": canvas_size[0] / canvas_size[1],
        "layers": layers_json,
        "animations": clips_json
    }
    manifest_path.write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Atlas: {atlas_path} ({atlas_w}x{atlas_h})")
    print(f"Manifest: {manifest_path}")
    print(f"Layers: {len(layers_json)}; clips: {len(clips_json)}; frames: {len(frames)}")


if __name__ == "__main__":
    main()
