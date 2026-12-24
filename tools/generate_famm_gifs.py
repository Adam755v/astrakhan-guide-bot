#!/usr/bin/env python3
"""Build the bundled Famm motion clips from the project's existing portrait art.

The clips are deliberately restrained transform animations (body sway, bob, nod,
lean and bounce). Detailed hand gestures and facial-expression changes still belong
in a layered rig authored from separate character layers.
"""
from __future__ import annotations

import argparse
import io
import math
import tempfile
from pathlib import Path

from PIL import Image, ImageOps

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app" / "src" / "main" / "assets"
SOURCE = ASSETS / "famm_dialogue.webp"
OUT = ASSETS / "animations"

# (frames, frame delay ms, profile)
CLIPS = {
    "IDLE": (16, 90, "idle"),
    "LISTEN": (16, 100, "listen"),
    "TALK": (16, 80, "talk"),
    "GREET": (16, 90, "greet"),       # 1.44 s
    "WAVE": (17, 100, "wave"),         # 1.70 s
    "THINK": (21, 100, "think"),       # 2.10 s
    "LAUGH": (13, 100, "laugh"),       # 1.30 s
    "POINT": (11, 100, "point"),       # 1.10 s
    "NOD": (17, 50, "nod"),             # 0.85 s
    "SHRUG": (12, 100, "shrug"),       # 1.20 s
    "SURPRISE": (9, 100, "surprise"),  # 0.90 s
    "ANNOYED": (10, 100, "annoyed"),   # 1.00 s
    "WORRIED": (17, 100, "worried"),   # 1.70 s
    "CELEBRATE": (18, 100, "celebrate"),# 1.80 s
    "SHY": (14, 100, "shy"),            # 1.40 s
    "INSPECT": (25, 50, "inspect"),    # 1.25 s
}


def mirror_pad(image: Image.Image, pad: int = 20) -> Image.Image:
    w, h = image.size
    canvas = Image.new("RGB", (w + 2 * pad, h + 2 * pad))
    canvas.paste(image, (pad, pad))
    canvas.paste(image.crop((0, 0, w, 1)).resize((w, pad)), (pad, 0))
    canvas.paste(image.crop((0, h - 1, w, h)).resize((w, pad)), (pad, h + pad))
    canvas.paste(image.crop((0, 0, 1, h)).resize((pad, h)), (0, pad))
    canvas.paste(image.crop((w - 1, 0, w, h)).resize((pad, h)), (w + pad, pad))
    canvas.paste(canvas.crop((pad, pad, pad + 1, pad + 1)).resize((pad, pad)), (0, 0))
    canvas.paste(canvas.crop((w + pad - 1, pad, w + pad, pad + 1)).resize((pad, pad)), (w + pad, 0))
    canvas.paste(canvas.crop((pad, h + pad - 1, pad + 1, h + pad)).resize((pad, pad)), (0, h + pad))
    canvas.paste(canvas.crop((w + pad - 1, h + pad - 1, w + pad, h + pad)).resize((pad, pad)), (w + pad, h + pad))
    return canvas


def motion(profile: str, phase: float) -> tuple[float, float, float, float]:
    s = math.sin(phase)
    c = math.cos(phase)
    # Return horizontal/vertical translation (px), rotation (degrees), scale.
    if profile == "idle":
        return 1.0 * s, -2.0 * c, 0.8 * s, 1.0 + 0.008 * c
    if profile == "listen":
        return 1.3 * s, -2.2 * c, 2.0 * s, 1.0 + 0.006 * c
    if profile == "talk":
        return 0.8 * math.sin(2 * phase), -2.0 * math.sin(3 * phase), 0.9 * math.sin(2 * phase), 1.0 + 0.008 * abs(math.sin(3 * phase))
    if profile == "greet":
        pulse = (1.0 - c) * 0.5
        return 1.2 * s, -5.0 * pulse, 1.8 * s, 1.0 + 0.018 * pulse
    if profile == "wave":
        return 4.5 * s, -1.3 * c, 3.5 * s, 1.0 + 0.006 * c
    if profile == "think":
        return -1.5 + 1.5 * s, -2.0 * c, -3.2 + 1.2 * s, 1.0
    if profile == "laugh":
        bounce = abs(s)
        return 1.0 * s, -5.0 * bounce, 2.0 * s, 1.0 + 0.02 * bounce
    if profile == "point":
        pulse = (1.0 - c) * 0.5
        return 3.0 * pulse, -1.5 * pulse, -1.5 * pulse, 1.0 + 0.045 * pulse
    if profile == "nod":
        return 0.5 * s, -4.5 * math.sin(2 * phase), 2.0 * math.sin(2 * phase), 1.0
    if profile == "shrug":
        return 1.5 * s, -3.5 * abs(s), 1.5 * s, 1.0 + 0.018 * abs(s)
    if profile == "surprise":
        pulse = (1.0 - c) * 0.5
        return 0.0, -5.0 * pulse, 0.0, 1.0 + 0.075 * pulse
    if profile == "annoyed":
        return 3.8 * math.sin(3 * phase), 0.5 * s, 3.2 * math.sin(3 * phase), 1.0
    if profile == "worried":
        tremor = math.sin(5 * phase)
        return 2.2 * tremor, -0.8 + 1.5 * math.sin(2 * phase), 2.2 * tremor, 1.0
    if profile == "celebrate":
        bounce = abs(s)
        return 1.8 * s, -6.0 * bounce, 2.2 * s, 1.0 + 0.03 * bounce
    if profile == "shy":
        pulse = (1.0 - c) * 0.5
        return -1.2 * pulse, 3.0 * pulse, -2.8 * pulse, 1.0 - 0.008 * pulse
    if profile == "inspect":
        pulse = (1.0 - c) * 0.5
        return 0.8 * pulse, -4.0 * pulse, -1.8 * pulse, 1.0 + 0.055 * pulse
    raise ValueError(f"unknown motion profile: {profile}")


def render_frame(padded: Image.Image, width: int, height: int, phase: float, profile: str) -> Image.Image:
    pad = 12
    dx, dy, angle, scale = motion(profile, phase)
    center = (width / 2 + pad, height / 2 + pad)
    transformed = padded.rotate(angle, resample=Image.Resampling.BICUBIC, center=center)
    nw = max(1, round(transformed.width * scale))
    nh = max(1, round(transformed.height * scale))
    transformed = transformed.resize((nw, nh), Image.Resampling.LANCZOS)
    canvas = Image.new("RGB", padded.size)
    canvas.paste(transformed, ((canvas.width - nw) // 2 + round(dx), (canvas.height - nh) // 2 + round(dy)))
    return canvas.crop((pad, pad, pad + width, pad + height))


def make_gif(base: Image.Image, name: str, frames: int, delay: int, profile: str) -> bytes:
    base = base.resize((128, 221), Image.Resampling.LANCZOS)
    padded = mirror_pad(base, 12)
    palette = base.quantize(colors=96, method=Image.Quantize.MEDIANCUT)
    rendered = []
    for i in range(frames):
        phase = 2.0 * math.pi * i / frames
        frame = render_frame(padded, *base.size, phase, profile)
        # One shared palette keeps frames small and avoids palette flicker.
        rendered.append(frame.quantize(palette=palette, dither=Image.Dither.NONE))
    output = io.BytesIO()
    rendered[0].save(
        output,
        format="GIF",
        save_all=True,
        append_images=rendered[1:],
        duration=delay,
        loop=0,
        disposal=1,
        optimize=True,
    )
    return output.getvalue()


def generate(destination: Path) -> dict[str, int]:
    with Image.open(SOURCE) as opened:
        opened.load()
        base = opened.convert("RGB")
    destination.mkdir(parents=True, exist_ok=True)
    if destination.resolve() == OUT.resolve():
        # Repair the truncated bundled portrait using the known-good portrait source.
        (ASSETS / "famm_portrait.webp").write_bytes(SOURCE.read_bytes())
    sizes = {}
    for name, (frames, delay, profile) in CLIPS.items():
        payload = make_gif(base, name, frames, delay, profile)
        (destination / f"{name}.gif").write_bytes(payload)
        sizes[name] = len(payload)
    return sizes


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true", help="compare generated clips with bundled files")
    args = parser.parse_args()
    if not SOURCE.is_file():
        raise SystemExit(f"source character image missing: {SOURCE}")
    if args.check:
        with tempfile.TemporaryDirectory(prefix="famm-gif-check-") as temp:
            generated = generate(Path(temp))
            mismatch = []
            for name in CLIPS:
                expected = (OUT / f"{name}.gif").read_bytes() if (OUT / f"{name}.gif").is_file() else None
                actual = (Path(temp) / f"{name}.gif").read_bytes()
                if expected != actual:
                    mismatch.append(name)
            if (ASSETS / "famm_portrait.webp").read_bytes() != SOURCE.read_bytes():
                mismatch.append("famm_portrait.webp")
            if mismatch:
                raise SystemExit("GIF assets differ from generator output: " + ", ".join(mismatch))
            print(f"OK: all {len(generated)} bundled GIFs and the portrait match the generator source")
    else:
        sizes = generate(OUT)
        for name, size in sizes.items():
            print(f"{name}.gif: {size / 1024:.1f} KiB")
        print(f"Generated {len(sizes)} animation clips in {OUT}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
