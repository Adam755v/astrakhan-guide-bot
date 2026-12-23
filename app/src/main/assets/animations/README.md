# Character GIF animations

Place transparent or opaque animated GIF files in this folder. Filenames must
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
fall back to the installed portrait/atlas. The in-app Famm Gallery also has a
`＋ GIF` importer: select multiple original GIF files with these filenames.
They are copied unchanged into private app storage and take priority over bundled
clips. Imported files are checked for a GIF header, sensible dimensions, and a
working animation decoder before replacing an existing clip.

For mobile performance, source GIFs are downscaled at runtime to a maximum
768-pixel side and a 768 x 768 pixel working bitmap. Texture updates are capped
at about 30 uploads per second. Keep source files reasonably sized (ideally
512 px or less on their longest side). No network access is required at runtime.
