#!/usr/bin/env python3
"""Validate the complete bundled Famm GIF set and its source portrait."""
from pathlib import Path
import sys

from PIL import Image, ImageSequence

ASSET_ROOT = Path("app/src/main/assets")
ASSET_DIR = ASSET_ROOT / "animations"
ALLOWED_CLIPS = {
    "IDLE", "LISTEN", "TALK", "GREET", "WAVE", "THINK", "LAUGH", "POINT",
    "NOD", "SHRUG", "SURPRISE", "ANNOYED", "WORRIED", "CELEBRATE", "SHY",
    "INSPECT",
}
EXPECTED_DURATION_MS = {
    "IDLE": 1440, "LISTEN": 1600, "TALK": 1280,
    "GREET": 1450, "WAVE": 1700, "THINK": 2100,
    "LAUGH": 1300, "POINT": 1100, "NOD": 850,
    "SHRUG": 1200, "SURPRISE": 900, "ANNOYED": 1000,
    "WORRIED": 1700, "CELEBRATE": 1800, "SHY": 1400,
    "INSPECT": 1250,
}
MAX_FILE_BYTES = 64 * 1024 * 1024
MAX_DIMENSION = 8192
EXPECTED_SIZE = (128, 221)


class GifValidationError(ValueError):
    pass


def parse_gif(path: Path):
    data = path.read_bytes()
    if len(data) > MAX_FILE_BYTES:
        raise GifValidationError(f"file is larger than {MAX_FILE_BYTES // (1024 * 1024)} MiB")
    if len(data) < 14 or data[:6] not in (b"GIF87a", b"GIF89a"):
        raise GifValidationError("missing GIF87a/GIF89a header")

    width = int.from_bytes(data[6:8], "little")
    height = int.from_bytes(data[8:10], "little")
    if width == 0 or height == 0:
        raise GifValidationError("logical screen size is zero")
    if width > MAX_DIMENSION or height > MAX_DIMENSION:
        raise GifValidationError(f"dimensions exceed {MAX_DIMENSION} x {MAX_DIMENSION}")

    position = 13
    screen_packed = data[10]

    def take(count: int) -> bytes:
        nonlocal position
        end = position + count
        if end > len(data):
            raise GifValidationError("truncated GIF data")
        chunk = data[position:end]
        position = end
        return chunk

    def skip_sub_blocks():
        while True:
            size = take(1)[0]
            if size == 0:
                return
            take(size)

    if screen_packed & 0x80:
        color_table_size = 3 * (1 << ((screen_packed & 0x07) + 1))
        take(color_table_size)

    frame_count = 0
    trailer_found = False
    loop_extension = False
    while position < len(data):
        marker = take(1)[0]
        if marker == 0x3B:
            trailer_found = True
            break
        if marker == 0x21:
            label = take(1)[0]
            if label == 0xFF:
                block_size = take(1)[0]
                app_id = take(block_size)
                if app_id.startswith(b"NETSCAPE2.0") or app_id.startswith(b"ANIMEXTS1.0"):
                    loop_extension = True
                skip_sub_blocks()
            else:
                skip_sub_blocks()
            continue
        if marker == 0x2C:
            descriptor = take(9)
            local_packed = descriptor[8]
            if local_packed & 0x80:
                local_table_size = 3 * (1 << ((local_packed & 0x07) + 1))
                take(local_table_size)
            take(1)
            skip_sub_blocks()
            frame_count += 1
            if frame_count > 5000:
                raise GifValidationError("animation contains more than 5000 frames")
            continue
        raise GifValidationError(f"unexpected block marker 0x{marker:02x}")

    if not trailer_found:
        raise GifValidationError("missing GIF trailer; file may be truncated")
    if frame_count < 2:
        raise GifValidationError("GIF has fewer than two image frames; animation is required")
    if not loop_extension:
        raise GifValidationError("GIF is missing its infinite-loop extension")

    # Pillow performs actual LZW decoding; the raw parser above checks block integrity.
    decoded_frames = 0
    duration_ms = 0
    try:
        with Image.open(path) as image:
            if image.size != EXPECTED_SIZE:
                raise GifValidationError(f"expected {EXPECTED_SIZE[0]}x{EXPECTED_SIZE[1]}, got {image.width}x{image.height}")
            for frame in ImageSequence.Iterator(image):
                frame.load()
                decoded_frames += 1
                duration_ms += int(frame.info.get("duration", 0) or 0)
    except GifValidationError:
        raise
    except Exception as error:
        raise GifValidationError(f"decoder failed: {error}") from error
    if decoded_frames != frame_count:
        raise GifValidationError(f"frame count mismatch: block parser={frame_count}, decoder={decoded_frames}")
    return width, height, frame_count, duration_ms, len(data)


def main() -> int:
    errors = []
    for image_name in ("famm_portrait.webp", "famm_dialogue.webp"):
        path = ASSET_ROOT / image_name
        try:
            with Image.open(path) as image:
                image.load()
                if image.width < 128 or image.height < 128:
                    raise ValueError(f"unexpected image dimensions {image.size}")
                print(f"OK {image_name}: {image.width}x{image.height} WebP decoded")
        except Exception as error:
            errors.append(f"{path}: image decode failed: {error}")

    files = sorted(p for p in ASSET_DIR.iterdir() if p.is_file() and p.suffix.lower() == ".gif") if ASSET_DIR.exists() else []
    found = {p.stem for p in files}
    missing = sorted(ALLOWED_CLIPS - found)
    extras = sorted(found - ALLOWED_CLIPS)
    if missing:
        errors.append("missing bundled GIF clips: " + ", ".join(missing))
    if extras:
        errors.append("unsupported GIF clip names: " + ", ".join(extras))

    total_bytes = 0
    for path in files:
        try:
            width, height, frames, duration, size = parse_gif(path)
            expected = EXPECTED_DURATION_MS[path.stem]
            if abs(duration - expected) > 20:
                raise GifValidationError(f"duration {duration}ms differs from expected {expected}ms")
            total_bytes += size
            print(f"OK {path.name}: {width}x{height}, {frames} frames, {duration} ms, {size / 1024:.1f} KiB")
        except (OSError, GifValidationError, KeyError) as error:
            errors.append(f"{path}: {error}")
    if total_bytes > 8 * 1024 * 1024:
        errors.append(f"bundled GIF set exceeds 8 MiB: {total_bytes / (1024 * 1024):.2f} MiB")

    if errors:
        print("\n".join(f"ERROR: {message}" for message in errors), file=sys.stderr)
        return 1
    print(f"Validated complete {len(files)}/16 GIF set ({total_bytes / (1024 * 1024):.2f} MiB) and both WebP portraits.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
