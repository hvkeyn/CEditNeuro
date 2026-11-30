# Paper explainer support

The skill turns a paper into an original, code-animated science video. It is not Manim and does not install Python, LaTeX, ffmpeg, Node, or 3Blue1Brown assets.

## Inputs

- a digital PDF in the project → `paper_text`;
- an arXiv/DOI/title → `reference`, then the paper HTML or abstract;
- a public PDF URL → `http_request save_path=research/paper.pdf`, then `paper_text`.

`paper_text` reads a PDF text layer only. Scanned pages, formulas, and figures can be empty or broken; the skill must say so instead of inventing them.

## Output

```text
paper/<slug>/sources.md
paper/<slug>/script.md
paper/<slug>/film.html
paper/<slug>/film.mp4
paper/<slug>/receipt.md
```

6–10 beats, 90–180 seconds. Every number on screen comes from the extracted paper text. The style is inspired by visual math explainers, not a copy of their branding, voice, music, or scenes.

## Limits

- no Manim, LaTeX, Python, Node, ffmpeg, or six workers;
- no arXiv/paywall bypass;
- optional `voiceover` only when configured;
- a “2-minute” request is a target, not a promise;
- no upload to YouTube.
