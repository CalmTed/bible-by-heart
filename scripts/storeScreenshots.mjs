// Renders the Play listing's phone screenshots, five a language, from screens captured on the
// emulator: each in our own phone frame on the striped background under its caption.
//
//   node scripts/storeScreenshots.mjs [en|uk]
//
// Reads native/build/store-screens/<language>/<screen>.png (1080 × 2400, dark look, sample data)
// and Roboto.ttf beside the languages, pulled from the emulator's /system/fonts.
// Writes docs/store/<language>/<number>-<name>.png, 1080 × 1920. Edge draws them, headless.

import { execFileSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import path from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const repo = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const screensDir = path.join(repo, "native", "build", "store-screens");
const workDir = path.join(repo, "native", "build", "store-work");
const outDir = path.join(repo, "docs", "store");
const edge = path.join(
  process.env["ProgramFiles(x86)"] ?? "C:\\Program Files (x86)",
  "Microsoft\\Edge\\Application\\msedge.exe"
);

const WIDTH = 1080;
const HEIGHT = 1920;

const CAPTIONS = {
  en: {
    passages: ["Organize your favorite passages by custom tags and translations"],
    levels: ["Learn them gradually", "in 5 levels of difficulty"],
    mode: ["Create personalized training modes best suited for you"],
    stats: ["Measure your progress", "with statistics"],
    reminders: ["Other features include:"],
    features: ["Train while being offline", "Import & export passages", "Customizable reminders"]
  },
  uk: {
    passages: ["Збирай улюблені вірші", "в одному місці"],
    levels: ["Поступово вивчай", "за допомогою", "5 рівнів складності"],
    mode: ["Створюй персоналізовані режими вивчення"],
    stats: ["Вимірюй прогрес", "за допомогою статистики"],
    reminders: ["Серед інших функцій:"],
    features: ["Тренуй, коли немає Інтернету", "Імпортуй та експортуй вірші", "Персоналізовуй нагадування"]
  }
};

/** The pictures in the listing's order. */
const PICTURES = ["passages", "levels", "mode", "stats", "reminders"];

const LEVELS_PICTURE = PICTURES.indexOf("levels");

/**
 * The phones of the levels picture, in a frame turned with them: their centre from the
 * picture's, in pixels. Those at the sides reach into the neighbouring pictures.
 */
const LEVEL_PHONES = [
  { level: 1, x: -395, y: 40 },
  { level: 2, x: 0, y: -110 },
  { level: 3, x: 395, y: -260 },
  { level: 2, x: -395, y: 870 },
  { level: 4, x: 0, y: 720 },
  { level: 5, x: 395, y: 570 },
  { level: 1, x: 790, y: 420 }
];
const LEVEL_PHONE_WIDTH = 360;
const LEVEL_PHONES_TURN = 24;

// The frame's measures in shares of the phone's width.
const SCREEN_LEFT = 0.052;
const SCREEN_WIDTH = 1 - 2 * SCREEN_LEFT;
const PHONE_HEIGHT = (SCREEN_WIDTH * 2400) / 1080 + 2 * SCREEN_LEFT;

/** Our phone: a silver body with side buttons, a dark rim, a notch, and the screen in it. */
function phone(language, screen, width, style) {
  const px = (share) => `${(share * width).toFixed(1)}px`;
  const button = (side, top, height) =>
    `<i class="button" style="${side}:${px(-0.012)};top:${px(top)};width:${px(0.03)};height:${px(height)};border-radius:${px(0.012)}"></i>`;
  const source = pathToFileURL(path.join(screensDir, language, `${screen}.png`)).href;
  return `<div class="phone" style="width:${px(1)};height:${px(PHONE_HEIGHT)};${style}">
    ${button("left", 0.27, 0.055)}${button("left", 0.35, 0.16)}${button("left", 0.53, 0.16)}${button("right", 0.36, 0.25)}
    <div class="body" style="border-radius:${px(0.155)}"></div>
    <div class="rim" style="inset:${px(0.02)};border-radius:${px(0.135)}"></div>
    <img src="${source}" style="left:${px(SCREEN_LEFT)};top:${px(SCREEN_LEFT)};width:${px(SCREEN_WIDTH)};border-radius:${px(0.105)}">
    <div class="notch" style="top:${px(SCREEN_LEFT - 0.004)};width:${px(0.28)};height:${px(0.05)};border-radius:0 0 ${px(0.045)} ${px(0.045)}">
      <i style="width:55%;height:${px(0.009)};border-radius:${px(0.005)}"></i>
    </div>
  </div>`;
}

/** The turned phones of the levels, as seen from the picture at [index]. */
function levelPhones(language, index) {
  const shift = (LEVELS_PICTURE - index) * WIDTH;
  const phones = LEVEL_PHONES.map(({ level, x, y }) =>
    phone(
      language,
      `level${level}`,
      LEVEL_PHONE_WIDTH,
      `left:${x - LEVEL_PHONE_WIDTH / 2}px;top:${y - (LEVEL_PHONE_WIDTH * PHONE_HEIGHT) / 2}px`
    )
  ).join("");
  return `<div class="turned" style="left:${WIDTH / 2 + shift}px;transform:rotate(${LEVEL_PHONES_TURN}deg)">${phones}</div>`;
}

function page(language, index) {
  const name = PICTURES[index];
  const captions = CAPTIONS[language];
  const nearLevels = Math.abs(index - LEVELS_PICTURE) <= 1;
  const features =
    name === "reminders" ? `<ul>${captions.features.map((f) => `<li>${escape(f)}</li>`).join("")}</ul>` : "";
  const width = 880;
  const top = name === "reminders" ? 500 : 340;
  return `<!doctype html><meta charset="utf-8"><style>
    @font-face { font-family: Roboto; font-weight: 100 900; src: url("${pathToFileURL(path.join(screensDir, "Roboto.ttf")).href}"); }
    * { margin: 0; box-sizing: border-box; }
    html, body { width: ${WIDTH}px; height: ${HEIGHT}px; overflow: hidden; }
    body { position: relative; font-family: Roboto; color: #1d1d1b;
      background: repeating-linear-gradient(135deg, #fff 0 34px, transparent 34px 68px),
        linear-gradient(#d9ecfb, #eef5ee 50%, #fcfbdc); }
    .phone, .turned, .phone > * { position: absolute; }
    .turned { top: ${HEIGHT / 2}px; width: 0; height: 0; }
    .phone { filter: drop-shadow(0 18px 30px rgba(40, 34, 28, .35)); }
    .body { inset: 0; background: linear-gradient(160deg, #f1f1f1, #dcdcdc); box-shadow: inset 0 0 3px #a9a9a9; }
    .rim, .notch { background: #1d1d1b; }
    .button { background: #d5d5d5; box-shadow: inset 0 0 2px #a0a0a0; }
    .notch { left: 50%; transform: translateX(-50%); display: flex; justify-content: center; align-items: center; }
    .notch i { background: #3a3a38; }
    .caption { position: absolute; inset: 72px 50px auto; text-align: center; text-wrap: balance;
      font-size: 66px; line-height: 1.18; font-weight: 800; paint-order: stroke; -webkit-text-stroke: 14px #fff; }
    ul { margin: 22px auto 0; width: fit-content; padding-left: 1em; text-align: left; font-size: 54px; line-height: 1.32; }
  </style><body>
    ${nearLevels ? levelPhones(language, index) : ""}
    ${name === "levels" ? "" : phone(language, name, width, `left:${(WIDTH - width) / 2}px;top:${top}px`)}
    <div class="caption">${captions[name].map(escape).join("<br>")}${features}</div>`;
}

function escape(text) {
  return text.replace(/&/g, "&amp;").replace(/</g, "&lt;");
}

/** Waits for the whole picture: Edge's launcher returns before the browser behind it has written. */
function waitForPng(png) {
  for (const end = Date.now() + 30_000; Date.now() < end;) {
    if (existsSync(png) && readFileSync(png).subarray(-8, -4).toString("latin1") === "IEND") return;
    Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 100);
  }
  throw new Error(`Edge wrote no whole ${png}`);
}

function render(language) {
  const needed = [...PICTURES.filter((name) => name !== "levels"), ...LEVEL_PHONES.map((p) => `level${p.level}`)];
  const missing = [
    path.join(screensDir, "Roboto.ttf"),
    ...needed.map((name) => path.join(screensDir, language, `${name}.png`))
  ].filter((file) => !existsSync(file));
  if (missing.length > 0) throw new Error(`capture these first:\n${[...new Set(missing)].join("\n")}`);

  const target = path.join(outDir, language);
  mkdirSync(target, { recursive: true });
  mkdirSync(workDir, { recursive: true });
  PICTURES.forEach((name, index) => {
    const html = path.join(workDir, `${name}.html`);
    const png = path.join(target, `${index + 1}-${name}.png`);
    writeFileSync(html, page(language, index));
    rmSync(png, { force: true });
    execFileSync(
      edge,
      [
        "--headless",
        "--disable-gpu",
        "--hide-scrollbars",
        "--force-device-scale-factor=1",
        "--virtual-time-budget=3000",
        `--user-data-dir=${path.join(workDir, "edge")}`,
        `--window-size=${WIDTH},${HEIGHT}`,
        `--screenshot=${png}`,
        pathToFileURL(html).href
      ],
      { stdio: "ignore" }
    );
    waitForPng(png);
    console.log(path.relative(repo, png));
  });
}

const asked = process.argv[2];
if (asked && !CAPTIONS[asked]) throw new Error(`no captions in ${asked}; give en or uk`);
for (const language of asked ? [asked] : Object.keys(CAPTIONS)) render(language);
