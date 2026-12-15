# Visualize Studio support

Upstream: https://github.com/Aaryan1524/Visualize (MIT).

Upstream is a Node 24 desktop skill with Three.js/WebGL, Chrome QA, Kokoro TTS (~90 MB) and a review pipeline. None of that is installed on this phone. CEdiNeuro's `visual_studio` writes one self-contained HTML with an isometric SVG cutaway or diagram, guided steps, controls, readouts, a Try it question, an Evidence drawer and browser Web Speech when available.

## Use

```text
use_skill visualize-interactive
visual_studio spec=<JSON>
open_file path=visual/<slug>.html
```

`spatial` is for physical machines (isometric boxes/cylinders), `diagram` for algorithms, protocols, ML and data flow. 3–8 parts, 5–7 steps.

## Limits

- no true 3D orbit, meshes, PBR, GPU shaders or CAD;
- no Kokoro voice or audio file; Read aloud uses browser Web Speech if available;
- no Node/Three.js/Chrome dependency and no upstream review signatures;
- a slider results in base + rate × control, not a general physics solver;
- illustrative dimensions and claims must be labeled; no safety-critical or medical certainty.
