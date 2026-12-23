#!/usr/bin/env python3
"""Validate optional character GIF clips without third-party dependencies."""

from pathlib import Path
import sys

ASSET_DIR = Path("app/src/main/assets/animations")
ALLOWED_CLIPS = {
    "IDLE", "LISTEN", "TALK", "GREET", "WAVE", "THINK", "LAUGH", "POINT",
    "NOD", "SHRUG", "SURPRISE", "ANNOYED", "WORRIED", "CELEBRATE", "SHY",
    "INSPECT",
}
MAX_FILE_BYTES = 64 * 1024 * 1024
MAX_DIMENSION = 8192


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

    while position < len(data):
        marker = take(1)[0]
        if marker == 0x3B:  # GIF trailer
            trailer_found = True
            break
        if marker == 0x21:  # Extension block
            take(1)  # Extension label
            skip_sub_blocks()
            continue
        if marker == 0x2C:  # Image descriptor
            descriptor = take(9)
            local_packed = descriptor[8]
            if local_packed & 0x80:
                local_table_size = 3 * (1 << ((local_packed & 0x07) + 1))
                take(local_table_size)
            take(1)  # LZW minimum code size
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

    return width, height, frame_count, len(data)


def main() -> int:
    if not ASSET_DIR.exists():
        print(f"GIF folder not present: {ASSET_DIR}")
        return 0

    files = sorted(
        p for p in ASSET_DIR.iterdir()
        if p.is_file() and p.suffix.lower() == ".gif"
    )
    if not files:
        print("No GIF clips installed yet; optional animation assets are ready for import.")
        return 0

    errors = []
    for path in files:
        clip_name = path.stem
        if clip_name not in ALLOWED_CLIPS:
            errors.append(f"{path}: filename does not match a CharacterAnimator clip")
            continue
        try:
            width, height, frames, size = parse_gif(path)
            print(
                f"OK {path.name}: {width}x{height}, {frames} frames, "
                f"{size / 1024:.1f} KiB"
            )
        except (OSError, GifValidationError) as error:
            errors.append(f"{path}: {error}")

    if errors:
        print("\n".join(f"ERROR: {message}" for message in errors), file=sys.stderr)
        return 1

    missing = sorted(ALLOWED_CLIPS.difference({p.stem for p in files}))
    print(f"Validated {len(files)} GIF clip(s).")
    if missing:
        print("Still missing: " + ", ".join(missing))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
