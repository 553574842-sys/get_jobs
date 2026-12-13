const assert = require('node:assert/strict')
const fs = require('node:fs/promises')
const path = require('node:path')
const http = require('node:http')
const { once } = require('node:events')
const root = path.resolve(__dirname, '../../..')
const { chromium } = require(path.join(root, 'build/patchright-driver/package/index.js'))
const { createUiServer } = require(path.join(root, 'desktop/runtime.cjs'))
const output = path.join(root, 'build/pdf-editor-qa')
const sources = [
  { name: 'native-latex', file: 'C:/Users/55357/OneDrive/文档/ChatGPT/CV/outputs/resume-workspace-20261109-001456/input/accepted-resume.pdf', text: true },
  { name: 'rotated-cropped', file: path.join(output, 'source-rotated-cropped.pdf'), text: true },
  { name: 'scan', file: path.join(output, 'source-scan.pdf'), text: false },
]
async function main() {
  const backend = http.createServer((_request, response) => { response.setHeader('Content-Type', 'application/json'); response.end('{"status":"UP","documents":[],"reviews":[]}') })
  backend.listen(0, '127.0.0.1'); await once(backend, 'listening')
  const server = createUiServer(path.join(root, 'front/out'), `http://127.0.0.1:${backend.address().port}`, undefined, path.join(output, 'compat-data'))
  server.listen(0, '127.0.0.1'); await once(server, 'listening')
  const origin = `http://127.0.0.1:${server.address().port}`
  let browser, page
  const results = [], errors = []
  try {
    browser = await chromium.launch({ channel: 'msedge', headless: true })
    page = await browser.newPage({ viewport: { width: 1580, height: 1050 }, acceptDownloads: true })
    page.on('pageerror', error => errors.push(error.message))
    const upload = page.getByLabel('打开原稿 PDF', { exact: true })
    const getObject = label => page.locator('[data-object]').and(page.getByLabel(label, { exact: true })).first()
    async function save(name) {
      const pending = page.waitForEvent('download')
      await page.getByRole('button', { name: '导出 PDF', exact: true }).click()
      await (await pending).saveAs(path.join(output, name))
    }
    for (const source of sources) {
      await page.goto(origin + '/resume/editor')
      await upload.setInputFiles(source.file)
      await page.locator('[data-object]').first().waitFor({ timeout: 30000 })
      const counts = await page.locator('[data-object]').evaluateAll(nodes => nodes.reduce((out, node) => { const key = node.getAttribute('data-kind'); out[key] = (out[key] || 0) + 1; return out }, {}))
      if (source.text) {
        assert.ok(counts.text > 0, `${source.name}: native text objects expected`)
        const label = await page.locator('[data-kind="text"]').evaluateAll(nodes => {
          const candidate = nodes.find(n => n.getAttribute('aria-label').length > 10 && Math.max(n.getBoundingClientRect().width, n.getBoundingClientRect().height) > 40) || nodes[0]
          return candidate.getAttribute('aria-label')
        })
        await getObject(label).click()
        const x = Number(await page.getByLabel('X (mm)', { exact: true }).inputValue())
        await page.getByLabel('X (mm)', { exact: true }).fill(String(x + 2))
        await page.getByRole('button', { name: '应用修改', exact: true }).click()
        await page.getByText('应用修改完成。', { exact: true }).waitFor()
        await save(`${source.name}-moved.pdf`)
        await getObject(label).click()
        await page.getByLabel('文字内容', { exact: true }).fill('格式验证')
        await page.getByRole('button', { name: '应用修改', exact: true }).click()
        await getObject('文字：格式验证').waitFor({ timeout: 10000 })
        await save(`${source.name}-edited.pdf`)
        await page.getByText('已暂存到本机', { exact: true }).waitFor()
        await page.screenshot({ path: path.join(output, `${source.name}-edited.png`), fullPage: true })
        await upload.setInputFiles(path.join(output, `${source.name}-edited.pdf`))
        await getObject('文字：格式验证').waitFor()
        await getObject('文字：格式验证').click()
        results.push({ source: source.name, counts, moved: true, replacedChinese: true, reopened: true })
      } else {
        assert.equal(counts.text || 0, 0)
        assert.ok(counts.image > 0)
        await page.getByText(/这一页未检测到可编辑文字/).waitFor()
        await page.locator('[data-kind="image"]').first().click()
        await page.getByLabel('X (mm)', { exact: true }).fill('2')
        await page.getByRole('button', { name: '应用修改', exact: true }).click()
        await page.getByText('应用修改完成。', { exact: true }).waitFor()
        await save('scan-moved.pdf')
        results.push({ source: source.name, counts, imageMoves: true, noFabricatedText: true })
      }
    }
    // Exercise the explicit generated-PDF handoff without any model or job-platform writes.
    const sourceBytes = await fs.readFile(path.join(output, 'source-chinese.pdf'))
    const prepared = { name: '岗位简历集成验证.pdf', original: sourceBytes.toString('base64'), edited: sourceBytes.toString('base64'), updatedAt: Date.now(), page: 0 }
    const response = await page.request.put(origin + '/api/pdf-editor/draft', { headers: { Origin: origin }, data: prepared })
    assert.equal(response.status(), 200)
    await page.goto(origin + '/resume/editor?open=prepared')
    await page.getByRole('heading', { name: prepared.name, exact: true }).waitFor()
    await getObject('文字：教育经历').click()
    await page.screenshot({ path: path.join(output, '05-workbench-preview.png'), fullPage: true })
    await page.getByRole('button', { name: '切换到深色' }).click()
    await page.screenshot({ path: path.join(output, '06-dark.png'), fullPage: true })
    results.push({ source: 'generated-pdf-handoff', opened: true, inspector: true, darkTheme: true })
    assert.deepEqual(errors, [])
    await fs.writeFile(path.join(output, 'compat-results.json'), JSON.stringify({ results, errors }, null, 2))
    console.log(JSON.stringify({ results, errors }, null, 2))
  } catch (error) {
    if (page) { await page.screenshot({ path: path.join(output, 'compat-failure.png'), fullPage: true }); console.error(JSON.stringify({ results, errors, alerts: await page.getByRole('alert').allTextContents() })) }
    throw error
  } finally { if (browser) await browser.close(); server.closeAllConnections(); server.close(); backend.closeAllConnections(); backend.close() }
}
main().catch(error => { console.error(error); process.exitCode = 1 })
