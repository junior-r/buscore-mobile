/*
 * BusCore offline circuit viewer (Android WebView). Draws one circuit graph as a schematic with
 * real symbols, as packages on a 3D board, and one package in 3D (rotate, explode, X-ray).
 * Globals: THREE (three.min.js), dagre (dagre.min.js), PARTS (parts.js, the backend catalog).
 * Data comes from the app as JSON; every text is set with textContent (never parsed as HTML).
 * Same rules as buscore-web's entities/schematic (graph-layout, board, build-part): keep in step.
 */
(function () {
  'use strict';

  var SVG = 'http://www.w3.org/2000/svg';
  var SYMBOLS = {
    RESISTOR: 'M4 20h12l3-6 6 12 6-12 6 12 6-12 3 6h14',
    CAPACITOR: 'M4 20h24M28 8v24M36 8v24M36 20h24',
    CAPACITOR_POLARIZED: 'M4 20h24M28 8v24M38 8q-4 12 0 24M36 20h24M18 10h6M21 7v6',
    INDUCTOR: 'M4 20h10a5 5 0 0 1 10 0a5 5 0 0 1 10 0a5 5 0 0 1 10 0a5 5 0 0 1 10 0h10',
    DIODE: 'M4 20h20M24 8v24l16-12zM40 8v24M40 20h20',
    ZENER: 'M4 20h20M24 8v24l16-12zM36 6l4 2v24l4 2M40 20h20',
    SCHOTTKY: 'M4 20h20M24 8v24l16-12zM44 10h-4v20h-4M40 20h20M44 10v3M36 30v-3',
    LED: 'M4 20h20M24 8v24l16-12zM40 8v24M40 20h20M44 6l6-5M48 9l6-5',
    FUSE: 'M4 20h12M16 13h32v14H16zM16 20h32M48 20h12',
    CRYSTAL: 'M4 20h18M22 10v20M42 10v20M27 8h10v24H27zM42 20h18',
    TRANSFORMER: 'M4 10h12a4 4 0 0 1 0 8a4 4 0 0 1 0 8a4 4 0 0 1 0 8H4M28 6v30M34 6v30M60 10H48a4 4 0 0 0 0 8a4 4 0 0 0 0 8a4 4 0 0 0 0 8h12',
    MOSFET_N: 'M4 28h18M22 12v18M27 10v4M27 18v4M27 26v4M27 12h17V4M27 28h17v8M27 20h9M31 17l5 3-5 3M44 20h16',
    MOSFET_P: 'M4 28h18M22 12v18M27 10v4M27 18v4M27 26v4M27 12h17V4M27 28h17v8M27 20h9M33 17l-5 3 5 3M44 20h16',
    BJT_NPN: 'M4 20h18M22 8v24M22 14l18-10M22 26l18 10M34 30l6 6-8 0M40 4v-2M40 36v2',
    BJT_PNP: 'M4 20h18M22 8v24M22 14l18-10M22 26l18 10M28 10l-6 4 8 1M40 4v-2M40 36v2',
    OTHER: 'M4 20h14M18 8h28v24H18zM46 20h14M28 20h8',
  };
  /* Old visuals have no symbol: guess it from the part's name (es/en), most specific first. */
  var HINTS = [
    [/mosfet|\bfet\b/, 'MOSFET_N'], [/transistor|\bbjt\b/, 'BJT_NPN'], [/schottky/, 'SCHOTTKY'], [/zener/, 'ZENER'],
    [/\bled\b/, 'LED'], [/diod/, 'DIODE'], [/bobina|inductor|choke/, 'INDUCTOR'], [/transformador|transformer/, 'TRANSFORMER'],
    [/capacitor|condensador/, 'CAPACITOR'], [/resist/, 'RESISTOR'], [/fusible|fuse/, 'FUSE'], [/cristal|crystal|oscilador/, 'CRYSTAL'],
    [/conector|connector/, 'CONNECTOR'],
  ];
  var WIRE = { POWERS: ['warn', null, 2], SIGNAL: ['info', null, 1.6], ENABLES: ['success', '6 4', 1.6], FEEDS: ['accent', '2 4', 1.6], PART_OF: ['muted', '1 4', 1.2] };
  var CHAR_W = 7.2;
  var MONO_W = 7.5;

  var C; // colours
  var T; // texts
  var LOCALE;
  var H; // viewer height, CSS px

  function el(tag, attrs, parent) {
    var e = tag.indexOf('svg:') === 0 ? document.createElementNS(SVG, tag.slice(4)) : document.createElement(tag);
    for (var k in attrs || {}) if (attrs[k] !== null && attrs[k] !== undefined) e.setAttribute(k, attrs[k]);
    if (parent) parent.appendChild(e);
    return e;
  }
  function text(e, s) { e.textContent = s; return e; }
  function local(t) { return LOCALE === 'es' ? t.es : t.en; }

  function symbolOf(n) {
    if (n.symbol) return n.symbol;
    if (n.type !== 'COMPONENT') return null;
    var name = n.label.toLowerCase();
    for (var i = 0; i < HINTS.length; i++) if (HINTS[i][0].test(name)) return HINTS[i][1];
    return null;
  }
  function glyphOf(n) {
    var s = symbolOf(n);
    if (s === 'IC') return { kind: 'ic' };
    if (s === 'CONNECTOR') return { kind: 'connector' };
    if (s) return { kind: 'part', symbol: s };
    var byType = { RAIL: 'rail', SIGNAL: 'signal', IC: 'ic', CONNECTOR: 'connector' };
    if (n.type === 'COMPONENT') return { kind: 'part', symbol: 'OTHER' };
    return { kind: byType[n.type] || 'block' };
  }
  function packageOf(n) {
    if (n.pkg && PARTS.packages[n.pkg]) return n.pkg;
    var s = symbolOf(n);
    return (s && PARTS.bySymbol[s]) || PARTS.byNodeType[n.type] || 'MODULE';
  }

  function wrap(label, max) {
    var lines = [];
    var line = '';
    label.trim().split(/\s+/).forEach(function (w) {
      var piece = w.length > max ? w.slice(0, max - 1) + '…' : w;
      if (!line) line = piece;
      else if (line.length + 1 + piece.length <= max) line += ' ' + piece;
      else { lines.push(line); line = piece; }
    });
    if (line) lines.push(line);
    if (lines.length > 3) { lines = lines.slice(0, 3); lines[2] += '…'; }
    return lines;
  }
  function clamp(v, lo, hi) { return Math.min(hi, Math.max(lo, v)); }

  /* Box and glyph size of one piece (same rules as the web's graph-layout measure). */
  function measure(n, glyph, tb) {
    var detailH = n.voltage ? 14 : 0;
    var lines;
    if (glyph.kind === 'part' || glyph.kind === 'connector') {
      var aw = glyph.kind === 'part' ? 80 : 46;
      var ah = glyph.kind === 'part' ? 50 : 56;
      if (!tb) {
        var w = Math.round(clamp(n.label.length * CHAR_W, aw, 150));
        lines = wrap(n.label, Math.floor(w / CHAR_W));
        return { w: w, h: ah + 4 + lines.length * 15 + detailH, art: { x: (w - aw) / 2, y: 0, w: aw, h: ah }, caption: 'below', lines: lines };
      }
      var cap = Math.round(clamp(n.label.length * CHAR_W, 48, 130));
      lines = wrap(n.label, Math.floor(cap / CHAR_W));
      var sw = glyph.kind === 'part' ? 50 : aw;
      var sh = glyph.kind === 'part' ? 80 : ah;
      return { w: sw + 8 + cap, h: Math.max(sh, lines.length * 15 + detailH), art: { x: 0, y: 0, w: sw, h: sh }, caption: 'right', lines: lines };
    }
    if (glyph.kind === 'rail' || glyph.kind === 'signal') {
      var tw = Math.round(clamp(n.label.length * MONO_W + 42, 72, 260));
      return { w: tw, h: 28 + detailH, art: { x: 0, y: 0, w: tw, h: 28 }, caption: 'inside', lines: wrap(n.label, Math.floor((tw - 42) / MONO_W)).slice(0, 1) };
    }
    if (glyph.kind === 'ic') {
      var body = Math.round(clamp(n.label.length * CHAR_W + 28, 96, 190));
      lines = wrap(n.label, Math.floor((body - 24) / CHAR_W));
      var ih = Math.max(56, 22 + lines.length * 15 + detailH);
      return { w: body + 16, h: ih, art: { x: 0, y: 0, w: body + 16, h: ih }, caption: 'inside', lines: lines };
    }
    var bw = Math.round(clamp(n.label.length * CHAR_W + 24, 104, 196));
    lines = wrap(n.label, Math.floor((bw - 24) / CHAR_W));
    var bh = 20 + lines.length * 15 + detailH;
    return { w: bw, h: bh, art: { x: 0, y: 0, w: bw, h: bh }, caption: 'inside', lines: lines };
  }

  /* Deterministic layered layout (dagre) with orthogonal wires between the glyphs' sides. */
  function layout(graph) {
    var tb = graph.topDown;
    var g = new dagre.graphlib.Graph({ multigraph: true });
    g.setGraph({ rankdir: tb ? 'TB' : 'LR', nodesep: 30, ranksep: 70, edgesep: 14, marginx: 16, marginy: 16 });
    g.setDefaultEdgeLabel(function () { return {}; });
    var sizes = {};
    graph.nodes.forEach(function (n) {
      var glyph = glyphOf(n);
      sizes[n.id] = { glyph: glyph, s: measure(n, glyph, tb) };
      g.setNode(n.id, { width: sizes[n.id].s.w, height: sizes[n.id].s.h });
    });
    graph.edges.forEach(function (e, i) {
      if (g.hasNode(e.from) && g.hasNode(e.to) && e.from !== e.to) g.setEdge(e.from, e.to, {}, String(i));
    });
    dagre.layout(g);
    var boxes = graph.nodes.map(function (n) {
      var p = g.node(n.id);
      var s = sizes[n.id].s;
      var x = p.x - s.w / 2;
      var y = p.y - s.h / 2;
      return { node: n, glyph: sizes[n.id].glyph, x: x, y: y, w: s.w, h: s.h, art: { x: x + s.art.x, y: y + s.art.y, w: s.art.w, h: s.art.h }, caption: s.caption, lines: s.lines };
    });
    var byId = {};
    boxes.forEach(function (b) { byId[b.node.id] = b; });
    var right = Math.max.apply(null, boxes.map(function (b) { return b.x + b.w; }).concat([0]));
    var bottom = Math.max.apply(null, boxes.map(function (b) { return b.y + b.h; }).concat([0]));
    var detours = 0;
    var edges = [];
    graph.edges.forEach(function (e, i) {
      var a = byId[e.from];
      var b = byId[e.to];
      if (!a || !b || e.from === e.to) return;
      var s = tb ? [a.art.x + a.art.w / 2, a.art.y + a.art.h] : [a.art.x + a.art.w, a.art.y + a.art.h / 2];
      var t = tb ? [b.art.x + b.art.w / 2, b.art.y] : [b.art.x, b.art.y + b.art.h / 2];
      var path;
      if (!tb && t[0] - s[0] >= 16) path = 'M' + s[0] + ' ' + s[1] + ' H' + (s[0] + t[0]) / 2 + ' V' + t[1] + ' H' + t[0];
      else if (tb && t[1] - s[1] >= 16) path = 'M' + s[0] + ' ' + s[1] + ' V' + (s[1] + t[1]) / 2 + ' H' + t[0] + ' V' + t[1];
      else {
        var lane = (tb ? right : bottom) + 14 + 10 * detours++;
        path = tb
          ? 'M' + s[0] + ' ' + s[1] + ' V' + (s[1] + 12) + ' H' + lane + ' V' + (t[1] - 12) + ' H' + t[0] + ' V' + t[1]
          : 'M' + s[0] + ' ' + s[1] + ' H' + (s[0] + 12) + ' V' + lane + ' H' + (t[0] - 12) + ' V' + t[1] + ' H' + t[0];
      }
      edges.push({ index: i, from: e.from, to: e.to, type: e.type, path: path, start: s, end: t });
    });
    var gg = g.graph();
    return {
      boxes: boxes, edges: edges, tb: tb,
      width: Math.ceil(Math.max(right, gg.width || 0) + 16 + (tb ? 10 * detours : 0)),
      height: Math.ceil(Math.max(bottom, gg.height || 0) + 16 + (tb ? 0 : 10 * detours)),
    };
  }

  /* ---------- Schematic (SVG) ---------- */

  function drawGlyph(svg, b, tb) {
    var a = b.art;
    var g = el('svg:g', { stroke: C.ink, fill: 'none', 'stroke-width': 1.7, 'stroke-linecap': 'round', 'stroke-linejoin': 'round' }, svg);
    var cx = a.x + a.w / 2;
    function label(x, y, anchor) {
      var t = el('svg:text', { x: x, y: y, 'text-anchor': anchor, fill: C.ink, stroke: 'none', 'font-size': 12, 'font-weight': 500 }, g);
      b.lines.forEach(function (line, i) { text(el('svg:tspan', { x: x, dy: i ? 15 : 0 }, t), line); });
      if (b.node.voltage) text(el('svg:text', { x: x, y: y + b.lines.length * 15, 'text-anchor': anchor, fill: C.muted, stroke: 'none', 'font-size': 11, 'font-family': 'monospace' }, g), b.node.voltage);
    }
    var k = b.glyph.kind;
    if (k === 'part') {
      el('svg:rect', { x: a.x, y: a.y, width: a.w, height: a.h, fill: 'transparent', stroke: 'none' }, g);
      var tr = tb ? 'translate(' + (a.x + a.w) + ' ' + a.y + ') rotate(90) scale(1.25)' : 'translate(' + a.x + ' ' + a.y + ') scale(1.25)';
      el('svg:path', { d: 'M0 20h4M60 20h4 ' + (SYMBOLS[b.glyph.symbol] || SYMBOLS.OTHER), transform: tr }, g);
      if (b.caption === 'below') label(cx, a.y + a.h + 15, 'middle');
      else label(a.x + a.w + 8, b.y + Math.max(12, (b.h - (b.lines.length * 15 + (b.node.voltage ? 14 : 0))) / 2 + 11), 'start');
    } else if (k === 'connector') {
      el('svg:rect', { x: a.x + 4, y: a.y + 2, width: 22, height: a.h - 4, rx: 3, fill: C.surface }, g);
      [0.2, 0.4, 0.6, 0.8].forEach(function (p) {
        el('svg:circle', { cx: a.x + 15, cy: a.y + a.h * p, r: 3 }, g);
        el('svg:path', { d: 'M' + (a.x + 18) + ' ' + (a.y + a.h * p) + ' H' + (a.x + a.w) }, g);
      });
      if (b.caption === 'below') label(cx, a.y + a.h + 15, 'middle');
      else label(a.x + a.w + 8, b.y + 14, 'start');
    } else if (k === 'rail' || k === 'signal') {
      var x0 = a.x, x1 = a.x + a.w, y0 = a.y, h = a.h;
      var pts = k === 'rail'
        ? [[x0, y0 + h / 2], [x0 + 10, y0], [x1 - 10, y0], [x1, y0 + h / 2], [x1 - 10, y0 + h], [x0 + 10, y0 + h]]
        : [[x0, y0], [x1 - 12, y0], [x1, y0 + h / 2], [x1 - 12, y0 + h], [x0, y0 + h]];
      el('svg:polygon', { points: pts.map(function (p) { return p.join(','); }).join(' '), fill: k === 'rail' ? C.warnSoft : C.infoSoft }, g);
      if (k === 'rail') el('svg:path', { d: 'M2 -6 L-3 1 H0.5 L-1 7 L4 -1 H0.5 Z', transform: 'translate(' + (x0 + 18) + ' ' + (y0 + h / 2) + ')', fill: C.warn, stroke: 'none' }, g);
      text(el('svg:text', { x: k === 'rail' ? x0 + 28 : x0 + 10, y: y0 + h / 2 + 4, fill: C.ink, stroke: 'none', 'font-size': 12, 'font-weight': 600, 'font-family': 'monospace' }, g), b.lines[0] || '');
      if (b.node.voltage) text(el('svg:text', { x: cx, y: y0 + h + 12, 'text-anchor': 'middle', fill: C.muted, stroke: 'none', 'font-size': 11, 'font-family': 'monospace' }, g), b.node.voltage);
    } else if (k === 'ic') {
      var body = { x: a.x + 8, y: a.y, w: a.w - 16, h: a.h };
      var pins = Math.max(2, Math.min(5, Math.floor(a.h / 14)));
      for (var i = 1; i <= pins; i++) {
        var py = body.y + (i * body.h) / (pins + 1);
        el('svg:path', { d: 'M' + a.x + ' ' + py + ' H' + body.x + ' M' + (body.x + body.w) + ' ' + py + ' H' + (a.x + a.w) }, g);
      }
      el('svg:rect', { x: body.x, y: body.y, width: body.w, height: body.h, rx: 4, fill: C.surface }, g);
      el('svg:path', { d: 'M' + (body.x + 10) + ' ' + body.y + ' a5 5 0 0 0 10 0' }, g);
      label(cx, body.y + 22, 'middle');
    } else {
      el('svg:rect', { x: a.x, y: a.y, width: a.w, height: a.h, rx: 10, fill: C.surface2, 'stroke-dasharray': '6 4', 'stroke-width': 1.3 }, g);
      label(cx, a.y + a.h / 2 - ((b.lines.length - 1) * 15 + (b.node.voltage ? 14 : 0)) / 2 + 4, 'middle');
    }
    return g;
  }

  function schematic(root, graph, onPick) {
    var L = layout(graph);
    var box = el('div', { class: 'schem' }, root);
    // role group (not img): an img hides the tappable pieces from TalkBack.
    var svg = el('svg:svg', { viewBox: '0 0 ' + L.width + ' ' + L.height, width: L.width, height: L.height, role: 'group', 'aria-label': T.schematic }, box);
    var wires = el('svg:g', {}, svg);
    var starts = {};
    L.edges.forEach(function (e) {
      var w = WIRE[e.type] || ['muted', null, 1.5];
      el('svg:path', { d: e.path, fill: 'none', stroke: C[w[0]], 'stroke-width': w[2], 'stroke-dasharray': w[1], 'stroke-linejoin': 'round' }, wires);
      el('svg:circle', { cx: e.end[0], cy: e.end[1], r: 2.2, fill: C[w[0]] }, wires);
      var key = e.start.join(',');
      starts[key] = (starts[key] || 0) + 1;
    });
    Object.keys(starts).forEach(function (k) {
      if (starts[k] > 1) el('svg:circle', { cx: k.split(',')[0], cy: k.split(',')[1], r: 3.4, fill: C.ink }, wires);
    });
    var selected = null;
    L.boxes.forEach(function (b) {
      var g = drawGlyph(svg, b, L.tb);
      g.setAttribute('role', 'button');
      g.setAttribute('aria-label', b.node.label);
      g.setAttribute('tabindex', '0');
      var ring = el('svg:rect', { x: b.art.x - 6, y: b.art.y - 6, width: b.art.w + 12, height: b.art.h + 12, rx: 10, fill: 'none', stroke: 'none', 'stroke-width': 2 }, g);
      g.addEventListener('click', function () {
        if (selected) selected.setAttribute('stroke', 'none');
        ring.setAttribute('stroke', C.accent);
        selected = ring;
        onPick(b.node);
      });
    });
    // Legend: what each wire colour carries.
    var types = [];
    L.edges.forEach(function (e) { if (types.indexOf(e.type) < 0) types.push(e.type); });
    if (types.length > 1) {
      var legend = el('div', { class: 'legend' }, root);
      types.forEach(function (t) {
        var w = WIRE[t] || ['muted', null, 1.5];
        var item = el('span', {}, legend);
        var s = el('svg:svg', { width: 22, height: 8 }, item);
        el('svg:path', { d: 'M1 4H21', stroke: C[w[0]], 'stroke-width': w[2] + 0.4, 'stroke-dasharray': w[1] }, s);
        item.appendChild(document.createTextNode(' ' + (T.wire[t] || t)));
      });
    }
    return L;
  }

  /* ---------- 3D ---------- */

  /* Geometries are shared by every built part with the same shape (bounded: the catalog is fixed). */
  var GEOS = {};
  function geometry(s) {
    var key = JSON.stringify([s.kind, s.size, s.r, s.r2, s.h, s.tube, s.axis]);
    return GEOS[key] || (GEOS[key] = newGeometry(s));
  }
  function newGeometry(s) {
    var g;
    if (s.kind === 'box') return new THREE.BoxGeometry(s.size[0], s.size[1], s.size[2]);
    if (s.kind === 'cylinder') {
      g = new THREE.CylinderGeometry(s.r2 == null ? s.r : s.r2, s.r, s.h, 24);
      if (s.axis === 'x') g.rotateZ(Math.PI / 2);
      if (s.axis === 'z') g.rotateX(Math.PI / 2);
      return g;
    }
    if (s.kind === 'sphere') return new THREE.SphereGeometry(s.r, 12, 8);
    g = new THREE.TorusGeometry(s.r, s.tube, 10, 32);
    if (s.axis === 'y') g.rotateX(Math.PI / 2);
    if (s.axis === 'x') g.rotateY(Math.PI / 2);
    return g;
  }
  function material(id) {
    var m = PARTS.materials[id] || { color: '#888888', metalness: 0.2, roughness: 0.6, opacity: 1 };
    var mat = new THREE.MeshStandardMaterial({ color: m.color, metalness: m.metalness, roughness: m.roughness, transparent: m.opacity < 1, opacity: m.opacity });
    mat.userData.base = m.opacity;
    return mat;
  }
  function marking(label, width) {
    var c = document.createElement('canvas');
    c.width = 512; c.height = 128;
    var ctx = c.getContext('2d');
    if (!ctx) return null;
    ctx.fillStyle = '#d7dadf';
    ctx.font = '600 64px monospace';
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.fillText(label.length > 12 ? label.slice(0, 11) + '…' : label, 256, 64, 490);
    var tex = new THREE.CanvasTexture(c);
    tex.colorSpace = THREE.SRGBColorSpace;
    var mesh = new THREE.Mesh(new THREE.PlaneGeometry(width, width / 4), new THREE.MeshBasicMaterial({ map: tex, transparent: true, depthWrite: false }));
    mesh.rotation.x = -Math.PI / 2;
    return mesh;
  }
  function buildPart(pkg, label) {
    var recipe = PARTS.packages[pkg];
    var root = new THREE.Group();
    recipe.parts.forEach(function (p) {
      var group = new THREE.Group();
      group.userData = { partId: p.id, inner: p.inner, explode: new THREE.Vector3(p.explode[0], p.explode[1], p.explode[2]) };
      var mats = {};
      p.shapes.forEach(function (s) {
        var mat = mats[s.material] || (mats[s.material] = material(s.material));
        var geo = geometry(s);
        var n = s.repeat ? s.repeat.count : 1;
        var step = s.repeat ? s.repeat.step : [0, 0, 0];
        // Repeated shapes (pins, pads, balls) are one instanced draw call.
        var mesh = n > 1 ? new THREE.InstancedMesh(geo, mat, n) : new THREE.Mesh(geo, mat);
        if (n > 1) {
          var m4 = new THREE.Matrix4();
          for (var i = 0; i < n; i++) mesh.setMatrixAt(i, m4.makeTranslation(s.at[0] + step[0] * i, s.at[1] + step[1] * i, s.at[2] + step[2] * i));
          mesh.computeBoundingSphere();
        } else mesh.position.set(s.at[0], s.at[1], s.at[2]);
        mesh.userData = { partId: p.id };
        group.add(mesh);
      });
      root.add(group);
    });
    if (recipe.marking && label) {
      var mark = marking(label, recipe.marking.width);
      var body = root.children.filter(function (c) { return !c.userData.inner; })[0];
      if (mark && body) {
        mark.position.set(recipe.marking.at[0], recipe.marking.at[1] + 0.01, recipe.marking.at[2]);
        body.add(mark);
      }
    }
    return root;
  }
  function applyView(root, v) {
    root.children.forEach(function (child) {
      var d = child.userData;
      child.position.copy(d.explode).multiplyScalar(v.explode);
      child.traverse(function (o) {
        if (!o.isMesh || !o.material.isMeshStandardMaterial) return;
        var m = o.material;
        var see = v.xray && !d.inner;
        m.transparent = see || m.userData.base < 1;
        m.opacity = see ? Math.min(m.userData.base, 0.18) : m.userData.base;
        m.depthWrite = !see;
        var lit = v.highlight === d.partId;
        m.emissive.set(lit ? C.accent : '#000000');
        m.emissiveIntensity = lit ? 0.55 : 0;
      });
    });
  }

  function stage(root) {
    var wrap = el('div', { class: 'stage' }, root);
    var canvas = el('canvas', { class: 'gl' }, wrap);
    // The app passes its height in CSS px (vh is unreliable in WebViews): 3D gets most of it.
    if (H > 500) canvas.style.height = Math.round(H * 0.62) + 'px';
    var renderer;
    try {
      renderer = new THREE.WebGLRenderer({ canvas: canvas, antialias: true });
    } catch (e) {
      root.removeChild(wrap);
      text(el('p', { class: 'note' }, root), T.noWebgl);
      return null;
    }
    renderer.setPixelRatio(Math.min(2, window.devicePixelRatio || 1));
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    var scene = new THREE.Scene();
    scene.background = new THREE.Color(C.surface2);
    scene.add(new THREE.HemisphereLight('#ffffff', '#3a4a44', 1.2));
    var sun = new THREE.DirectionalLight('#ffffff', 2.2);
    sun.position.set(30, 60, 40);
    scene.add(sun);
    var back = new THREE.DirectionalLight('#ffffff', 0.7);
    back.position.set(-40, 25, -30);
    scene.add(back);
    var camera = new THREE.PerspectiveCamera(40, 1, 0.1, 5000);
    var controls = new THREE.OrbitControls(camera, canvas);
    controls.enableDamping = false;
    var s = {
      scene: scene, camera: camera, controls: controls, renderer: renderer, canvas: canvas, wrap: wrap, after: null,
      render: function () {
        var w = canvas.clientWidth, h = canvas.clientHeight;
        if (canvas.width !== Math.floor(w * renderer.getPixelRatio()) || canvas.height !== Math.floor(h * renderer.getPixelRatio())) {
          renderer.setSize(w, h, false);
          camera.aspect = w / h;
          camera.updateProjectionMatrix();
        }
        renderer.render(scene, camera);
        if (s.after) s.after();
      },
    };
    // Render only when something changes (battery).
    controls.addEventListener('change', s.render);
    window.addEventListener('resize', s.render);
    return s;
  }
  /* Frame a w × d area at `angle` above the ground, whatever the canvas aspect. */
  function fit(s, w, d, h, angle) {
    var cw = s.canvas.clientWidth || 1, ch = s.canvas.clientHeight || 1;
    var v = (40 * Math.PI) / 180;
    var hv = 2 * Math.atan(Math.tan(v / 2) * (cw / ch));
    var dist = Math.max(Math.max(d, h) / 2 / Math.tan(v / 2), w / 2 / Math.tan(hv / 2)) * 1.25;
    s.camera.position.set(0, Math.sin(angle) * dist, Math.cos(angle) * dist);
    s.controls.target.set(0, h / 3, 0);
    s.controls.maxDistance = dist * 3;
    s.controls.update();
    s.render();
  }
  /* Screen point → point on the ground (y = 0) in `space`'s local coordinates. */
  function ground(s, space, clientX, clientY) {
    var r = s.canvas.getBoundingClientRect();
    var ray = new THREE.Raycaster();
    ray.setFromCamera(new THREE.Vector2(((clientX - r.left) / r.width) * 2 - 1, -((clientY - r.top) / r.height) * 2 + 1), s.camera);
    var hit = ray.ray.intersectPlane(new THREE.Plane(new THREE.Vector3(0, 1, 0), 0), new THREE.Vector3());
    return hit ? space.worldToLocal(hit) : null;
  }
  function picker(s, objects, onPick) {
    var ray = new THREE.Raycaster();
    var down = null;
    s.canvas.addEventListener('pointerdown', function (e) { down = [e.clientX, e.clientY]; });
    s.canvas.addEventListener('pointerup', function (e) {
      if (!down || Math.hypot(e.clientX - down[0], e.clientY - down[1]) > 8) return; // a drag, not a tap
      var r = s.canvas.getBoundingClientRect();
      ray.setFromCamera(new THREE.Vector2(((e.clientX - r.left) / r.width) * 2 - 1, -((e.clientY - r.top) / r.height) * 2 + 1), s.camera);
      var hit = ray.intersectObjects(objects, true)[0];
      onPick(hit ? hit.object : null);
    });
  }

  /* One package: rotate, explode, X-ray, tap a part to learn what it is. */
  function partView(root, pkg, label) {
    var recipe = PARTS.packages[pkg];
    text(el('h2', {}, root), local(recipe.name));
    text(el('p', { class: 'muted mono' }, root), recipe.size);
    var s = stage(root);
    if (!s) return;
    var part = buildPart(pkg, label);
    s.scene.add(part);
    var view = { explode: 0, xray: false, highlight: null };
    var about = el('p', { class: 'about' }, null);
    function show(id) {
      view.highlight = id;
      if (id) {
        var p = recipe.parts.filter(function (x) { return x.id === id; })[0];
        if (p.inner && view.explode < 0.5) { view.explode = 0.8; slider.value = 80; }
        about.textContent = '';
        text(el('strong', {}, about), local(p.name));
        about.appendChild(document.createTextNode(' — ' + local(p.about)));
      } else text(about, T.pickHint);
      chips.forEach(function (c) { c.setAttribute('aria-pressed', String(c.dataset.id === id)); });
      applyView(part, view);
      s.render();
    }
    var bar = el('div', { class: 'bar' }, root);
    text(el('label', { for: 'ex' }, bar), T.explode);
    var slider = el('input', { id: 'ex', type: 'range', min: 0, max: 100, value: 0 }, bar);
    slider.addEventListener('input', function () { view.explode = slider.value / 100; applyView(part, view); s.render(); });
    var xr = text(el('button', { type: 'button', 'aria-pressed': 'false' }, bar), T.xray);
    xr.addEventListener('click', function () { view.xray = !view.xray; xr.setAttribute('aria-pressed', String(view.xray)); applyView(part, view); s.render(); });
    var list = el('div', { class: 'chips' }, root);
    var chips = recipe.parts.map(function (p) {
      var c = text(el('button', { type: 'button', 'data-id': p.id, 'aria-pressed': 'false' }, list), local(p.name) + (p.inner ? ' · ' + T.inside : ''));
      c.addEventListener('click', function () { show(view.highlight === p.id ? null : p.id); });
      return c;
    });
    root.appendChild(about);
    picker(s, [part], function (o) { show(o ? o.userData.partId : null); });
    // Exploded-view callouts: a tag per visible part at the left or right edge, leader line to it.
    var svg = el('svg:svg', { class: 'ov', 'aria-hidden': 'true' }, s.wrap);
    var calls = recipe.parts.map(function (p) {
      var line = el('svg:polyline', { fill: 'none', 'stroke-width': 1.25 }, svg);
      var dot = el('svg:circle', { r: 3 }, svg);
      var tag = text(el('button', { type: 'button', class: 'tag call', tabindex: '-1' }, s.wrap), local(p.name));
      tag.addEventListener('click', function () { show(p.id); });
      return { p: p, line: line, dot: dot, tag: tag };
    });
    var box = new THREE.Box3(), c = new THREE.Vector3();
    s.after = function () {
      var w = s.canvas.clientWidth, h = s.canvas.clientHeight;
      var shown = [];
      calls.forEach(function (k) {
        var on = !k.p.inner || view.explode >= 0.5 || view.xray;
        [k.line, k.dot, k.tag].forEach(function (e) { e.style.display = on ? '' : 'none'; });
        if (!on) return;
        var g = part.children.filter(function (x) { return x.userData.partId === k.p.id; })[0];
        box.setFromObject(g).getCenter(c).project(s.camera);
        k.x = ((c.x + 1) / 2) * w;
        k.y = ((1 - c.y) / 2) * h;
        var lit = view.highlight === k.p.id ? C.accent : C.muted;
        k.line.setAttribute('stroke', lit);
        k.dot.setAttribute('fill', lit);
        k.tag.setAttribute('aria-pressed', String(view.highlight === k.p.id));
        shown.push(k);
      });
      [true, false].forEach(function (left) {
        var next = 8;
        shown.filter(function (k) { return k.x < w / 2 === left; }).sort(function (a, b) { return a.y - b.y; }).forEach(function (k) {
          var y = Math.max(next, Math.min(k.y - 9, h - 26));
          next = y + 24;
          var tw = k.tag.offsetWidth, x = left ? 6 : w - 6 - tw;
          k.tag.style.transform = 'translate(' + x + 'px,' + y + 'px)';
          var ex = left ? x + tw : x, ey = y + k.tag.offsetHeight / 2, knee = left ? ex + 12 : ex - 12;
          k.line.setAttribute('points', ex + ',' + ey + ' ' + knee + ',' + ey + ' ' + k.x + ',' + k.y);
          k.dot.setAttribute('cx', k.x);
          k.dot.setAttribute('cy', k.y);
        });
      });
    };
    var b = recipe.bounds;
    applyView(part, view);
    show(null);
    fit(s, b[0] * 1.6, b[2] * 1.6, b[1] * 1.6, 0.6);
  }

  /* The whole circuit as packages on a PCB, with copper traces along the schematic's links. */
  function boardView(root, graph, onPick) {
    var L = layout(graph);
    var s = stage(root);
    if (!s) return;
    var MM = 0.16, BORDER = 8;
    var bw = L.width * MM + 2 * BORDER, bd = L.height * MM + 2 * BORDER;
    // Long side of the board along the long side of the screen (portrait phone, landscape tablet).
    var portrait = s.canvas.clientHeight > s.canvas.clientWidth;
    var turned = portrait ? bw > bd * 1.15 : bd > bw * 1.15;
    var world = new THREE.Group();
    s.scene.add(world);
    var pcb = new THREE.Mesh(new THREE.BoxGeometry(bw, 1.6, bd), new THREE.MeshStandardMaterial({ color: '#1f5f3a', roughness: 0.55 }));
    pcb.position.y = -0.8;
    world.add(pcb);
    var parts = {};
    var labels = el('div', { class: 'labels' }, s.wrap);
    var pickables = [];
    L.boxes.forEach(function (b) {
      var pkg = packageOf(b.node);
      var r = PARTS.packages[pkg];
      var scale = Math.min(4, Math.max(1, 7 / Math.max(r.bounds[0], r.bounds[2])));
      var x = (b.art.x + b.art.w / 2) * MM - L.width * MM * 0.5;
      var z = (b.art.y + b.art.h / 2) * MM - L.height * MM * 0.5;
      var obj = buildPart(pkg, b.node.label);
      obj.scale.setScalar(scale);
      obj.traverse(function (o) { o.userData.node = b.node; });
      world.add(obj);
      pickables.push(obj);
      var tag = text(el('button', { type: 'button', class: 'tag' }, labels), b.node.label);
      parts[b.node.id] = { node: b.node, obj: obj, recipe: r, scale: scale, home: [x, z], x: x, z: z, rot: 0, tag: tag };
      tag.addEventListener('click', function () { if (!dragged) select(b.node.id); });
      // Drag a part by its label (small parts are hard to grab).
      tag.addEventListener('pointerdown', function (e) { startDrag(b.node.id, e); });
    });
    var selected = null, dragged = false, moves = 0;
    var tools = el('div', { class: 'tools' }, s.wrap);
    var turnBtn = text(el('button', { type: 'button' }, tools), T.rotate);
    var resetBtn = text(el('button', { type: 'button' }, tools), T.resetPieces);
    function syncTools() {
      turnBtn.style.display = selected ? '' : 'none';
      resetBtn.style.display = moves ? '' : 'none';
    }
    turnBtn.addEventListener('click', function () { var p = parts[selected]; if (p) { p.rot = (p.rot + 1) % 4; moves++; place(); } });
    resetBtn.addEventListener('click', function () {
      Object.keys(parts).forEach(function (id) { var p = parts[id]; p.x = p.home[0]; p.z = p.home[1]; p.rot = 0; });
      moves = 0;
      place();
    });
    function select(id) { selected = id; syncTools(); onPick(parts[id].node); }

    /* Pads in board mm for a part where it is now (turned by quarter turns like rotation.y). */
    function pads(p) {
      var a = (p.rot * Math.PI) / 2, cs = Math.round(Math.cos(a)), sn = Math.round(Math.sin(a));
      return p.recipe.pads.map(function (q) {
        var px = q[0] * p.scale, pz = q[1] * p.scale;
        return [p.x + px * cs + pz * sn, p.z - px * sn + pz * cs];
      });
    }
    function nearest(list, to) {
      return list.reduce(function (best, p) { return (p[0] - to[0]) ** 2 + (p[1] - to[1]) ** 2 < (best[0] - to[0]) ** 2 + (best[1] - to[1]) ** 2 ? p : best; });
    }
    // Copper: one unit box scaled per run, one material per wire type (no per-move allocation).
    var unit = new THREE.BoxGeometry(1, 1, 1);
    var copper = {};
    function copperFor(type) {
      var color = type === 'SIGNAL' || type === 'ENABLES' ? C.info : C.warn;
      return copper[type] || (copper[type] = new THREE.MeshStandardMaterial({ color: '#c47a35', metalness: 0.7, roughness: 0.35, emissive: color, emissiveIntensity: 0.15 }));
    }
    var traces = new THREE.Group();
    world.add(traces);
    function place() {
      Object.keys(parts).forEach(function (id) {
        var p = parts[id];
        p.obj.position.set(p.x, 0, p.z);
        p.obj.rotation.y = (p.rot * Math.PI) / 2;
      });
      while (traces.children.length) traces.remove(traces.children[0]);
      L.edges.forEach(function (e) {
        var a = parts[e.from], b = parts[e.to];
        if (!a || !b) return;
        var p0 = nearest(pads(a), [b.x, b.z]), p1 = nearest(pads(b), [a.x, a.z]);
        var pts = L.tb ? [p0, [p0[0], (p0[1] + p1[1]) / 2], [p1[0], (p0[1] + p1[1]) / 2], p1] : [p0, [(p0[0] + p1[0]) / 2, p0[1]], [(p0[0] + p1[0]) / 2, p1[1]], p1];
        var width = e.type === 'POWERS' ? 1.4 : 0.6;
        for (var i = 1; i < pts.length; i++) {
          var dx = pts[i][0] - pts[i - 1][0], dz = pts[i][1] - pts[i - 1][1];
          var len = Math.hypot(dx, dz);
          if (len < 1e-3) continue;
          var seg = new THREE.Mesh(unit, copperFor(e.type));
          seg.scale.set(Math.abs(dx) > 1e-3 ? len + width : width, 0.08, Math.abs(dz) > 1e-3 ? len + width : width);
          seg.position.set((pts[i][0] + pts[i - 1][0]) / 2, 0.04, (pts[i][1] + pts[i - 1][1]) / 2);
          traces.add(seg);
        }
      });
      syncTools();
      s.render();
    }

    /* Dragging a part (by its body or label) moves it over the board; orbit pauses meanwhile. */
    var drag = null;
    function startDrag(id, e) {
      var at = ground(s, world, e.clientX, e.clientY);
      if (!at) return;
      drag = { id: id, dx: parts[id].x - at.x, dz: parts[id].z - at.z, x0: e.clientX, y0: e.clientY, onCanvas: e.target === s.canvas };
      dragged = false;
      s.controls.enabled = false;
    }
    var ray = new THREE.Raycaster();
    // Capture phase on the wrapper: runs before OrbitControls' own pointerdown on the canvas.
    s.wrap.addEventListener('pointerdown', function (e) {
      if (e.target !== s.canvas) return;
      var r = s.canvas.getBoundingClientRect();
      ray.setFromCamera(new THREE.Vector2(((e.clientX - r.left) / r.width) * 2 - 1, -((e.clientY - r.top) / r.height) * 2 + 1), s.camera);
      var hit = ray.intersectObjects(pickables, true)[0];
      if (hit && hit.object.userData.node) startDrag(hit.object.userData.node.id, e);
    }, true);
    window.addEventListener('pointermove', function (e) {
      if (!drag) return;
      if (!dragged && Math.hypot(e.clientX - drag.x0, e.clientY - drag.y0) < 6) return;
      dragged = true;
      var at = ground(s, world, e.clientX, e.clientY);
      if (!at) return;
      var p = parts[drag.id];
      p.x = Math.max(-bw / 2 + 3, Math.min(bw / 2 - 3, at.x + drag.dx));
      p.z = Math.max(-bd / 2 + 3, Math.min(bd / 2 - 3, at.z + drag.dz));
      moves++;
      place();
    });
    window.addEventListener('pointerup', function () {
      if (!drag) return;
      // A tap on a part's body selects it (a tap on its label is handled by the click).
      if (dragged || drag.onCanvas) select(drag.id);
      drag = null;
      s.controls.enabled = true;
      // The tap that ends a drag is not a click on the label.
      setTimeout(function () { dragged = false; }, 0);
    });
    place();
    if (turned) world.rotation.y = Math.PI / 2;
    // Labels float over their parts (HTML, crisp and tappable); a label that would cover one
    // already placed (nearer first) is lifted above it.
    var v = new THREE.Vector3();
    s.after = function () {
      world.updateMatrixWorld();
      var w = s.canvas.clientWidth, h = s.canvas.clientHeight;
      var placed = [];
      Object.keys(parts).map(function (id) {
        var p = parts[id];
        v.set(p.x, p.recipe.bounds[1] * p.scale + 1.5, p.z).applyMatrix4(world.matrixWorld).project(s.camera);
        return { p: p, x: ((v.x + 1) / 2) * w, y: ((1 - v.y) / 2) * h, depth: v.z };
      }).sort(function (a, b) { return a.depth - b.depth; }).forEach(function (it) {
        var el2 = it.p.tag, tw = el2.offsetWidth, th = el2.offsetHeight, y = it.y;
        for (var tries = 0; tries < 6; tries++) {
          var clash = placed.filter(function (q) { return Math.abs(q.x - it.x) < (q.w + tw) / 2 + 2 && Math.abs(q.y - y) < th + 2; })[0];
          if (!clash) break;
          y = clash.y - th - 3;
        }
        placed.push({ x: it.x, y: y, w: tw });
        el2.style.transform = 'translate(-50%,-100%) translate(' + it.x + 'px,' + y + 'px)';
        el2.style.display = it.depth < 1 ? '' : 'none';
        el2.setAttribute('aria-pressed', String(selected === it.p.node.id));
      });
    };
    s.controls.maxPolarAngle = Math.PI / 2.15;
    fit(s, turned ? bd : bw, turned ? bw : bd, 4, 0.95);
  }

  /* ---------- Page ---------- */

  function pieceCard(root, node, open3d) {
    var card = root.querySelector('.card') || el('div', { class: 'card' }, root);
    card.textContent = '';
    var pkg = packageOf(node);
    text(el('strong', {}, card), node.label);
    text(el('span', { class: 'muted' }, card), ' · ' + (T.type[node.type] || node.type) + (node.voltage ? ' · ' + node.voltage : ''));
    text(el('p', { class: 'muted' }, card), local(PARTS.packages[pkg].name));
    var btn = text(el('button', { type: 'button', class: 'primary' }, card), T.open3d);
    btn.addEventListener('click', function () { open3d(pkg, node.label); });
  }

  window.BusCircuit = {
    /** opts: { mode: 'circuit'|'preview'|'part', graph, pkg, label, colors, text, locale } */
    mount: function (opts) {
      C = opts.colors;
      T = opts.text;
      LOCALE = opts.locale;
      H = opts.height || 0;
      var root = document.getElementById('app');
      if (opts.mode === 'part') { partView(root, packageOf({ pkg: opts.pkg, symbol: opts.symbol, type: 'COMPONENT', label: opts.label }), opts.label); return; }
      if (opts.mode === 'preview') {
        // Inline card: the schematic scaled to fit, no controls (a tap opens the full viewer).
        root.className = 'fit';
        schematic(root, opts.graph, function () {});
        return;
      }
      var tabs = el('div', { class: 'tabs', role: 'group' }, root);
      var body = el('div', { class: 'body' }, root);
      var current = 'schematic';
      var back = null;
      function open3d(pkg, label) {
        body.textContent = '';
        back = text(el('button', { type: 'button', class: 'back' }, body), '← ' + T.back);
        back.addEventListener('click', function () { show(current); });
        partView(body, pkg, label);
      }
      function show(mode) {
        current = mode;
        body.textContent = '';
        buttons.forEach(function (b) { b.setAttribute('aria-pressed', String(b.dataset.mode === mode)); });
        var pick = function (node) { pieceCard(body, node, open3d); };
        if (mode === 'schematic') schematic(body, opts.graph, pick);
        else { boardView(body, opts.graph, pick); text(el('p', { class: 'note' }, body), T.boardHint); }
      }
      var buttons = ['schematic', 'board'].map(function (m) {
        var b = text(el('button', { type: 'button', 'data-mode': m }, tabs), T[m]);
        b.addEventListener('click', function () { show(m); });
        return b;
      });
      show(opts.start || 'schematic');
    },
  };
})();
