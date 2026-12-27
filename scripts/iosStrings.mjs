// Writes the iPhone app's strings from the Android app's, so both say the same words: every
// <string>, <plurals> and <string-array> of native/app/src/main/res/values (English) and
// values-uk (Ukrainian) goes into ios/App/BibleByHeart/<en|uk>.lproj/Localizable.strings. A
// string the Ukrainian file lacks (one not translatable, such as a language's own name) is
// written there in English, as Android falls back to it. An array's items are the keys
// "<name>.0", "<name>.1" and so on; a plural's forms the keys "<name>.one", "<name>.few",
// "<name>.many", "<name>.other", chosen by its first argument through Core's TextFormat (not
// Apple's stringsdict, whose formatting groups thousands).
//
// Android's %1$s becomes %1$@ and %1$d becomes %1$ld.
//
// Usage: node scripts/iosStrings.mjs
// Run it again whenever strings.xml changes; scripts/iosStrings.test.mjs fails while the iPhone
// app's files differ from what it writes.

import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const res = join(root, "native/app/src/main/res");
const ios = join(root, "ios/App/BibleByHeart");

/** The text of an Android string resource as it shows: entities read, backslash escapes undone, outer quotes dropped. */
export function androidText(raw) {
  let text = raw.trim();
  if (text.startsWith('"') && text.endsWith('"') && text.length > 1) text = text.slice(1, -1);
  text = text
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/&#(\d+);/g, (_, code) => String.fromCodePoint(Number(code)))
    .replace(/&#x([0-9a-fA-F]+);/g, (_, code) => String.fromCodePoint(parseInt(code, 16)))
    .replace(/&amp;/g, "&");
  return text.replace(/\\(.)/g, (_, c) => (c === "n" ? "\n" : c === "t" ? "\t" : c));
}

/** Android's format arguments in iOS's spelling. */
export function iosFormat(text) {
  return text.replace(/%(\d+\$)?s/g, "%$1@").replace(/%(\d+\$)?d/g, "%$1ld");
}

/** The resources of one strings.xml: strings and arrays as [key, text], plurals as [name, {quantity: text}]. */
export function parseResources(xml) {
  const strings = [];
  const plurals = [];
  const body = xml.replace(/<!--[\s\S]*?-->/g, "");
  const element = /<(string|plurals|string-array)\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/\1>/g;
  for (const [, kind, name, inner] of body.matchAll(element)) {
    if (kind === "string") {
      strings.push([name, androidText(inner)]);
    } else if (kind === "plurals") {
      const forms = {};
      for (const [, quantity, text] of inner.matchAll(/<item\s+quantity="([a-z]+)"\s*>([\s\S]*?)<\/item>/g)) {
        forms[quantity] = androidText(text);
      }
      plurals.push([name, forms]);
    } else {
      [...inner.matchAll(/<item\s*>([\s\S]*?)<\/item>/g)].forEach(([, text], i) => strings.push([`${name}.${i}`, androidText(text)]));
    }
  }
  return { strings, plurals };
}

function quoted(text) {
  return `"${text.replace(/\\/g, "\\\\").replace(/"/g, '\\"').replace(/\n/g, "\\n").replace(/\t/g, "\\t")}"`;
}

const header = "Written by scripts/iosStrings.mjs from the Android app's strings.xml. Do not edit.";

function stringsFile(strings) {
  return `/* ${header} */\n\n${strings.map(([key, text]) => `${quoted(key)} = ${quoted(iosFormat(text))};\n`).join("")}`;
}

/** A plural's forms as strings: [name, {quantity: text}] becomes ["<name>.<quantity>", text] each. */
function pluralStrings(plurals) {
  return plurals.flatMap(([name, forms]) => Object.entries(forms).map(([quantity, text]) => [`${name}.${quantity}`, text]));
}

/** Every file to write, by its path under ios/App/BibleByHeart, from the English and Ukrainian strings.xml. */
export function iosFiles(englishXml, ukrainianXml) {
  const english = parseResources(englishXml);
  const ukrainian = parseResources(ukrainianXml);
  const withFallback = (own, base) => {
    const mine = new Map(own);
    return base.map(([key, text]) => [key, mine.get(key) ?? text]);
  };
  return {
    "en.lproj/Localizable.strings": stringsFile([...english.strings, ...pluralStrings(english.plurals)]),
    "uk.lproj/Localizable.strings": stringsFile([
      ...withFallback(ukrainian.strings, english.strings),
      ...pluralStrings(withFallback(ukrainian.plurals, english.plurals)),
    ]),
  };
}

/** The files as they should be now, from the Android app's strings. */
export function currentFiles() {
  return iosFiles(
    readFileSync(join(res, "values/strings.xml"), "utf8"),
    readFileSync(join(res, "values-uk/strings.xml"), "utf8"),
  );
}

export const iosRoot = ios;

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  for (const [path, content] of Object.entries(currentFiles())) {
    const file = join(ios, path);
    mkdirSync(dirname(file), { recursive: true });
    writeFileSync(file, content);
    console.log(`wrote ${path}`);
  }
}
