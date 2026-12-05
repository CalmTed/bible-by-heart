// Prints every suggested passage with the start and the end of its text in each bundled
// numbering that bbh-api has text for, so a person can check that the addresses of one passage
// name the same verses in every translation. Verse numbering differs between translations (the
// Psalms above all), and only reading the text tells whether an address is right.
//
// Usage: node scripts/showSuggestions.mjs [id-filter]
// Reads native/app/src/main/assets/suggestions.json and ../bbh-api/src/translations/*.json.

import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const dataset = JSON.parse(readFileSync(join(root, "native/app/src/main/assets/suggestions.json"), "utf8"));
const translationsDir = join(root, "../bbh-api/src/translations");

const bookCodes = [...readFileSync(join(root, "../bbh-api/src/bibleBooks.ts"), "utf8")
  .matchAll(/code: "([^"]+)", englishName: "([^"]+)"/g)]
  .map(([, code, englishName]) => ({ code, englishName }));

const texts = Object.fromEntries(["ukr-turk", "ukr-ogi", "ukr-hom", "ukr-kul", "rus-syn"].map((id) =>
  [id, JSON.parse(readFileSync(join(translationsDir, `${id}.json`), "utf8")).verses]));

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

function words(text, count, fromEnd) {
  const all = (text ?? "∅").split(/\s+/);
  return fromEnd ? all.slice(-count).join(" ") : all.slice(0, count).join(" ");
}

const filter = process.argv[2];
for (const passage of dataset.passages) {
  if (filter && !passage.id.includes(filter)) continue;
  console.log(`${passage.id}  [${passage.theme}]  ${passage.address}`);
  for (const [id, verses] of Object.entries(texts)) {
    const address = passage.in && id in passage.in ? passage.in[id] : passage.address;
    if (address === null) {
      console.log(`  ${id.padEnd(8)} not in this translation`);
      continue;
    }
    const { code, start, end } = parse(address);
    const first = verses[code]?.[start[0]]?.[start[1]];
    const last = verses[code]?.[end[0]]?.[end[1]];
    const next = verses[code]?.[end[0]]?.[end[1] + 1];
    console.log(`  ${id.padEnd(8)} ${address}: ${words(first, 9)} … ${words(last, 6, true)}` +
      (next ? `   ‖ next: ${words(next, 4)}` : "   ‖ chapter ends"));
  }
}
