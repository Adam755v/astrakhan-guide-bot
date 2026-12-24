# Bundled Famm GIF animations

This directory contains the complete 16-clip animation set used by \`CharacterAnimator\`.
Each GIF is an opaque 128x221 portrait-motion loop derived from the portrait already
in this project. The clips use distinct timing and motion profiles: idle/breathing,
listening sway, talking bounce, greeting, side sway, thinking tilt, laugh bounce,
forward point/lean, nod, shrug-like sway, surprise zoom, annoyed shake, worried
tremble, celebration bounce, shy lean, and inspection lean.

These are motion clips based on a single flattened portrait. They do not invent
separate arm poses or new facial drawings. Use the layered-rig importer when detailed
hand gestures, independent hair movement, or authored expression changes are needed.

Filenames must match \`CharacterAnimator.Clip\` exactly (uppercase):

\`IDLE.gif\`, \`LISTEN.gif\`, \`TALK.gif\`, \`GREET.gif\`, \`WAVE.gif\`, \`THINK.gif\`,
\`LAUGH.gif\`, \`POINT.gif\`, \`NOD.gif\`, \`SHRUG.gif\`, \`SURPRISE.gif\`, \`ANNOYED.gif\`,
\`WORRIED.gif\`, \`CELEBRATE.gif\`, \`SHY.gif\`, \`INSPECT.gif\`.

The renderer plays the matching bundled GIF automatically. User-imported clips with
the same filenames are stored in private app storage and take priority over bundled
clips. Missing clips fall back to the installed layered rig, sprite atlas, or portrait.
No network access is required at runtime.

Regenerate clips from the existing \`famm_dialogue.webp\` portrait with:

\`\`\`bash
python tools/generate_famm_gifs.py
python tools/validate_animation_assets.py
\`\`\`
