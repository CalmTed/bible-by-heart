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

/** A rounded leg from [top] to the ground at [bottom], with a hoof or paw of [foot] color. */
function leg(x, top, bottom, w, color, foot, footW) {
  add(`M${f(x - w / 2)} ${f(top)}L${f(x - w / 2)} ${f(bottom - 3)}L${f(x + w / 2)} ${f(bottom - 3)}L${f(x + w / 2)} ${f(top)}Z`, color);
  add(ellipse(x, bottom - 2.5, footW, 3.4), foot);
}

/**
 * A sheep with its face at (hx, hy), its eyes turned toward [dir] (-1 left, 1 right) and the
 * lids half down: a judging look. Far legs are a little higher, as seen from slightly above.
 */
function sheep(bx, by, brx, bry, hx, hy, dir, s = 1) {
  const ground = by + bry + 18 * s;
  for (const lx of [-0.42, 0.42]) leg(bx + brx * lx, by + bry * 0.4, ground - 5 * s, 6.5 * s, HOOF, HOOF, 3.6 * s);
  for (const lx of [-0.62, 0.22]) leg(bx + brx * lx, by + bry * 0.4, ground, 7 * s, FACE, HOOF, 4 * s);
  woolly(bx, by, brx, bry, 11, 1.3, 0.3);
  // ears hang down and out from under the tuft
  add(rotate(ellipse(hx - 18 * s, hy - 6 * s, 10 * s, 4.6 * s), hx - 12 * s, hy - 8 * s, -28), FACE);
  add(rotate(ellipse(hx + 18 * s, hy - 6 * s, 10 * s, 4.6 * s), hx + 12 * s, hy - 8 * s, 28), FACE);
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

// Ground shadow: darker than the background in light and in dark.
add(ellipse(150, 262, 136, 15), '#0000001A', null);

// Behind on the left, peering over at the wolf.
sheep(78, 112, 40, 24, 104, 80, 1, 0.85);
// Left in front, looking right at the wolf.
sheep(60, 180, 44, 32, 90, 142, 1);
// Right in front, looking left at the wolf.
sheep(240, 182, 44, 32, 210, 144, -1);

// The wolf: gray legs under a borrowed fleece, a bushy tail giving him away, and his own head
// poking out, the fleece's hood slipping off it.
for (const lx of [140, 162]) leg(lx, 210, 254, 10, WOLF_DARK, WOLF_DARK, 7);
for (const lx of [127, 175]) leg(lx, 210, 259, 11, WOLF, WOLF_DARK, 8);
add(`M186 214C204 220 222 214 230 198L236 184L241 196L238 199L243 205C238 224 216 236 196 232L190 226Z`, WOLF);
add(`M230 198L236 184L241 196L238 199L243 205C240 208 234 206 230 198Z`, WOLF_LIGHT, null);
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
// blush of shame and a drop of sweat
add(ellipse(126, 141, 7, 4), '#F2A7A0CC', null);
add(ellipse(174, 141, 7, 4), '#F2A7A0CC', null);
add(`M193 104C196 109 198 112 198 115C198 118 196 120 193 120C190 120 188 118 188 115C188 112 190 109 193 104Z`, '#A9DBF5', LINE, DETAIL);
// worried brows, inner ends raised
add(`M131 111C135 109 139 106 142 103`, null, LINE, 2.2);
add(`M169 111C165 109 161 106 158 103`, null, LINE, 2.2);
// round eyes glancing sideways and down, away from everyone
for (const ex of [138, 162]) {
  const cy = 123;
  add(ellipse(ex, cy, 6.6, 7.4), WHITE, LINE, DETAIL);
  add(ellipse(ex + 3, cy + 2.8, 3.1, 3.3), '#000000', null);
  add(ellipse(ex + 2, cy + 1.6, 0.9, 0.9), WHITE, null);
}
// nose
add(`M150 140C145 140 142 136 143.5 134C145 132 155 132 156.5 134C158 136 155 140 150 140Z`, '#1E1915');
add(`M150 140L150 145`, null, LINE, DETAIL);
// a lopsided, sheepish smile with one little fang showing
add(`M142.5 149.5C145 152 148 152.5 150 151.5C153 150.5 155.5 151 157.5 148.5`, null, LINE, 2);
add(`M151.6 151.4L153.2 155.6L154.8 151Z`, WHITE, LINE, 1.1);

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
