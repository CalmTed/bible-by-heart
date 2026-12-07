// Compares bbh-api's Турконяк text (src/translations/ukr-turk.json) with the edition on bible.com
// (version 1755, the Ukrainian Bible Society's 2011 text, numbered as our file is), verse by verse.
//
// Usage:
//   node scripts/compareTurkonyak.mjs suggested   chapters of the suggested passages
//   node scripts/compareTurkonyak.mjs all         every chapter (about 1200 pages)
//   node scripts/compareTurkonyak.mjs apply       writes the reviewed differences into ukr-turk.json
//
// A comparison writes every differing verse to native/build/turkonyak/diffs.json and prints each
// as the words that differ. bible.com has defects of its own (a merged word, a stray number, a
// verse numbered differently), so the list is reviewed by hand: delete the entries to keep as
// they are, then run `apply`, then scripts/bundleSuggestionTexts.mjs. Fetched chapters are kept
// in native/build/turkonyak/web.json, so a rerun fetches only what is missing.

import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const translationFile = join(root, "../bbh-api/src/translations/ukr-turk.json");
const work = join(root, "native/build/turkonyak");
const webFile = join(work, "web.json");
const diffsFile = join(work, "diffs.json");

/** bible.com's book codes, in the order of bbh-api's book list. This edition files Esther and Daniel
 * as their Greek forms, ESG and DAG. */
const USFM = ("GEN EXO LEV NUM DEU JOS JDG RUT 1SA 2SA 1KI 2KI 1CH 2CH EZR NEH ESG JOB PSA PRO ECC SNG ISA " +
  "JER LAM EZK DAG HOS JOL AMO OBA JON MIC NAM HAB ZEP HAG ZEC MAL MAT MRK LUK JHN ACT ROM 1CO 2CO GAL EPH " +
  "PHP COL 1TH 2TH 1TI 2TI TIT PHM HEB JAS 1PE 2PE 1JN 2JN 3JN JUD REV").split(" ");
const books = [...readFileSync(join(root, "../bbh-api/src/bibleBooks.ts"), "utf8")
  .matchAll(/code: "([^"]+)", englishName: "([^"]+)"/g)]
  .map(([, code, englishName], i) => ({ code, englishName, usfm: USFM[i] }));
if (books.length !== USFM.length) throw new Error(`expected ${USFM.length} books, found ${books.length}`);

const norm = (text) => text.normalize("NFC").replace(/\s+/g, " ").trim();
const readJson = (file) => JSON.parse(readFileSync(file, "utf8"));
const translation = readJson(translationFile);

function suggestedChapters() {
  const texts = readJson(join(root, "native/app/src/main/assets/suggestion-texts.json"))["ukr-turk"];
  const chapters = new Set();
  for (const { at } of Object.values(texts)) {
    const [, name, from, , to] = /^(.+) (\d+):(\d+)(?:-(?:(\d+):)?\d+)?$/.exec(at);
    const book = books.find((it) => it.englishName === name);
    for (let chapter = Number(from); chapter <= Number(to ?? from); chapter++) chapters.add(`${book.usfm}.${chapter}`);
  }
  return [...chapters];
}

function allChapters() {
  return books.flatMap((book) => Object.keys(translation.verses[book.code]).map((chapter) => `${book.usfm}.${chapter}`));
}

const decode = (text) => text
  .replace(/&#x([0-9a-f]+);/gi, (_, hex) => String.fromCodePoint(parseInt(hex, 16)))
  .replace(/&#(\d+);/g, (_, decimal) => String.fromCodePoint(Number(decimal)))
  .replace(/&quot;/g, '"').replace(/&#39;/g, "'").replace(/&nbsp;/g, " ")
  .replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&amp;/g, "&");

/**
 * The verses of a chapter page: the text of every `_content` span, by the `data-usfm` of the
 * verse span around it, leaving out notes, headings and verse numbers. A verse that goes on in a
 * new paragraph (a psalm's title, then its first line) gets a space between the two.
 */
function parseChapter(html, chapter) {
  const start = html.indexOf(`data-usfm="${chapter}"`);
  if (start < 0) throw new Error(`${chapter}: no chapter on the page`);
  const body = html.slice(start, html.indexOf("version-copyright", start));
  const verses = {};
  const open = [];
  let last = null;
  for (const [, closing, tag, attributes, text] of body.matchAll(/<(\/?)(span|div)([^>]*)>|([^<]+)/g)) {
    if (text !== undefined) {
      if (open.some((it) => it.skipped) || !open.some((it) => it.content)) continue;
      const verse = open.findLast((it) => it.verse)?.verse;
      if (!verse) continue;
      verses[verse] = (verses[verse] ?? "") + decode(text);
      last = verse;
      continue;
    }
    if (tag === "div" && last) verses[last] += " ";
    if (closing) { open.pop(); continue; }
    const className = /class="([^"]*)"/.exec(attributes)?.[1] ?? "";
    const usfm = /data-usfm="([^"]*)"/.exec(attributes)?.[1];
    open.push({
      verse: /_verse\b/.test(className) && usfm?.split(".").length === 3 ? usfm.split(".")[2] : null,
      content: /_content\b/.test(className),
      skipped: /_(note|heading|label)\b/.test(className),
    });
  }
  return Object.fromEntries(Object.entries(verses).map(([verse, text]) => [verse, norm(text)]).filter(([, text]) => text));
}

async function fetchChapters(chapters) {
  mkdirSync(work, { recursive: true });
  const web = existsSync(webFile) ? readJson(webFile) : {};
  const missing = chapters.filter((chapter) => !web[chapter]);
  for (let i = 0; i < missing.length; i += 4) {
    await Promise.all(missing.slice(i, i + 4).map(async (chapter) => {
      for (let attempt = 1; ; attempt++) {
        const response = await fetch(`https://www.bible.com/bible/1755/${chapter}.%D0%A3%D0%A2%D0%A2`);
        if (response.ok) { web[chapter] = parseChapter(await response.text(), chapter); return; }
        if (attempt === 3) throw new Error(`${chapter}: HTTP ${response.status}`);
        await new Promise((resolve) => setTimeout(resolve, 2000));
      }
    }));
    writeFileSync(webFile, JSON.stringify(web));
  }
  return web;
}

/** The words where [a] and [b] differ, with the same words around them cut off. */
function changedWords(a, b) {
  if (a === null || b === null) return a === null ? "only on bible.com" : "only in our file";
  const x = a.split(" ");
  const y = b.split(" ");
  let head = 0;
  while (head < x.length && head < y.length && x[head] === y[head]) head++;
  let tail = 0;
  while (tail < x.length - head && tail < y.length - head && x[x.length - 1 - tail] === y[y.length - 1 - tail]) tail++;
  return `${JSON.stringify(x.slice(head, x.length - tail).join(" "))} -> ${JSON.stringify(y.slice(head, y.length - tail).join(" "))}`;
}

async function compare(chapters) {
  const web = await fetchChapters(chapters);
  const diffs = [];
  for (const chapter of chapters) {
    const [usfm, number] = chapter.split(".");
    const code = books.find((it) => it.usfm === usfm).code;
    const ours = translation.verses[code][number] ?? {};
    const theirs = web[chapter];
    for (const verse of new Set([...Object.keys(ours), ...Object.keys(theirs)])) {
      const our = ours[verse] === undefined ? null : norm(ours[verse]);
      const their = theirs[verse] ?? null;
      if (our !== their) diffs.push({ at: `${code} ${number}:${verse}`, ours: our, web: their });
    }
  }
  writeFileSync(diffsFile, JSON.stringify(diffs, null, 1));
  for (const diff of diffs) console.log(diff.at, changedWords(diff.ours, diff.web));
  console.log(`${diffs.length} verses differ in ${chapters.length} chapters; the list is in ${diffsFile}`);
}

function apply() {
  let changed = 0;
  for (const diff of readJson(diffsFile)) {
    const [, code, chapter, verse] = /^(\S+) (\d+):(\d+)$/.exec(diff.at);
    const verses = translation.verses[code][chapter];
    if (diff.web === null || verses[verse] === undefined) throw new Error(`${diff.at}: a verse only one side has is not applied`);
    if (norm(verses[verse]) !== diff.ours) throw new Error(`${diff.at}: our text changed since the comparison`);
    verses[verse] = diff.web;
    changed++;
  }
  writeFileSync(translationFile, `${JSON.stringify(translation, null, 2)}\n`);
  console.log(`${changed} verses written to ${translationFile}`);
}

const mode = process.argv[2];
if (mode === "suggested") await compare(suggestedChapters());
else if (mode === "all") await compare(allChapters());
else if (mode === "apply") apply();
else throw new Error("usage: node scripts/compareTurkonyak.mjs suggested|all|apply");
