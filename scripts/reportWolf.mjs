// Draws the report screen's picture, a wolf in sheep's clothing among sheep, as paths in the
// absolute M/L/C/Z notation the app's artwork reader takes. Writes the app's ReportWolf.kt, and
// into native/build/screenshots/report-wolf wolf.svg, wolf-light.png and wolf-dark.png (rendered
// on the light and dark backgrounds) to look at.
import { mkdirSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
const require = createRequire('C:/Code/bible-by-heart/package.json');
const sharp = require('sharp');
const OUT = 'C:/Code/bible-by-heart/native/build/screenshots/report-wolf/';
mkdirSync(OUT, { recursive: true });

const W = 300, H = 254;
// The scene is drawn in coordinates 36 units lower than the canvas; every y is lifted by DY.
const DY = -36;
const f = (n) => +n.toFixed(1);
const shapes = [];
const LINE = '#000000';
const SW = 2.5;
const shift = (d) => { let i = 0; return d.replace(/-?\d+(\.\d+)?/g, (n) => (i++ % 2 ? String(+(+n + DY).toFixed(1)) : n)); };
const add = (d, fill, stroke = LINE, sw = SW) => shapes.push({ d: shift(d), fill, stroke, sw });

function ellipse(cx, cy, rx, ry) {
  const k = 0.5523;
  return `M${f(cx + rx)} ${f(cy)}C${f(cx + rx)} ${f(cy + ry * k)} ${f(cx + rx * k)} ${f(cy + ry)} ${f(cx)} ${f(cy + ry)}` +
    `C${f(cx - rx * k)} ${f(cy + ry)} ${f(cx - rx)} ${f(cy + ry * k)} ${f(cx - rx)} ${f(cy)}` +
    `C${f(cx - rx)} ${f(cy - ry * k)} ${f(cx - rx * k)} ${f(cy - ry)} ${f(cx)} ${f(cy - ry)}` +
    `C${f(cx + rx * k)} ${f(cy - ry)} ${f(cx + rx)} ${f(cy - ry * k)} ${f(cx + rx)} ${f(cy)}Z`;
}

/** A fluffy wool cloud: an ellipse whose edge is a ring of round bumps. */
function wool(cx, cy, rx, ry, n, puff = 1.32, start = 0) {
  const pt = (a, s) => [cx + rx * s * Math.cos(a), cy + ry * s * Math.sin(a)];
  const step = (2 * Math.PI) / n;
  let a0 = start;
  let [x, y] = pt(a0, 1);
  let d = `M${f(x)} ${f(y)}`;
  for (let i = 0; i < n; i++) {
    const a1 = a0 + step;
    const [c1x, c1y] = pt(a0 + step * 0.05, puff);
    const [c2x, c2y] = pt(a1 - step * 0.05, puff);
    const [ex, ey] = pt(a1, 1);
    d += `C${f(c1x)} ${f(c1y)} ${f(c2x)} ${f(c2y)} ${f(ex)} ${f(ey)}`;
    a0 = a1;
  }
  return d + 'Z';
}

const poly = (pts) => 'M' + pts.map(([x, y]) => `${f(x)} ${f(y)}`).join('L') + 'Z';

/** Moves every point of a path made by the helpers above: rotated by [deg] around (cx, cy). */
function rotate(d, cx, cy, deg) {
  const a = (deg * Math.PI) / 180, c = Math.cos(a), s = Math.sin(a);
  let i = 0, x = 0;
  return d.replace(/-?\d+(\.\d+)?/g, (n) => {
    if (i++ % 2 === 0) { x = +n; return '\u0000'; }
    const y = +n, dx = x - cx, dy = y - cy;
    return `${f(cx + dx * c - dy * s)} ${f(cy + dx * s + dy * c)}`;
  }).replace(/\u0000 /g, '');
}

const WOOL = '#FCF9F4';
const WOOL_SHADE = '#EDE4D6';
const FACE = '#4A3F37';
const FACE_LIGHT = '#6B5D51';
const HOOF = '#2E2621';
const WOLF = '#8F8A84';
const WOLF_DARK = '#6F6A64';
const WOLF_LIGHT = '#DAD4CA';
const PINK = '#F2A7A0';
const WHITE = '#FFFFFF';
const DETAIL = 1.6;

/** Wool with some volume: shaded at the bottom, lighter toward the top left, one outline. */
function woolly(cx, cy, rx, ry, n, puff, start) {
  add(wool(cx, cy, rx, ry, n, puff, start), WOOL_SHADE);
  add(wool(cx - rx * 0.1, cy - ry * 0.16, rx * 0.8, ry * 0.7, n, puff, start), WOOL, null);
}

/** A leaf shape from its stem at (bx, by) to its point at (tx, ty), [w] wide at the middle. */
function leaf(bx, by, tx, ty, w) {
  const dx = tx - bx, dy = ty - by, len = Math.hypot(dx, dy), nx = -dy / len * w, ny = dx / len * w;
  return `M${f(bx)} ${f(by)}C${f(bx + nx + dx * 0.2)} ${f(by + ny + dy * 0.2)} ${f(tx + nx * 0.7 - dx * 0.2)} ${f(ty + ny * 0.7 - dy * 0.2)} ${f(tx)} ${f(ty)}` +
    `C${f(tx - nx * 0.7 - dx * 0.2)} ${f(ty - ny * 0.7 - dy * 0.2)} ${f(bx - nx + dx * 0.2)} ${f(by - ny + dy * 0.2)} ${f(bx)} ${f(by)}Z`;
}

/** A leg's outline from the hip at [top] down to the ankle at [ankle]: a little wider at the knee. */
function limb(x, top, ankle, w) {
  const h = w / 2, k = top + (ankle - top) * 0.55, a = w * 0.38;
  return `M${f(x - h)} ${f(top)}C${f(x - h)} ${f(k - 6)} ${f(x - h - 0.9)} ${f(k - 2)} ${f(x - h - 0.7)} ${f(k)}` +
    `C${f(x - h - 0.5)} ${f(k + 3)} ${f(x - a)} ${f(ankle - 3)} ${f(x - a)} ${f(ankle)}L${f(x + a)} ${f(ankle)}` +
    `C${f(x + a)} ${f(ankle - 3)} ${f(x + h + 0.5)} ${f(k + 3)} ${f(x + h + 0.7)} ${f(k)}` +
    `C${f(x + h + 0.9)} ${f(k - 2)} ${f(x + h)} ${f(k - 6)} ${f(x + h)} ${f(top)}Z`;
}

/** A sheep's leg ending in a cloven hoof on the ground at [bottom]. */
function sheepLeg(x, top, bottom, w, color) {
  const hoof = w * 0.75, a = w * 0.38;
  add(limb(x, top, bottom - hoof, w), color);
  for (const side of [-1, 1]) {
    const inner = x + side * 0.5, outer = x + side * (a + 0.6);
    add(`M${f(inner)} ${f(bottom - hoof)}L${f(x + side * a)} ${f(bottom - hoof)}` +
      `C${f(outer)} ${f(bottom - hoof * 0.5)} ${f(outer + side * 0.4)} ${f(bottom - 0.6)} ${f(outer)} ${f(bottom)}` +
      `L${f(inner)} ${f(bottom)}Z`, HOOF, LINE, DETAIL);
  }
}

/** A wolf's leg ending in a paw with three toes, on the ground at [bottom]. */
function wolfLeg(x, top, bottom, w, color) {
  const pw = w * 0.62, ankle = bottom - 5;
  add(limb(x, top, ankle + 1, w), color);
  const t = pw / 3;
  add(`M${f(x - pw + 0.6)} ${f(ankle - 1)}C${f(x - pw - 0.8)} ${f(ankle + 1)} ${f(x - pw - 0.6)} ${f(bottom)} ${f(x - pw + 1.2)} ${f(bottom)}` +
    `C${f(x - t - 1)} ${f(bottom + 0.8)} ${f(x - t + 0.4)} ${f(bottom + 0.4)} ${f(x - t)} ${f(bottom - 0.6)}` +
    `C${f(x - t + 1)} ${f(bottom + 1)} ${f(x + t - 1)} ${f(bottom + 1)} ${f(x + t)} ${f(bottom - 0.6)}` +
    `C${f(x + t - 0.4)} ${f(bottom + 0.4)} ${f(x + t + 1)} ${f(bottom + 0.8)} ${f(x + pw - 1.2)} ${f(bottom)}` +
    `C${f(x + pw + 0.6)} ${f(bottom)} ${f(x + pw + 0.8)} ${f(ankle + 1)} ${f(x + pw - 0.6)} ${f(ankle - 1)}` +
    `C${f(x + pw * 0.4)} ${f(ankle - 2.4)} ${f(x - pw * 0.4)} ${f(ankle - 2.4)} ${f(x - pw + 0.6)} ${f(ankle - 1)}Z`, color);
  for (const tx of [x - t, x + t]) add(`M${f(tx)} ${f(bottom - 0.6)}L${f(tx)} ${f(bottom - 3.4)}`, null, LINE, 1.2);
}

/** A soft shadow on the ground under an animal standing at [ground]. */
function shadow(cx, ground, rx) {
  add(ellipse(cx, ground, rx, rx * 0.12), '#0000001A', null);
}

/**
 * A bushy tail along a curve from its root under the fleece to its tip, as one furry outline:
 * tufts along both edges lie toward the tip. The fur along its top is darker, its tip pale,
 * and a few strands run along it.
 */
function tail(p0, p1, p2, p3) {
  const at = (t) => {
    const u = 1 - t;
    return [0, 1].map((i) => u * u * u * p0[i] + 3 * u * u * t * p1[i] + 3 * u * t * t * p2[i] + t * t * t * p3[i]);
  };
  const normal = (t) => {
    const [ax, ay] = at(Math.max(0, t - 0.01)), [bx, by] = at(Math.min(1, t + 0.01));
    const len = Math.hypot(bx - ax, by - ay);
    return [-(by - ay) / len, (bx - ax) / len];
  };
  const width = (t) => (3 + 30 * t * (1 - t) ** 0.7) * (1 - t ** 8) + 0.4;
  const edge = (t, side, k = 1) => {
    const [cx, cy] = at(t), [nx, ny] = normal(t);
    return [cx + side * nx * width(t) * k, cy + side * ny * width(t) * k];
  };
  // One edge from t0 to t1 as curves, a tuft curling out toward the tip between every two
  // samples, tufts a little uneven. Each segment is [control, control, end].
  const edgeCurves = (t0, t1, side, k, n) => {
    const segs = [];
    const dt = (t1 - t0) / n;
    for (let i = 0; i < n; i++) {
      const t = t0 + dt * i, tuft = k * (1.16 + 0.07 * ((i * 5) % 3));
      segs.push([edge(t + dt * 0.35, side, k * 1.08), edge(t + dt * 0.62, side, tuft), edge(t + dt * 0.78, side, tuft)]);
      segs.push([edge(t + dt * 0.84, side, k * 1.02), edge(t + dt * 0.94, side, k * 0.98), edge(t + dt, side, k)]);
    }
    return segs;
  };
  const reversed = (start, segs) => {
    const ends = [start, ...segs.map((seg) => seg[2])];
    return segs.map((seg, i) => [seg[1], seg[0], ends[i]]).reverse();
  };
  const pt = ([x, y]) => `${f(x)} ${f(y)}`;
  const closed = (t0, t1, k, n) => {
    const top = edgeCurves(t0, t1, -1, k, n), bottom = edgeCurves(t0, t1, 1, k, n);
    const d = [...top, ...[[edge(t1, -1, k), edge(t1, 1, k), edge(t1, 1, k)]], ...reversed(edge(t0, 1, k), bottom)];
    return `M${pt(edge(t0, -1, k))}` + d.map(([a, b, c]) => `C${pt(a)} ${pt(b)} ${pt(c)}`).join('') + 'Z';
  };
  const whole = closed(0, 1, 1, 8);
  add(whole, WOLF, null);
  // the darker fur along the top
  const ridgeTop = edgeCurves(0.06, 0.76, -1, 1, 6);
  add(`M${pt(edge(0.06, -1))}` + ridgeTop.map(([a, b, c]) => `C${pt(a)} ${pt(b)} ${pt(c)}`).join('') +
    `L${pt(edge(0.76, -1, 0.15))}L${pt(edge(0.4, -1, 0.3))}L${pt(edge(0.06, -1, 0.2))}Z`, WOLF_DARK, null);
  // the pale tip
  add(closed(0.8, 1, 1, 2), WOLF_LIGHT, null);
  // strands of fur, curving along it
  for (const [t0, k] of [[0.16, 0.25], [0.3, -0.4], [0.44, 0.4], [0.56, -0.05], [0.68, 0.5], [0.84, -0.3]]) {
    const a = edge(t0, 1, k), b = edge(t0 + 0.05, 1, k * 0.8 + 0.1), c = edge(t0 + 0.1, 1, k * 0.6);
    add(`M${pt(a)}C${pt(a)} ${pt(b)} ${pt(c)}`, null, '#55504A', 1.1);
  }
  add(whole, null, LINE, SW);
}

/**
 * A sheep with its face at (hx, hy), its eyes turned toward [dir] (-1 left, 1 right) and the
 * lids half down: a judging look. Far legs are a little higher, as seen from slightly above.
 */
function sheep(bx, by, brx, bry, hx, hy, dir, s = 1) {
  const ground = by + bry + 18 * s;
  shadow(bx, ground - 1, brx * 1.2);
  for (const lx of [-0.42, 0.42]) sheepLeg(bx + brx * lx, by + bry * 0.4, ground - 4 * s, 6.5 * s, '#3A312B');
  for (const lx of [-0.62, 0.22]) sheepLeg(bx + brx * lx, by + bry * 0.4, ground, 7 * s, FACE);
  woolly(bx, by, brx, bry, 11, 1.3, 0.3);
  // ears hang down and out from under the tuft
  for (const side of [-1, 1]) {
    const bx0 = hx + side * 10 * s, by0 = hy - 9 * s, tx = hx + side * 27 * s, ty = hy - 1 * s;
    add(leaf(bx0, by0, tx, ty, 5 * s), FACE);
    add(`M${f(bx0 + side * 3 * s)} ${f(by0 + 0.6 * s)}C${f(bx0 + side * 8 * s)} ${f(by0 + 2.5 * s)} ${f(tx - side * 7 * s)} ${f(ty - 0.6 * s)} ${f(tx - side * 3 * s)} ${f(ty - 0.4 * s)}`, null, FACE_LIGHT, 1.4 * s);
  }
  // face, longer at the nose
  add(`M${f(hx)} ${f(hy - 20 * s)}C${f(hx + 16 * s)} ${f(hy - 20 * s)} ${f(hx + 15 * s)} ${f(hy + 6 * s)} ${f(hx + 10 * s)} ${f(hy + 16 * s)}` +
      `C${f(hx + 6 * s)} ${f(hy + 24 * s)} ${f(hx - 6 * s)} ${f(hy + 24 * s)} ${f(hx - 10 * s)} ${f(hy + 16 * s)}` +
      `C${f(hx - 15 * s)} ${f(hy + 6 * s)} ${f(hx - 16 * s)} ${f(hy - 20 * s)} ${f(hx)} ${f(hy - 20 * s)}Z`, FACE);
  add(ellipse(hx, hy + 14 * s, 8 * s, 5.5 * s), FACE_LIGHT, null);
  // nostrils and a flat, unimpressed mouth
  add(ellipse(hx - 2.6 * s, hy + 11.5 * s, 1.1 * s, 0.8 * s), HOOF, null);
  add(ellipse(hx + 2.6 * s, hy + 11.5 * s, 1.1 * s, 0.8 * s), HOOF, null);
  add(`M${f(hx - 3.5 * s)} ${f(hy + 16 * s)}L${f(hx + 3.5 * s)} ${f(hy + 16 * s)}`, null, HOOF, DETAIL * s);
  // tuft of wool on the head
  woolly(hx, hy - 19 * s, 13 * s, 7 * s, 6, 1.45, Math.PI);
  // eyes: the pupil turned toward dir, the upper lid flat across the middle
  for (const ex of [-6.5, 6.5]) {
    const cx = hx + ex * s, cy = hy - 1 * s;
    add(`M${f(cx - 5 * s)} ${f(cy)}C${f(cx - 5 * s)} ${f(cy + 7 * s)} ${f(cx + 5 * s)} ${f(cy + 7 * s)} ${f(cx + 5 * s)} ${f(cy)}Z`, WHITE, null);
    add(ellipse(cx + dir * 2.2 * s, cy + 2.2 * s, 2.4 * s, 2.4 * s), '#000000', null);
    add(`M${f(cx - 5.6 * s)} ${f(cy)}L${f(cx + 5.6 * s)} ${f(cy)}`, null, '#000000', DETAIL * s);
  }
}

// Each animal stands on its own shadow, darker than the background in light and in dark.
// Behind on the left, peering over at the wolf; its legs are hidden by the sheep in front.
sheep(78, 128, 40, 24, 106, 96, 1, 0.85);
// Left in front, looking right at the wolf.
sheep(58, 194, 44, 32, 90, 156, 1);
// Right in front, looking left at the wolf.
sheep(242, 196, 44, 32, 210, 158, -1);

// The wolf: gray legs under a borrowed fleece, a bushy tail giving him away, and his own head
// poking out, the fleece's hood slipping off it.
shadow(151, 260, 58);
for (const lx of [140, 162]) wolfLeg(lx, 210, 255, 10, WOLF_DARK);
for (const lx of [127, 175]) wolfLeg(lx, 210, 260, 11, WOLF);
tail([184, 214], [214, 228], [244, 214], [246, 178]);
woolly(151, 192, 46, 32, 12, 1.3, 0.1);
// ears: pointed, gray, inner pink
add(poly([[124, 112], [118, 74], [146, 98]]), WOLF);
add(poly([[127, 106], [123, 84], [139, 99]]), PINK, null);
add(poly([[176, 112], [182, 74], [154, 98]]), WOLF);
add(poly([[173, 106], [177, 84], [161, 99]]), PINK, null);
// head with fluffy cheeks
add(`M150 96C176 96 186 114 184 130L192 138L182 140L186 148L174 150C168 160 160 164 150 164C140 164 132 160 126 150L114 148L118 140L108 138L116 130C114 114 124 96 150 96Z`, WOLF);
// light muzzle and chin
add(`M150 128C164 128 170 138 168 147C166 156 158 162 150 162C142 162 134 156 132 147C130 138 136 128 150 128Z`, WOLF_LIGHT);
// the fleece's hood, slipped back and askew
woolly(147, 96, 22, 7, 7, 1.45, Math.PI);
// brows drawn together a little, heavy over the eyes
add(`M130 113C134 111.5 138 110.5 143 110`, null, LINE, 2.2);
add(`M170 113C166 111.5 162 110.5 157 110`, null, LINE, 2.2);
// narrow amber eyes under heavy lids, glancing sideways and down, away from everyone
for (const ex of [138, 162]) {
  const cy = 121;
  add(`M${ex - 6.5} ${cy}C${ex - 3} ${cy - 3} ${ex + 3} ${cy - 3.4} ${ex + 6.5} ${cy - 0.6}C${ex + 4} ${cy + 4} ${ex - 3} ${cy + 4.4} ${ex - 6.5} ${cy}Z`, WHITE, LINE, DETAIL);
  add(ellipse(ex + 2.6, cy + 1.1, 2.6, 2.4), '#C8922E', null);
  add(ellipse(ex + 3, cy + 1.3, 1.2, 1.2), '#000000', null);
  add(`M${ex - 6.8} ${cy - 0.2}C${ex - 3} ${cy - 3.4} ${ex + 3} ${cy - 3.8} ${ex + 6.8} ${cy - 0.8}`, null, LINE, 2.2);
}
// nose
add(`M150 140C145 140 142 136 143.5 134C145 132 155 132 156.5 134C158 136 155 140 150 140Z`, '#1E1915');
add(`M150 140L150 145`, null, LINE, DETAIL);
// the mouth shut tight, one fang showing
add(`M143 150C146 151.2 154 151.2 157 149.6`, null, LINE, 2);
add(`M152.2 150.9L153.4 154.2L154.6 150.7Z`, WHITE, LINE, 1.1);

const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${W} ${H}" width="${W * 3}" height="${H * 3}">` +
  shapes.map((s) => `<path d="${s.d}" fill="${s.fill ? s.fill : 'none'}"${s.stroke ? ` stroke="${s.stroke}" stroke-width="${s.sw}" stroke-linecap="round" stroke-linejoin="round"` : ''}/>`).join('') +
  '</svg>';
writeFileSync(OUT + 'wolf.svg', svg);

const argb = (c) => {
  const hex = c.slice(1);
  const rgb = hex.slice(0, 6), a = hex.length === 8 ? hex.slice(6) : 'FF';
  return `0x${(a + rgb).toUpperCase()}.toInt()`;
};
const kt = `package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Fill
import com.calmted.biblebyheart.ui.art.Artwork.Shape

/**
 * The report screen's picture: a wolf in sheep's clothing among sheep, caught and ashamed.
 * Written by scripts/reportWolf.mjs; change the drawing there.
 */
object ReportWolf {
    const val WIDTH = ${W}f
    const val HEIGHT = ${H}f

    val artwork = Artwork(
        WIDTH, HEIGHT,
        listOf(
${shapes.map((s) => `            Shape("${s.d}"${s.fill ? `, fill = Fill.Solid(${argb(s.fill)})` : ''}${s.stroke ? `, stroke = ${argb(s.stroke)}, strokeWidth = ${s.sw}f` : ''}),`).join('\n')}
        ),
    )
}
`;
writeFileSync('C:/Code/bible-by-heart/native/app/src/main/kotlin/com/calmted/biblebyheart/ui/art/ReportWolf.kt', kt);

for (const [name, bg] of [['wolf-light.png', '#FFFFFF'], ['wolf-dark.png', '#2A2622']]) {
  await sharp(Buffer.from(svg)).flatten({ background: bg }).png().toFile(OUT + name);
}
console.log(shapes.length, 'shapes');
