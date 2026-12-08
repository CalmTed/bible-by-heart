// Reads the Турконяк paper photos: crops each column of every photo, OCRs the columns, finds the
// passages each photo shows, and lists the words that differ from bbh-api's ukr-turk.json.
//
// Usage:
//   node scripts/turkonyakPhotos.mjs [first] [last]   photos by position in the sorted file list
//   node scripts/turkonyakPhotos.mjs [first] [last] --fresh   OCR again instead of the cached text
//
// Files:
//   native/build/bible-photos/        the cropped columns, grayscale, normalised
//   native/build/turkonyak/photo-ocr.json   OCR text per photo (cache; delete it to OCR again)
//   native/build/turkonyak/photo-diffs.json differences per photo and chapter
//   scripts/turkonyak-photos.json     each photo's passages, read by the editing sessions
//
// OCR misreads are not fixes: every listed difference is checked on the photo before the text
// changes. A paper word missing from the OCR is not a difference by itself.

import { execFileSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, readdirSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import sharp from "sharp";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const photosDir = "C:/Users/fedir/Desktop/bible text";
const tesseract = "C:/Program Files/Tesseract-OCR/tesseract.exe";
const tessdata = "C:/Users/fedir/tessdata";
const work = join(root, "native/build/turkonyak");
const cropsDir = join(root, "native/build/bible-photos");
const ocrFile = join(work, "photo-ocr.json");
const diffsFile = join(work, "photo-diffs.json");
const passagesFile = join(root, "scripts/turkonyak-photos.json");
const translation = JSON.parse(readFileSync(join(root, "../bbh-api/src/translations/ukr-turk.json"), "utf8"));

/** Fractions of the photo (x0, y0, x1, y1) of the two text columns on a page of the book. The
 * photos are taken with the page filling the frame; the neighbouring page is cut off on the right. */
const COLUMNS = {
  L: [0.13, 0.11, 0.495, 0.95],
  R: [0.495, 0.11, 0.865, 0.95],
};

const args = process.argv.slice(2);
const fresh = args.includes("--fresh");
const [first = 1, last = Infinity] = args.filter((arg) => !arg.startsWith("--")).map(Number);

const books = [...readFileSync(join(root, "../bbh-api/src/bibleBooks.ts"), "utf8")
  .matchAll(/code: "([^"]+)", englishName: "([^"]+)"/g)]
  .map(([, code, englishName]) => ({ code, englishName }));

/** Lowercase Ukrainian words; apostrophes and punctuation split them, a hyphen at a line end joins them. */
function words(text) {
  return text.toLowerCase().replace(/[-–]\s*\n\s*/g, "").match(/[а-яіїєґ]+/g) ?? [];
}

/** Every verse of the translation in canonical order, with its words. */
const verses = books.flatMap((book) => Object.entries(translation.verses[book.code] ?? {}).flatMap(
  ([chapter, byVerse]) => Object.entries(byVerse).map(([verse, text]) => ({
    book, chapter: Number(chapter), verse: Number(verse), words: words(text),
  })),
));

async function cropColumns(photo, base) {
  const { width, height } = await sharp(photo).rotate().metadata();
  for (const [side, [x0, y0, x1, y1]] of Object.entries(COLUMNS)) {
    await sharp(photo).rotate()
      .extract({
        left: Math.round(x0 * width), top: Math.round(y0 * height),
        width: Math.round((x1 - x0) * width), height: Math.round((y1 - y0) * height),
      })
      .grayscale().normalise().sharpen()
      .toFile(`${base}-${side}.png`);
  }
}

function ocr(file) {
  return execFileSync(tesseract, [file, "stdout", "--tessdata-dir", tessdata, "-l", "ukr", "--psm", "6"],
    { encoding: "utf8", maxBuffer: 1 << 24 });
}

/** The page's OCR text: the left column, then the right. */
async function ocrPhoto(name, index) {
  const base = join(cropsDir, `${String(index).padStart(3, "0")}`);
  await cropColumns(join(photosDir, name), base);
  return { left: ocr(`${base}-L.png`), right: ocr(`${base}-R.png`) };
}

/** Three-word sequences of a word list: a verse's wording is rare, so sequences identify it. */
function trigrams(list) {
  const grams = [];
  for (let i = 0; i + 2 < list.length; i++) grams.push(`${list[i]} ${list[i + 1]} ${list[i + 2]}`);
  return grams;
}

/** The passages a photo shows: verses whose three-word sequences are mostly on the page, grouped into runs. */
function passagesOf(pageWords) {
  const seen = new Set(trigrams(pageWords));
  const hit = verses.map((v) => {
    const grams = trigrams(v.words);
    return grams.length >= 2 && grams.filter((g) => seen.has(g)).length / grams.length >= 0.3;
  });
  const perBook = new Map();
  hit.forEach((h, i) => { if (h) perBook.set(verses[i].book.code, (perBook.get(verses[i].book.code) ?? 0) + 1); });
  const top = Math.max(0, ...perBook.values());
  const runs = [];
  for (const [code, count] of perBook) {
    if (count < top * 0.5) continue;
    let start = null;
    let previous = null;
    for (let i = 0; i < verses.length; i++) {
      if (verses[i].book.code !== code || !hit[i]) continue;
      if (start === null || i - previous > 12) {
        if (start !== null) runs.push([start, previous]);
        start = i;
      }
      previous = i;
    }
    if (start !== null) runs.push([start, previous]);
  }
  return runs.sort((a, b) => a[0] - b[0]);
}

const ref = (v) => `${v.book.englishName} ${v.chapter}:${v.verse}`;

/** Word-level diff of the expected words (ukr-turk) against the page's OCR words, by LCS. */
function diffWords(expected, actual) {
  const n = expected.length;
  const m = actual.length;
  const table = Array.from({ length: n + 1 }, () => new Uint16Array(m + 1));
  for (let i = n - 1; i >= 0; i--) {
    for (let j = m - 1; j >= 0; j--) {
      table[i][j] = expected[i].word === actual[j]
        ? table[i + 1][j + 1] + 1
        : Math.max(table[i + 1][j], table[i][j + 1]);
    }
  }
  const hunks = [];
  let i = 0;
  let j = 0;
  let hunk = null;
  const close = () => { if (hunk) hunks.push(hunk); hunk = null; };
  while (i < n || j < m) {
    if (i < n && j < m && expected[i].word === actual[j]) {
      close();
      i++; j++;
    } else if (j >= m || (i < n && table[i + 1][j] >= table[i][j + 1])) {
      hunk ??= { at: expected[i].at, expected: [], actual: [] };
      hunk.expected.push(expected[i].word);
      i++;
    } else {
      hunk ??= { at: expected[Math.min(i, n - 1)]?.at ?? "no passage", expected: [], actual: [] };
      hunk.actual.push(actual[j]);
      j++;
    }
  }
  close();
  return hunks;
}

const ocrCache = existsSync(ocrFile) && !fresh ? JSON.parse(readFileSync(ocrFile, "utf8")) : {};
const names = readdirSync(photosDir).filter((n) => /\.jpe?g$/i.test(n)).sort();
mkdirSync(cropsDir, { recursive: true });
mkdirSync(work, { recursive: true });

const passages = existsSync(passagesFile) ? JSON.parse(readFileSync(passagesFile, "utf8")) : [];
const diffs = existsSync(diffsFile) ? JSON.parse(readFileSync(diffsFile, "utf8")) : {};
const end = Math.min(last, names.length);

for (let index = first; index <= end; index++) {
  const name = names[index - 1];
  if (!ocrCache[name] || fresh) {
    ocrCache[name] = await ocrPhoto(name, index);
    writeFileSync(ocrFile, JSON.stringify(ocrCache, null, 1));
  }
  const page = ocrCache[name];
  const pageWords = [...words(page.left), ...words(page.right)];
  const runs = passagesOf(pageWords);
  const sequence = [];
  const found = runs.map(([from, to]) => {
    for (let i = from; i <= to; i++) for (const word of verses[i].words) sequence.push({ word, at: ref(verses[i]) });
    return { book: verses[from].book.code, from: `${verses[from].chapter}:${verses[from].verse}`, to: `${verses[to].chapter}:${verses[to].verse}` };
  });
  const hunks = diffWords(sequence, pageWords);
  diffs[name] = hunks.map((h) => ({ at: h.at, expected: h.expected.join(" "), paper: h.actual.join(" ") }));
  const entry = { index, file: name, passages: found, differences: hunks.length, done: false };
  const at = passages.findIndex((p) => p.index === index);
  if (at >= 0) passages[at] = entry; else passages.push(entry);
  const shown = found.length > 4 ? [...found.slice(0, 2), { book: "…" }, ...found.slice(-2)] : found;
  console.log(`${index} ${name}: ${shown.map((r) => (r.from ? `${r.book} ${r.from}-${r.to}` : r.book)).join("; ") || "no passage found"}; ${found.length} runs, ${hunks.length} differences`);
}

passages.sort((a, b) => a.index - b.index);
writeFileSync(passagesFile, `${JSON.stringify(passages, null, 2)}\n`);
writeFileSync(diffsFile, JSON.stringify(diffs, null, 1));

// Differences per chapter, for the photos of this run.
const perChapter = new Map();
for (let index = first; index <= end; index++) {
  for (const hunk of diffs[names[index - 1]]) {
    const chapter = hunk.at.replace(/:\d+$/, "");
    if (!perChapter.has(chapter)) perChapter.set(chapter, []);
    perChapter.get(chapter).push(`${hunk.at}: paper "${hunk.paper}" / ukr-turk "${hunk.expected}"`);
  }
}
for (const [chapter, list] of perChapter) console.log(`${chapter}: ${list.length} differences`);
console.log(`Full list with the words: ${diffsFile}`);
