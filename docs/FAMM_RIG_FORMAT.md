# Layered Famm rig format

The native renderer can load famm_rig.json and famm_layers_atlas.webp from app/src/main/assets/.

- atlas: transparent PNG/WebP atlas. All source rectangles refer to pixels in this image.
- canvasAspect: width / height of the complete character canvas.
- layers: independent transparent parts sorted by z (low to high). Each layer has id, a source rectangle (srcX/srcY/srcW/srcH) and a normalized destination rectangle (x/y/w/h) on the complete character canvas.
- pivotX/pivotY: rotation pivot inside the layer rectangle, normalized from 0 to 1.
- animations: keys match CharacterAnimator.Clip names. Each clip has loop, optional durationMs or frameDurationMs, and time-ordered frames.
- Each frame has atMs and a layers object keyed by layer id. A layer entry may override source rectangle, destination rectangle, offsets, scale, rotation and alpha.
- Source rectangles switch at keyframe boundaries. Position, size, alpha, scale and rotation interpolate between keyframes. Angles use shortest-path interpolation.

All images must be aligned to the same transparent character canvas before atlas packing. Keep original art files separately; the atlas is only the runtime texture. The supplied template contains example coordinates, not real Famm cutouts. Do not copy its sample rectangles blindly.

Suggested source folder:
famm_source/IDLE/back_hair/0001.png
famm_source/IDLE/body/0001.png
famm_source/IDLE/face/0001.png
famm_source/IDLE/front_hair/0001.png
famm_source/TALK/face/0001.png
famm_source/TALK/face/0002.png
famm_source/GREET/body/0001.png

Frames should be transparent PNGs with the same canvas dimensions and alignment. The packer crops transparent margins, retains each crop's position on the original canvas, builds one atlas, and writes the JSON timeline. Missing frames hold the previous layer frame. See tools/pack_famm_rig.py.

Current asset note: the repository still contains the supplied still portrait, not a complete set of independently separated body/hair/face frames. The renderer and format are ready; actual frame animation becomes visible when real transparent layers and frames are added.
