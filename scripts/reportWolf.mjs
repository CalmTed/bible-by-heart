// Draws the report screen's proposed picture, a wolf in sheep's clothing among sheep, as paths
// in the absolute M/L/C/Z notation the app's artwork reader takes. Writes into
// native/build/screenshots/report-wolf: wolf.svg, wolf-light.png and wolf-dark.png (rendered on
// the light and dark backgrounds) and ReportWolf.kt (the shapes for the app).
import { mkdirSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
const require = createRequire('C:/Code/bible-by-heart/package.json');
const sharp = require('sharp');
const OUT = 'C:/Code/bible-by-heart/native/build/screenshots/report-wolf/';
mkdirSync(OUT, { recursive: true });

const W = 300, H = 268;
// The scene is drawn in coordinates 22 units lower than the canvas; every y is lifted by DY.
const DY = -22;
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
const line = (pts) => 'M' + pts.map(([x, y]) => `${f(x)} ${f(y)}`).join('L');

const WOOL = '#FBF7F0';
const FACE = '#4A3F37';
const WOLF = '#8F8A84';
const WOLF_LIGHT = '#D8D2C8';
const PINK = '#F2A7A0';
const WHITE = '#FFFFFF';

// A rounded leg from (x, top) down to the ground, with a hoof or paw.
function leg(x, top, bottom, w, color, foot) {
  add(`M${f(x - w / 2)} ${f(top)}L${f(x - w / 2)} ${f(bottom - 2)}C${f(x - w / 2)} ${f(bottom + 2)} ${f(x + w / 2)} ${f(bottom + 2)} ${f(x + w / 2)} ${f(bottom - 2)}L${f(x + w / 2)} ${f(top)}Z`, color);
  if (foot) add(ellipse(x, bottom - 1, w / 2 + 1.5, 4), foot);
}

/**
 * A sheep with its face at (hx, hy), its eyes looking toward dir (-1 left, 1 right), the
 * eyelids half down: a judging look.
 */
function sheep(bx, by, brx, bry, hx, hy, dir, scale = 1) {
  const s = scale;
  for (const lx of [-0.55, -0.2, 0.2, 0.55]) leg(bx + brx * lx, by + bry * 0.5, by + bry + 18 * s, 7 * s, FACE);
  add(wool(bx, by, brx, bry, 11, 1.3, 0.3), WOOL);
  // ears
  add(ellipse(hx - 19 * s, hy - 8 * s, 10 * s, 5 * s), FACE);
  add(ellipse(hx + 19 * s, hy - 8 * s, 10 * s, 5 * s), FACE);
  // face
  add(`M${f(hx)} ${f(hy - 20 * s)}C${f(hx + 16 * s)} ${f(hy - 20 * s)} ${f(hx + 15 * s)} ${f(hy + 6 * s)} ${f(hx + 10 * s)} ${f(hy + 16 * s)}` +
      `C${f(hx + 6 * s)} ${f(hy + 24 * s)} ${f(hx - 6 * s)} ${f(hy + 24 * s)} ${f(hx - 10 * s)} ${f(hy + 16 * s)}` +
      `C${f(hx - 15 * s)} ${f(hy + 6 * s)} ${f(hx - 16 * s)} ${f(hy - 20 * s)} ${f(hx)} ${f(hy - 20 * s)}Z`, FACE);
  // tuft of wool on the head
  add(wool(hx, hy - 19 * s, 13 * s, 7 * s, 6, 1.45, Math.PI), WOOL);
  // eyes: white, the pupil turned toward dir, the upper lid down to the middle
  for (const ex of [-6.5, 6.5]) {
    const cx = hx + ex * s, cy = hy - 2 * s;
    add(ellipse(cx, cy, 5 * s, 5.2 * s), WHITE, null);
    add(ellipse(cx + dir * 2.4 * s, cy + 1.6 * s, 2.3 * s, 2.3 * s), '#000000', null);
    // lid: the top half of the eye covered in the face color, a straight lower edge
    add(`M${f(cx - 5.6 * s)} ${f(cy - 0.2 * s)}C${f(cx - 5.6 * s)} ${f(cy - 7.5 * s)} ${f(cx + 5.6 * s)} ${f(cy - 7.5 * s)} ${f(cx + 5.6 * s)} ${f(cy - 0.2 * s)}Z`, FACE, null);
    add(line([[cx - 5.4 * s, cy - 0.2 * s], [cx + 5.4 * s, cy - 0.2 * s]]), null, '#000000', 1.6);
  }
  // a flat, unimpressed mouth
  add(line([[hx - 3.5 * s, hy + 13 * s], [hx + 3.5 * s, hy + 13 * s]]), null, '#1E1915', 1.6);
}

// Ground shadow, as under the manger.
add(ellipse(150, 262, 135, 16), '#A0A0A01A', null);

// Sheep at the back, in the middle, peering down over the wolf.
sheep(150, 108, 46, 26, 150, 70, -0.3, 0.85);
// Left sheep, looking right at the wolf.
sheep(62, 178, 46, 34, 92, 140, 1, 1);
// Right sheep, looking left at the wolf.
sheep(240, 182, 44, 33, 208, 144, -1, 1);

// The wolf: paws under a borrowed fleece, his gray head poking out with a fleece hood slipping.
for (const lx of [126, 142, 160, 176]) leg(lx, 206, 258, 11, WOLF, '#5E5954');
// tail sticking out from under the fleece
add(`M193 214C210 216 226 210 232 198C236 206 232 224 214 230C204 233 196 228 191 224Z`, WOLF);
add(`M226 202C231 199 233 198 232 198C236 206 234 216 228 221C226 215 225 208 226 202Z`, WOLF_LIGHT, null);
add(wool(151, 196, 46, 30, 12, 1.3, 0.1), WOOL);
// ears: pointed, gray, inner pink
add(poly([[124, 112], [118, 74], [146, 98]]), WOLF);
add(poly([[127, 106], [123, 84], [139, 99]]), PINK, null);
add(poly([[176, 112], [182, 74], [154, 98]]), WOLF);
add(poly([[173, 106], [177, 84], [161, 99]]), PINK, null);
// head with fluffy cheeks
add(`M150 96C176 96 186 114 184 130L192 138L182 140L186 148L174 150C168 160 160 164 150 164C140 164 132 160 126 150L114 148L118 140L108 138L116 130C114 114 124 96 150 96Z`, WOLF);
// light muzzle and chin
add(`M150 128C164 128 170 138 168 147C166 156 158 162 150 162C142 162 134 156 132 147C130 138 136 128 150 128Z`, WOLF_LIGHT);
// the fleece hood slipped back on the head, one sheep ear flopping
add(wool(150, 100, 22, 9, 7, 1.45, Math.PI), WOOL);
add(ellipse(173, 103, 9, 4.5), WOOL);
// blush of shame
add(ellipse(126, 140, 7, 4), '#F2A7A0CC', null);
add(ellipse(174, 140, 7, 4), '#F2A7A0CC', null);
// eyes glancing sideways, away from everyone, lids a little down
for (const ex of [138, 162]) {
  const cy = 122;
  add(ellipse(ex, cy, 7, 7.5), WHITE);
  add(ellipse(ex - 3.6, cy + 1, 3.4, 3.6), '#000000', null);
  add(ellipse(ex - 4.8, cy - 0.4, 1, 1), WHITE, null);
  add(`M${ex - 7.6} ${cy - 1.5}C${ex - 7.6} ${cy - 10} ${ex + 7.6} ${cy - 10} ${ex + 7.6} ${cy - 1.5}C${ex + 3} ${cy - 3.2} ${ex - 3} ${cy - 3.2} ${ex - 7.6} ${cy - 1.5}Z`, WOLF, null);
  add(`M${ex - 7.2} ${cy - 1.5}C${ex - 3} ${cy - 3.2} ${ex + 3} ${cy - 3.2} ${ex + 7.2} ${cy - 1.5}`, null, LINE, 2);
}
// nose
add(`M150 140C145 140 142 136 143.5 134C145 132 155 132 156.5 134C158 136 155 140 150 140Z`, '#1E1915');
// an awkward wavy smile with one little fang
add(`M142 151C145 149 147 153 150 151C153 149 155 153 158 151`, null, LINE, 2);
add(`M152.6 151.6L154 155.5L155.6 151.6Z`, WHITE, LINE, 1.2);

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

/** The report screen's picture: a wolf in sheep's clothing among sheep, caught and ashamed. */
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
writeFileSync(OUT + 'ReportWolf.kt', kt);

for (const [name, bg] of [['wolf-light.png', '#FFFFFF'], ['wolf-dark.png', '#2A2622']]) {
  await sharp(Buffer.from(svg)).flatten({ background: bg }).png().toFile(OUT + name);
}
console.log(shapes.length, 'shapes');
