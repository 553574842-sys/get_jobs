const fs = require('node:fs')
const path = require('node:path')
const assert = require('node:assert/strict')

const root = path.resolve(__dirname, '../..')
const store = path.join(root, 'front/node_modules/.pnpm')
const sharpPackage = fs.readdirSync(store).find(name => name.startsWith('sharp@'))
const sharp = require(path.join(store, sharpPackage, 'node_modules/sharp'))

const squareG = '<path d="M104 24H52C34 24 24 34 24 52V76C24 94 34 104 52 104H88C98 104 104 98 104 88V58H66V74H88V88H52C44 88 40 84 40 76V52C40 44 44 40 52 40H104Z"/>'
const roundG = '<path d="M104 36L92 48C85 40 76 36 64 36C48 36 36 48 36 64C36 80 48 92 64 92C75 92 83 88 90 81V74H64V58H106V88C96 102 83 108 64 108C39 108 20 89 20 64C20 39 39 20 64 20C81 20 95 26 104 36Z"/>'
const letterJ = '<path d="M28 24H102V40H84V78C84 98 74 108 56 108C38 108 26 98 24 82L40 78C42 87 47 92 56 92C64 92 68 88 68 78V40H28Z"/>'
const monogram = `<g transform="translate(6 13) scale(.85)"><g transform="translate(-2 6) scale(.62)">${squareG}</g><g transform="translate(60 4) scale(.66)">${letterJ}</g></g>`

const concepts = [
  { id: 'a-square-g', label: 'A', name: '方形 G', shape: squareG, note: '建议方向', lines: ['简洁、稳定，适合桌面工具。', '字母与应用窗口的几何轮廓保持一致。'] },
  { id: 'b-round-g', label: 'B', name: '圆形 G', shape: roundG, note: '柔和方向', lines: ['圆形轮廓更柔和，视觉上更亲近。', '字母感更强，品牌差异需要继续推敲。'] },
  { id: 'c-gj-monogram', label: 'C', name: 'GJ 组合', shape: monogram, note: '字标方向', lines: ['同时呈现 Get Jobs 的两个首字母。', '信息更多，小尺寸下更需要简化。'] },
]

const svg = (body, color = '#1d1d1f') => `<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 128 128" fill="${color}">${body}</svg>`
const icon = (shape, inverse = false) => `<rect width="128" height="128" rx="28" fill="${inverse ? '#ffffff' : '#1d1d1f'}"/><g fill="${inverse ? '#1d1d1f' : '#ffffff'}">${shape}</g>`
const text = (x, y, value, size = 16, color = '#1d1d1f', weight = 400, extra = '') => `<text x="${x}" y="${y}" font-size="${size}" fill="${color}" font-weight="${weight}" ${extra}>${value}</text>`
const place = (body, x, y, size, color = '#1d1d1f') => `<svg x="${x}" y="${y}" width="${size}" height="${size}" viewBox="0 0 128 128" fill="${color}">${body}</svg>`

async function build() {
  const fragments = [
    '<rect width="1400" height="1010" fill="#ffffff"/>',
    text(56, 65, 'Get Jobs', 34, '#1d1d1f', 600, 'letter-spacing="-1"'),
    text(1344, 61, '单色标志草案', 15, '#636366', 400, 'text-anchor="end"'),
    '<path d="M56 104H1344M476 148V938M912 148V938" stroke="#e5e5e7"/>',
  ]
  for (let index = 0; index < concepts.length; index++) {
    const concept = concepts[index]
    const x = 56 + index * 436
    fs.writeFileSync(path.join(__dirname, `${concept.id}.svg`), svg(concept.shape))
    fs.writeFileSync(path.join(__dirname, `${concept.id}-white.svg`), svg(concept.shape, '#ffffff'))
    fs.writeFileSync(path.join(__dirname, `${concept.id}-app.svg`), svg(icon(concept.shape)))
    const png = await sharp(Buffer.from(svg(icon(concept.shape)))).png().toBuffer()
    const metadata = await sharp(png).metadata()
    assert.equal(metadata.width, 512)
    assert.equal(metadata.height, 512)
    fs.writeFileSync(path.join(__dirname, `${concept.id}-app.png`), png)
    fragments.push(
      text(x, 164, concept.label, 13, '#636366', 600),
      text(x, 204, concept.name, 26, '#1d1d1f', 600),
      text(x + 388, 201, concept.note, 13, '#636366', 400, 'text-anchor="end"'),
      place(concept.shape, x + 88, 254, 212),
      place(concept.shape, x + 32, 502, 52),
      text(x + 98, 541, 'Get Jobs', 36, '#1d1d1f', 600, 'letter-spacing="-.8"'),
      text(x + 32, 598, '应用图标', 13, '#636366'),
      place(icon(concept.shape), x + 32, 620, 96),
      `<rect x="${x + 180}" y="604" width="176" height="128" rx="12" fill="#252527"/>`,
      place(icon(concept.shape, true), x + 220, 620, 96),
      text(x + 32, 781, '小尺寸检查', 13, '#636366'),
      place(icon(concept.shape), x + 32, 818, 16),
      text(x + 57, 831, '16', 12, '#636366'),
      place(icon(concept.shape), x + 116, 814, 24),
      text(x + 149, 831, '24', 12, '#636366'),
      place(icon(concept.shape), x + 210, 802, 48),
      text(x + 270, 831, '48 px', 12, '#636366'),
      text(x + 32, 898, concept.lines[0], 14, '#636366'),
      text(x + 32, 922, concept.lines[1], 14, '#636366'),
    )
  }
  fragments.push(text(56, 982, 'Logo 本体独立于图标容器；所有方案均可单色使用。', 13, '#636366'))
  const board = `<svg xmlns="http://www.w3.org/2000/svg" width="1400" height="1010" viewBox="0 0 1400 1010"><g font-family="Segoe UI,Microsoft YaHei UI,Microsoft YaHei,sans-serif">${fragments.join('')}</g></svg>`
  fs.writeFileSync(path.join(__dirname, 'comparison.svg'), board)
  await sharp(Buffer.from(board)).png().toFile(path.join(__dirname, 'comparison.png'))
  console.log('Created 3 vector concepts and comparison.png; application assets unchanged.')
}

build().catch(error => { console.error(error); process.exitCode = 1 })
