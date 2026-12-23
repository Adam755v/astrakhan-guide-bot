# Character GIF animations

Place transparent or opaque GIF files in this folder. The filename must match a
`CharacterAnimator.Clip` enum name exactly (uppercase), for example:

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

The renderer plays the matching GIF automatically and loops it. If a clip GIF
is missing, it falls back to the installed portrait/atlas and procedural motion.
Keep each GIF reasonably sized for mobile (ideally at or below 512 px on its
longest side). All files are loaded from Android assets; no network access is
needed at runtime.
