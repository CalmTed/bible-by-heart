// Writes the iPhone app's strings from the Android app's, so both say the same words: every
// <string>, <plurals> and <string-array> of native/app/src/main/res/values (English) and
// values-uk (Ukrainian) goes into ios/App/BibleByHeart/<en|uk>.lproj as Localizable.strings
// and, for the plurals, Localizable.stringsdict. A string the Ukrainian file lacks (one not
// translatable, such as a language's own name) is written there in English, as Android falls
// back to it. An array's items are the keys "<name>.0", "<name>.1" and so on.
//
// Android's %1$s becomes %1$@ and %1$d becomes %1$ld (a Swift Int is 64 bits); a plural is
// chosen by its first argument.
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

function xmlEscaped(text) {
  return text.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
}

const header = "Written by scripts/iosStrings.mjs from the Android app's strings.xml. Do not edit.";

function stringsFile(strings) {
  return `/* ${header} */\n\n${strings.map(([key, text]) => `${quoted(key)} = ${quoted(iosFormat(text))};\n`).join("")}`;
}

function stringsdictFile(plurals) {
  const entries = plurals.map(([name, forms]) => {
    const items = Object.entries(forms)
      .map(([quantity, text]) => `\t\t\t<key>${quantity}</key>\n\t\t\t<string>${xmlEscaped(iosFormat(text))}</string>\n`)
      .join("");
    return `\t<key>${xmlEscaped(name)}</key>\n\t<dict>\n`
      + "\t\t<key>NSStringLocalizedFormatKey</key>\n\t\t<string>%1$#@count@</string>\n"
      + "\t\t<key>count</key>\n\t\t<dict>\n"
      + "\t\t\t<key>NSStringFormatSpecTypeKey</key>\n\t\t\t<string>NSStringPluralRuleType</string>\n"
      + "\t\t\t<key>NSStringFormatValueTypeKey</key>\n\t\t\t<string>ld</string>\n"
      + `${items}\t\t</dict>\n\t</dict>\n`;
  });
  return '<?xml version="1.0" encoding="UTF-8"?>\n'
    + '<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">\n'
    + `<!-- ${header} -->\n<plist version="1.0">\n<dict>\n${entries.join("")}</dict>\n</plist>\n`;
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
    "en.lproj/Localizable.strings": stringsFile(english.strings),
    "en.lproj/Localizable.stringsdict": stringsdictFile(english.plurals),
    "uk.lproj/Localizable.strings": stringsFile(withFallback(ukrainian.strings, english.strings)),
    "uk.lproj/Localizable.stringsdict": stringsdictFile(withFallback(ukrainian.plurals, english.plurals)),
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
