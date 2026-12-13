const fs = require('node:fs')
const path = require('node:path')
const { createRequire } = require('node:module')
const root = path.resolve(__dirname, '../..')
const sharp = createRequire(require.resolve('next/package.json', { paths: [path.join(root, 'front')] }))('sharp')

async function main() {
  const output = path.join(__dirname, 'outputs')
  fs.mkdirSync(path.join(output, 'fit_iterations'), { recursive: true })
  const source = path.join(root, 'design/logo-concepts/nonletter-v2/opportunity.png')
  const svg = fs.readFileSync(path.join(root, 'front/public/logo.svg'), 'utf8')
    .replace('viewBox="250 245 754 754"', 'viewBox="0 0 1254 1254"').replace('fill="currentColor"', 'fill="#000"')
  const { data: mask } = await sharp(Buffer.from(svg)).resize(1254, 1254).ensureAlpha().raw().toBuffer({ resolveWithObject: true })
  const { data: original } = await sharp(source).ensureAlpha().raw().toBuffer({ resolveWithObject: true })
  const overlay = Buffer.from(original)
  let intersection = 0, union = 0, sourceOnly = 0, renderOnly = 0
  for (let pixel = 0; pixel < 1254 * 1254; pixel++) {
    const index = pixel * 4
    const ink = original[index] < 128
    const vector = mask[index + 3] >= 128
    if (ink && vector) intersection++
    if (ink || vector) union++
    if (ink && !vector) sourceOnly++
    if (!ink && vector) renderOnly++
    const alpha = mask[index + 3] / 255 * .5
    overlay[index] = Math.round(original[index] * (1 - alpha))
    overlay[index + 1] = Math.round(original[index + 1] * (1 - alpha) + 210 * alpha)
    overlay[index + 2] = Math.round(original[index + 2] * (1 - alpha) + 235 * alpha)
  }
  await sharp(Buffer.from(svg)).resize(1254).flatten({ background: '#fff' }).png().toFile(path.join(output, 'final_render.png'))
  await sharp(overlay, { raw: { width: 1254, height: 1254, channels: 4 } }).png().toFile(path.join(output, 'fit_iterations/01_overlay.png'))
  await sharp(Buffer.from(svg)).resize(2508).extract({ left: 680, top: 560, width: 1160, height: 1400 }).flatten({ background: '#fff' }).png().toFile(path.join(output, 'smoothness.png'))
  const panels = await Promise.all([source, path.join(output, 'fit_iterations/01_overlay.png'), path.join(output, 'final_render.png')].map(input => sharp(input).resize(400).png().toBuffer()))
  await sharp({ create: { width: 1200, height: 400, channels: 4, background: '#fff' } }).composite(panels.map((input, i) => ({ input, left: i * 400, top: 0 }))).png().toFile(path.join(output, 'overlay_progress_strip.png'))
  const metrics = { iteration: 1, iou: intersection / union, sourceOnly, renderOnly, parts: 2, method: 'Two smooth paths; original silhouette retained; raster texture removed.' }
  fs.writeFileSync(path.join(output, 'fit_metrics.json'), JSON.stringify(metrics, null, 2) + '\n')
  console.log(metrics)
}
main().catch(error => { console.error(error); process.exitCode = 1 })
