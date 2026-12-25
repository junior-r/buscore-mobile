Offline circuit viewer (schematic, 3D board, 3D part), loaded by `CircuitView` in a WebView with
network loads blocked.

- `circuit.js`: our viewer (same rules as buscore-web `entities/schematic`: glyphs, layout, board,
  build-part). Keep both apps in step.
- `three.min.js`: three.js 0.188.0 + `OrbitControls` (MIT, https://github.com/mrdoob/three.js),
  same version as buscore-web, bundled as an IIFE (global `THREE`):
  `printf "export * from 'three';\nexport { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js';\n" > entry.js`
  then `npx esbuild@0.25.0 entry.js --bundle --format=iife --global-name=THREE --minify --outfile=three.min.js`
  (with `three@0.188.0` installed next to `entry.js`).
- `dagre.min.js`: @dagrejs/dagre 3.1.3 `dist/dagre.min.js` (MIT, https://github.com/dagrejs/dagre).
- `parts.js`: written by `scripts/pull-contracts.sh` from `contracts/parts.v1.json` (the backend's
  procedural parts catalog). Do not edit.
