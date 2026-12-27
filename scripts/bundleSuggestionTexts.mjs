// Writes the text of every suggested passage in every translation bbh-api has a file of (all the
// onboarding picker offers but the ESV) into bbh-api's src/suggestions/suggestion-texts.json,
// which bbh-api serves to the picker. The text is taken from bbh-api's translation files and
// made typeable by bbh-api's own normalizeVerseText, verse by verse, the psalm titles left out
// by its withoutPsalmTitles, then joined with a space:
// exactly the text the API serves for the same address. A passage no longer suggested keeps the
// text it has there, as apps already installed still ask for it. The list itself is copied beside
// it as suggestions.json: bbh-api serves that one until it is changed on its admin page. It is
// copied into the iPhone app too (ios/App/BibleByHeart/assets), which ships the same list.
//
// Usage: node scripts/bundleSuggestionTexts.mjs
// Run it again whenever suggestions.json or a translation file changes; the app's tests refuse a
// bundle that no longer matches the dataset, and bbh-api's tests one that no longer matches the
// served text. The hand-written remembered parts in bbh-api's suggestion-parts.json must stay
// whole words of this text: bbh-api's tests and the app refuse one that does not.

import { copyFileSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const api = join(root, "../bbh-api/src");
const { normalizeVerseText } = await import(new URL(`file:///${join(api, "utils/normalizeVerseText.ts")}`).href);

const { withoutPsalmTitles } = await import(new URL(`file:///${join(api, "utils/psalmTitles.ts")}`).href);

const assets = join(root, "native/app/src/main/assets");
const dataset = JSON.parse(readFileSync(join(assets, "suggestions.json"), "utf8"));

const bookCodes = [...readFileSync(join(api, "bibleBooks.ts"), "utf8")
  .matchAll(/code: "([^"]+)", englishName: "([^"]+)"/g)]
  .map(([, code, englishName]) => ({ code, englishName }));

/** The bundled translations, each with the dataset numbering its addresses are written in. */
const translations = [
  { id: "ukr-turk", numbering: "ukr-turk" },
  { id: "ukr-ogi", numbering: "ukr-ogi" },
  { id: "ukr-hom", numbering: "ukr-hom" },
  { id: "ukr-kul", numbering: "ukr-kul" },
  { id: "rus-syn", numbering: "rus-syn" },
  { id: "eng-kjv", numbering: null },
];

function parse(address) {
  const match = /^(.+) (\d+):(\d+)(?:-(?:(\d+):)?(\d+))?$/.exec(address);
  if (!match) throw new Error(`unreadable address ${address}`);
  const [, book, startChapter, startVerse, endChapter, endVerse] = match;
  const code = bookCodes.find((it) => it.englishName === book)?.code;
  if (!code) throw new Error(`unknown book in ${address}`);
  const start = [Number(startChapter), Number(startVerse)];
  const end = endVerse ? [Number(endChapter ?? startChapter), Number(endVerse)] : start;
  return { code, start, end };
}

/** The typeable verses of an address in a file's numbering, as bbh-api serves them. */
function verses(id, file, address) {
  const { code, start, end } = parse(address);
  const book = file.verses[code] ?? {};
  const collected = [];
  for (let chapter = start[0]; chapter <= end[0]; chapter++) {
    const chapterVerses = book[String(chapter)];
    if (!chapterVerses) break;
    const from = chapter === start[0] ? start[1] : 1;
    const to = chapter === end[0] ? end[1] : Number.MAX_SAFE_INTEGER;
    Object.keys(chapterVerses).map(Number)
      .filter((verse) => verse >= from && verse <= to)
      .sort((a, b) => a - b)
      .forEach((verse) => collected.push({ chapterNum: chapter - 1, verseNum: verse - 1, where: `${code} ${chapter}:${verse}`, text: chapterVerses[String(verse)] }));
  }
  if (!book[start[0]]?.[start[1]] || !book[end[0]]?.[end[1]]) throw new Error(`${address}: a verse is missing`);
  const clean = collected.map((verse) => {
    const { text, untypeable } = normalizeVerseText(verse.text, file.meta.language);
    if (untypeable.length > 0) throw new Error(`${id} ${verse.where}: untypeable ${untypeable.join(" ")}`);
    return { ...verse, text };
  });
  return withoutPsalmTitles(id, code, clean);
}

const textsFile = join(api, "suggestions", "suggestion-texts.json");
const before = JSON.parse(readFileSync(textsFile, "utf8"));
const suggested = new Set(dataset.passages.map((passage) => passage.id));

const bundle = {};
for (const { id, numbering } of translations) {
  const file = JSON.parse(readFileSync(join(api, "translations", `${id}.json`), "utf8"));
  const texts = {};
  for (const passage of dataset.passages) {
    const address = numbering && passage.in && numbering in passage.in ? passage.in[numbering] : passage.address;
    if (address === null) continue;
    texts[passage.id] = {
      at: address,
      text: verses(id, file, address).map(({ text }) => text).join(" "),
    };
  }
  for (const [passage, entry] of Object.entries(before[id] ?? {})) {
    if (!suggested.has(passage)) texts[passage] = entry;
  }
  bundle[id] = texts;
}

// One passage per line, so a change to the dataset shows as a readable diff.
const lines = Object.entries(bundle).map(([id, texts]) =>
  `  ${JSON.stringify(id)}: {\n` +
  Object.entries(texts).map(([passage, entry]) => `    ${JSON.stringify(passage)}: ${JSON.stringify(entry)}`).join(",\n") +
  "\n  }");
writeFileSync(textsFile, `{\n${lines.join(",\n")}\n}\n`);
copyFileSync(join(assets, "suggestions.json"), join(api, "suggestions", "suggestions.json"));
copyFileSync(join(assets, "suggestions.json"), join(root, "ios/App/BibleByHeart/assets/suggestions.json"));
console.log(Object.entries(bundle).map(([id, texts]) => `${id}: ${Object.keys(texts).length} passages`).join(", "));
