import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { join } from "node:path";
import { test } from "node:test";
import { androidText, currentFiles, iosFiles, iosFormat, iosRoot, parseResources } from "./iosStrings.mjs";

test("the iPhone app's strings are the ones the Android app's strings.xml writes", () => {
  for (const [path, content] of Object.entries(currentFiles())) {
    let onDisk = "";
    try {
      // git may check the files out with CRLF line ends.
      onDisk = readFileSync(join(iosRoot, path), "utf8").replace(/\r\n/g, "\n");
    } catch {
      // A missing file fails below like a stale one.
    }
    assert.equal(onDisk, content, `${path} is stale: run node scripts/iosStrings.mjs`);
  }
});

test("Android's escapes and entities read as the text shows", () => {
  assert.equal(androidText("Passage\\'s text"), "Passage's text");
  assert.equal(androidText("One\\n\\nTwo"), "One\n\nTwo");
  assert.equal(androidText("A &amp; B &lt;C&gt;"), "A & B <C>");
  assert.equal(androidText('"  kept  "'), "  kept  ");
});

test("format arguments take iOS's spelling, a percent sign stays doubled", () => {
  assert.equal(iosFormat("%1$s: %2$d"), "%1$@: %2$ld");
  assert.equal(iosFormat("%1$s%%"), "%1$@%%");
});

test("strings, arrays and plurals are all read", () => {
  const { strings, plurals } = parseResources(`<resources>
    <string name="a">A</string>
    <!-- <string name="hidden">no</string> -->
    <string-array name="list"><item>one</item><item>two</item></string-array>
    <plurals name="days"><item quantity="one">%1$d day</item><item quantity="other">%1$d days</item></plurals>
  </resources>`);
  assert.deepEqual(strings, [["a", "A"], ["list.0", "one"], ["list.1", "two"]]);
  assert.deepEqual(plurals, [["days", { one: "%1$d day", other: "%1$d days" }]]);
});

test("a string the Ukrainian file lacks is written there in English, in the English order", () => {
  const files = iosFiles(
    '<resources><string name="a">A</string><string name="name" translatable="false">English</string></resources>',
    '<resources><string name="a">А</string></resources>',
  );
  assert.match(files["uk.lproj/Localizable.strings"], /"a" = "А";\n"name" = "English";\n$/);
});

test("a plural's forms are strings keyed by name and quantity, in every quantity Android has", () => {
  const files = iosFiles(
    '<resources><plurals name="d"><item quantity="one">One, %2$s</item><item quantity="other">%1$d, %2$s</item></plurals></resources>',
    '<resources><plurals name="d"><item quantity="one">%1$d</item><item quantity="few">%1$d</item><item quantity="many">%1$d</item><item quantity="other">%1$d</item></plurals></resources>',
  );
  assert.match(files["en.lproj/Localizable.strings"], /"d\.one" = "One, %2\$@";\n"d\.other" = "%1\$ld, %2\$@";\n$/);
  for (const quantity of ["one", "few", "many", "other"]) {
    assert.match(files["uk.lproj/Localizable.strings"], new RegExp(`"d\\.${quantity}" = "%1\\$ld";`));
  }
  assert.deepEqual(Object.keys(files), ["en.lproj/Localizable.strings", "uk.lproj/Localizable.strings"]);
});
