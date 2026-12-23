# Pandæmonium: Mirror of Memories — Native Android game

A first-person fantasy exploration game built in Java and OpenGL ES 2.0. Rendering, input, character state, dialogue, puzzle logic and save data run natively on Android. There is no WebView or browser game layer.

## Native engine (v0.18.1)

- First-person 3D lounge, native touch controls, collision, dialogue and local save state.
- Famm world-space character sprite, still fallback, and optional atlas flipbook.
- Layered character rig: independent transparent parts with z-order, pivots, transform keyframes and per-layer source-frame switching.
- Transform interpolation includes position, size, alpha, scale and shortest-path rotation.
- Animation clips use the existing CharacterAnimator.Clip names.

## Layered Famm art pipeline

The renderer loads famm_rig.json and famm_layers_atlas.webp from app/src/main/assets/. The schema and example are documented in docs/FAMM_RIG_FORMAT.md; famm_rig.template.json contains sample coordinates, not real cutouts.

Prepare transparent PNGs aligned to one common character canvas in this layout:

    famm_source/
      IDLE/
        back_hair/0001.png
        body/0001.png
        face/0001.png
        front_hair/0001.png
      TALK/
        face/0001.png
        face/0002.png
      GREET/
        body/0001.png
        front_hair/0001.png

Install Pillow and run:

    python -m pip install pillow
    python tools/pack_famm_rig.py famm_source app/src/main/assets

The packer crops transparent margins while preserving position on the full canvas, packs the crops into one lossless WebP atlas, and writes the rig manifest. File numbers define frame order. Keep the separately sourced artwork files for creator credits and permission records. The packer does not download assets or extract them from another game.

Honest artwork status: the repository contains the supplied still Famm portrait, not a complete set of separately layered animation frames. The renderer and packer are implemented and the old portrait remains the fallback. Actual frame-by-frame movement appears after real transparent layer frames are supplied.

## Character gallery (v0.18.1)

- Native gallery with multi-select image import, category filters and fullscreen view.
- Long-press imported items to edit title, artist, source, category and permission note.
- Remove gallery entries without deleting the original device file.
- Large images are downsampled for previews.

## Build

GitHub Actions runs gradle clean assembleDebug with Java 17 and Android SDK 35. The debug artifact is named Pandemonium-Native-Android-debug-v0.18.1.


Timeline refinement (v0.18.1): absent layer entries now hold the previous valid frame/transform, and looping clips interpolate from their last keyframe back to the first.
