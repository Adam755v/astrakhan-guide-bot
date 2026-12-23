# Character GIF animations

Place transparent or opaque animated GIF files in this folder. Each filename must
match a `CharacterAnimator.Clip` enum name exactly (uppercase):

- `IDLE.gif`
- `LISTEN.gif`
- `TALK.gif`
- `GREET.gif`
- `WAVE.gif`
- `THINK.gif`
- `LAUGH.gif`
- `POINT.gif`
- `NOD.gif`
- `SHRUG.gif`
- `SURPRISE.gif`
- `ANNOYED.gif`
- `WORRIED.gif`
- `CELEBRATE.gif`
- `SHY.gif`
- `INSPECT.gif`

The renderer plays the matching GIF automatically and loops it. Missing clips
fall back to the installed portrait/atlas and existing animation controller.
No network access is required at runtime.

For mobile performance, source GIFs are downscaled at runtime to a maximum
768-pixel side and a 768 x 768 pixel working bitmap. Texture updates are capped
at about 30 uploads per second rather than uploading the full bitmap at every
screen refresh. Keep source files reasonably sized (ideally 512 px or less on
their longest side).

The Android build runs `tools/validate_animation_assets.py` on this folder.
It checks GIF structure, frame count, dimensions, and clip filenames. It does
not require every clip to be present yet, so the project remains buildable while
the original animation files are being assembled.
