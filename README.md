# Pandæmonium: Mirror of Memories — Native Android game

A first-person fantasy exploration game built in Java and OpenGL ES 2.0. Rendering, input, character state, dialogue, puzzle logic and save data run natively on Android. There is no WebView or browser game layer.

## Native engine (v0.19.0)

- First-person 3D lounge, native touch controls, collision, dialogue and local save state.
- The OpenGL renderer calls the layered character rig directly and falls back to the existing atlas/portrait when no rig manifest exists.
- Independent transparent body/hair/face/arm/mouth layers with z-order, pivots and interpolated transforms.
- A separate facial-expression channel: neutral, smile, happy, talking, thinking, laughing, surprised, annoyed, worried, shy and confused.
- Body clips and face expressions are separate. A TALK body/mouth clip does not restart body transforms.
- `pack_famm_rig.py` combines aligned transparent PNG animation frames and expression sprites into a lossless WebP atlas plus JSON manifest.

## Layered Famm source layout

Prepare transparent PNGs aligned to one common canvas:

    famm_source/
      IDLE/
        body/0001.png
        back_hair/0001.png
        front_hair/0001.png
        face/0001.png
      TALK/
        mouth/0001.png
        mouth/0002.png
      GREET/
        arm/0001.png
      EXPRESSIONS/
        NEUTRAL/face/0001.png
        SMILE/face/0001.png
        SURPRISED/face/0001.png

Install Pillow and run:

    python -m pip install pillow
    python pack_famm_rig.py famm_source app/src/main/assets

This generates `famm_layers_atlas.webp` and `famm_rig.json`. Keep source artwork and creator/permission records separately. The packer does not scrape websites or extract files from another application.

**Current artwork status:** this repository contains the originally supplied still portrait, not complete transparent body/hair/face layers or facial-expression frames. The renderer and packing pipeline are now connected; actual multi-layer animation appears once those PNG source frames are added.

## Character gallery (v0.19.0)

- Native gallery with multi-select image import, category filters and fullscreen view.
- Long-press imported items to edit title, artist, source, category and permission note.
- Remove gallery entries without deleting the original device file.
- Large images are downsampled for previews.

## Build

GitHub Actions runs `gradle clean assembleDebug` with Java 17 and Android SDK 35. The debug artifact is named `Pandemonium-Native-Android-debug-v0.19.0`.
