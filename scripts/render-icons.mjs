import sharp from "sharp";
import { readFile, mkdir } from "node:fs/promises";
import path from "node:path";

const root = process.cwd();
const source = await readFile(path.join(root, "public/regieren-crown.svg"));
const transparentSource = Buffer.from(source.toString("utf8").replace('<path fill="#050505" d="M0 0h512v512H0z"/>', ""));
const transparentLogo = await sharp(transparentSource, { density: 300 }).resize(512, 512).png().toBuffer();

await mkdir(path.join(root, "public/icons"), { recursive: true });
for (const size of [180, 192, 512]) {
  const name = size === 180 ? "apple-touch-icon.png" : `icon-${size}.png`;
  await sharp(source, { density: 300 }).resize(size, size).png().toFile(path.join(root, "public/icons", name));
}

const densities = [
  ["mdpi", 48, 108],
  ["hdpi", 72, 162],
  ["xhdpi", 96, 216],
  ["xxhdpi", 144, 324],
  ["xxxhdpi", 192, 432],
];
for (const [density, legacySize, adaptiveSize] of densities) {
  const dir = path.join(root, `android/app/src/main/res/mipmap-${density}`);
  await mkdir(dir, { recursive: true });
  const inset = Math.round(legacySize * 0.07);
  const innerSize = legacySize - inset * 2;
  const legacyLogo = await sharp(source, { density: 300 }).resize(innerSize, innerSize).png().toBuffer();
  await sharp({ create: { width: legacySize, height: legacySize, channels: 4, background: { r: 5, g: 5, b: 5, alpha: 255 } } })
    .composite([{ input: legacyLogo, gravity: "center" }]).png().toFile(path.join(dir, "ic_launcher.png"));
  const circle = Buffer.from(`<svg width="${legacySize}" height="${legacySize}"><circle cx="${legacySize / 2}" cy="${legacySize / 2}" r="${legacySize / 2}" fill="#050505"/></svg>`);
  await sharp(circle).composite([{ input: legacyLogo, gravity: "center" }]).png().toFile(path.join(dir, "ic_launcher_round.png"));
  const foregroundSize = Math.round(adaptiveSize * 0.72);
  const foreground = await sharp(transparentLogo).resize(foregroundSize, foregroundSize).png().toBuffer();
  await sharp({ create: { width: adaptiveSize, height: adaptiveSize, channels: 4, background: { r: 0, g: 0, b: 0, alpha: 0 } } })
    .composite([{ input: foreground, gravity: "center" }])
    .png().toFile(path.join(dir, "ic_launcher_foreground.png"));
}
console.log("Rendered Regieren AI web icons and Android launcher assets.");
