// Reads one Турконяк paper photo by hand, with OCR as a first draft, and writes the checked text
// into bbh-api's ukr-turk.json.
//
// Usage:
//   node scripts/turkonyakPage.mjs view <photo>
//       a 1000 px wide preview, to read the page header and pick the text columns
//   node scripts/turkonyakPage.mjs draft <photo> <Book ch:v> <box> [<box> …]
//       <box> is x0,y0,x1,y1 in preview pixels, one per text column, in reading order. Crops the
//       boxes at full size into pieces to read, OCRs them, and writes a draft transcription
//       starting at the given verse.
//   node scripts/turkonyakPage.mjs apply <photo>
//       writes the edited transcription's verses into ukr-turk.json and marks the photo done in
//       turkonyak-photos.json.
//
// <photo> is a file name in the photo folder, or its position in the folder's sorted file list
// (positions move when photos are added). Files are in native/build/turkonyak/page/<file name>/:
// preview.jpg, piece-*.jpg, page.txt. `apply` replaces the photo's recorded verses with those in
// its page.txt, so page.txt holds every verse the photo is to claim.
//
// page.txt: `@Book ch:v` starts a verse; the text follows on the next lines. `@~Book ch:v` is a
// verse the photo does not show whole (cut at the page edge, hidden or unreadable): it is kept
// for reading and never applied. Lines starting with `#` are notes: the current ukr-turk text of
// a verse whose OCR is close to it, to tell OCR misreads from changes. `@+Book ch:v` adds a verse
// the file lacks (its Septuagint numbering skips some of the paper's verses).
// `@?Book ch:v` is a verse with a word the photo hides that Fedir is asked to read on the paper:
// it is not applied, and the photo is not done, until the mark is removed.

import { execFileSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, readdirSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import sharp from "sharp";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const photosDir = "C:/Users/fedir/Desktop/bible text";
const tesseract = "C:/Program Files/Tesseract-OCR/tesseract.exe";
const tessdata = "C:/Users/fedir/tessdata";
const translationFile = join(root, "../bbh-api/src/translations/ukr-turk.json");
const passagesFile = join(root, "scripts/turkonyak-photos.json");
const PREVIEW_WIDTH = 1000;
const PIECE_HEIGHT = 1500;
const PIECE_WIDTH = 820;

const [command, photoArg, ...rest] = process.argv.slice(2);
const names = readdirSync(photosDir).filter((n) => /\.jpe?g$/i.test(n)).sort();
const name = names.includes(photoArg) ? photoArg : names[Number(photoArg) - 1];
if (!name) throw new Error(`no photo ${photoArg}`);
const photo = join(photosDir, name);
const dir = join(root, "native/build/turkonyak/page", name.replace(/\.jpe?g$/i, ""));
mkdirSync(dir, { recursive: true });

const books = [...readFileSync(join(root, "../bbh-api/src/bibleBooks.ts"), "utf8")
  .matchAll(/code: "([^"]+)", englishName: "([^"]+)"/g)]
  .map(([, code, englishName]) => ({ code, englishName }));
const bookCode = (word) => books.find((b) => b.code === word || b.englishName === word)?.code;

const readTranslation = () => JSON.parse(readFileSync(translationFile, "utf8"));

/** Lowercase words, for comparing a draft verse with the current text. */
const words = (text) => text.toLowerCase().match(/[а-яіїєґ]+/g) ?? [];

function similarity(a, b) {
  const x = words(a);
  const y = new Set(words(b));
  if (x.length === 0) return 0;
  return x.filter((w) => y.has(w)).length / Math.max(x.length, y.size);
}

/** The paper's typography in the file's conventions: one kind of apostrophe and dash, no footnote marks. */
export function tidy(text) {
  return text
    .replace(/[*]+/g, "")
    .replace(/['ʼ`´]/g, "’")
    .replace(/\s*(--|–|—)\s*/g, " — ")
    .replace(/\s+([,.;:!?…)])/g, "$1")
    .replace(/\(\s+/g, "(")
    .replace(/\s+/g, " ")
    .trim();
}

async function view() {
  await sharp(photo).rotate().resize({ width: PREVIEW_WIDTH }).jpeg({ quality: 82 }).toFile(join(dir, "preview.jpg"));
  console.log(join(dir, "preview.jpg"));
}

/** Joins the OCR lines of a column: a hyphen at a line end joins the word. */
function joinLines(text) {
  return text.split(/\r?\n/).map((l) => l.trim()).filter(Boolean).join("\n")
    .replace(/(?<=[а-яіїєґ’'])[-‑]\n(?=[а-яіїєґ’'])/gi, "")
    .replace(/\n/g, " ");
}

async function draft() {
  const [book, at, ...boxes] = rest;
  const code = bookCode(book);
  if (!code) throw new Error(`unknown book ${book}`);
  let [chapter, verse] = at.split(":").map(Number);
  const { width } = await sharp(photo).rotate().metadata();
  const scale = width / PREVIEW_WIDTH;
  const columns = [];
  let piece = 0;
  for (const [b, box] of boxes.entries()) {
    const [x0, y0, x1, y1] = box.split(",").map((n) => Math.round(Number(n) * scale));
    const file = join(dir, `column-${b + 1}.png`);
    await sharp(photo).rotate().extract({ left: x0, top: y0, width: x1 - x0, height: y1 - y0 })
      .grayscale().normalise().toFile(file);
    columns.push(execFileSync(tesseract, [file, "stdout", "--tessdata-dir", tessdata, "-l", "ukr", "--psm", "6"],
      { encoding: "utf8", maxBuffer: 1 << 24 }));
    for (let top = 0; top < y1 - y0; top += PIECE_HEIGHT - 80) {
      const height = Math.min(PIECE_HEIGHT, y1 - y0 - top);
      if (height < 120) break;
      piece++;
      await sharp(file).extract({ left: 0, top, width: x1 - x0, height })
        .resize({ width: Math.min(PIECE_WIDTH, x1 - x0) }).jpeg({ quality: 85 })
        .toFile(join(dir, `piece-${piece}.jpg`));
    }
  }
  const translation = readTranslation();
  const chapterVerses = (c) => translation.verses[code][String(c)] ?? {};
  const tokens = columns.map(joinLines).join(" ").split(" ");
  const out = [];
  let current = [];
  const flush = (partial) => {
    const text = tidy(current.join(" "));
    out.push(`@${partial ? "~" : ""}${code} ${chapter}:${verse}`, text);
    const known = chapterVerses(chapter)[String(verse)];
    if (known && similarity(text, known) > 0.5) out.push(`# ${known}`);
    out.push("");
    current = [];
  };
  let first = true;
  for (const token of tokens) {
    const n = /^\d+$/.test(token) ? Number(token) : NaN;
    if (n === verse + 1 && chapterVerses(chapter)[String(n)]) {
      flush(first); first = false; verse = n;
    } else if (n === chapter + 1 && Object.keys(chapterVerses(n)).length) {
      flush(first); first = false; chapter = n; verse = 1;
    } else current.push(token);
  }
  flush(true);
  // page.txt is checked by hand after the draft: never write over it.
  if (existsSync(join(dir, "page.txt"))) throw new Error(`${join(dir, "page.txt")} exists: delete it to draft again`);
  writeFileSync(join(dir, "page.txt"), out.join("\n"));
  console.log(`${piece} pieces in ${dir}`);
  console.log(join(dir, "page.txt"));
}

function apply() {
  const text = readFileSync(join(dir, "page.txt"), "utf8");
  const translation = readTranslation();
  const changed = [];
  const added = [];
  const waiting = [];
  const verses = [];
  const seen = new Set();
  const passages = JSON.parse(readFileSync(passagesFile, "utf8"));
  // Entries are found by file name; their index follows the folder's current order.
  let entry = passages.find((p) => p.file === name);
  if (!entry) {
    entry = { index: 0, file: name, passages: [], done: false };
    passages.push(entry);
  }
  for (const p of passages) {
    p.index = names.indexOf(p.file) + 1;
    if (p.index === 0) throw new Error(`${p.file} in turkonyak-photos.json is not in the photo folder`);
  }
  passages.sort((a, b) => a.index - b.index);
  for (const block of text.split(/^@/m).slice(1)) {
    const [head, ...lines] = block.split(/\r?\n/);
    const match = /^([~+?]?)(\S+) (\d+):(\d+)\s*$/.exec(head);
    if (!match) throw new Error(`unreadable verse line @${head}`);
    const [, mark, book, chapter, verse] = match;
    const partial = mark === "~";
    const add = mark === "+";
    const code = bookCode(book);
    if (!code) throw new Error(`unknown book in @${head}`);
    if (seen.has(`${code} ${chapter}:${verse}`)) throw new Error(`${code} ${chapter}:${verse} is twice in page.txt`);
    seen.add(`${code} ${chapter}:${verse}`);
    if (partial) continue;
    if (mark === "?") { waiting.push(`${code} ${chapter}:${verse}`); continue; }
    const body = tidy(lines.filter((l) => !l.startsWith("#")).join(" "));
    if (!body) throw new Error(`empty verse ${code} ${chapter}:${verse}`);
    const byVerse = translation.verses[code]?.[chapter];
    if (!byVerse) throw new Error(`no chapter ${code} ${chapter} in ukr-turk.json`);
    // Typed by hand: a Latin look-alike letter or a bracket left from a question is a typo. The
    // paper prints some added words in brackets too; those are kept when the file's verse has as
    // many bracketed parts (the words inside may be reworded).
    const brackets = (s) => s.match(/\[[^\[\]]*\]/g) ?? [];
    const sameCount = brackets(body).length === brackets(byVerse[verse] ?? "").length;
    const unbracketed = sameCount ? body.replace(/\[[^\[\]]*\]/g, "") : body;
    const stray = /[A-Za-z\[\]\d]/.exec(unbracketed);
    if (stray) throw new Error(`"${stray[0]}" in ${code} ${chapter}:${verse}: ${body}`);
    if (!(verse in byVerse)) {
      // The file follows the Septuagint's numbering in places: a paper verse it lacks is added
      // under the paper's number, but only when page.txt says so with `@+`.
      if (!add) throw new Error(`no verse ${code} ${chapter}:${verse} in ukr-turk.json (write @+ to add it)`);
      translation.meta.verseCount++;
      added.push(`${code} ${chapter}:${verse}`);
    }
    verses.push({ code, chapter: Number(chapter), verse: Number(verse) });
    if (byVerse[verse] !== body) {
      byVerse[verse] = body;
      changed.push(`${code} ${chapter}:${verse}`);
    }
  }
  if (verses.length === 0) throw new Error("no whole verse on the page");
  writeFileSync(translationFile, `${JSON.stringify(translation, null, 2)}\n`);
  // A run holds only verses that follow each other, so the photo never claims a verse it skipped.
  const runs = [];
  let previous;
  for (const v of verses) {
    const last = runs.at(-1);
    const follows = previous && previous.code === v.code
      && ((v.chapter === previous.chapter && v.verse === previous.verse + 1)
        || (v.chapter === previous.chapter + 1 && v.verse === 1));
    previous = v;
    if (last && follows) last.to = `${v.chapter}:${v.verse}`;
    else runs.push({ book: v.code, from: `${v.chapter}:${v.verse}`, to: `${v.chapter}:${v.verse}` });
  }
  entry.passages = runs;
  entry.done = waiting.length === 0;
  if (waiting.length) entry.waiting = waiting; else delete entry.waiting;
  writeFileSync(passagesFile, `${JSON.stringify(passages, null, 2)}\n`);
  console.log(`${verses.length} verses checked, ${changed.length} changed: ${runs.map((r) => `${r.book} ${r.from}-${r.to}`).join("; ")}${added.length ? `; added: ${added.join(", ")}` : ""}${waiting.length ? `; waiting for Fedir: ${waiting.join(", ")}` : ""}`);
}

if (command === "view") await view();
else if (command === "draft") await draft();
else if (command === "apply") apply();
else throw new Error("command: view, draft or apply");
