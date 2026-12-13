const assert = require('node:assert/strict')
const fs = require('node:fs/promises')
const nativeFs = require('node:fs')
const path = require('node:path')
const os = require('node:os')
const crypto = require('node:crypto')
const { spawn } = require('node:child_process')
const { once } = require('node:events')
const root = path.resolve(__dirname, '../../..')
const { startWeb, freePort } = require(path.join(root, 'desktop/web.cjs'))
const { backendRuntime, initializeDataDirectory, isBackendHealthy } = require(path.join(root, 'desktop/runtime.cjs'))
const { chromium } = require(path.join(root, 'build/patchright-driver/package/index.js'))
const output = path.join(root, 'build/local-upload-qa')
const draftKey = 'getjobs.resume.draft.v1'
const original = '虚构上传验收（不用于求职）\n教育经历\n测试大学 2024\n项目经历\n原始贡献与指标须完整保留。'

async function main() {
  await fs.mkdir(output, { recursive: true })
  const directory = await fs.mkdtemp(path.join(os.tmpdir(), 'getjobs-upload-'))
  const resources = path.join(root, 'desktop/release/GetJobs-workbench-local/resources')
  const runtime = backendRuntime(resources), checks = [], errors = [], starts = []
  let java, server, browser, page
  const check = async (name, action) => { await action(); checks.push(name); console.log('PASS ' + name) }
  try {
    initializeDataDirectory(directory, path.join(resources, 'backend/getjobs.db.template'))
    const port = await freePort(), log = nativeFs.openSync(path.join(directory, 'backend.log'), 'a')
    java = spawn(runtime.java, ['-Dfile.encoding=UTF-8', '-Dgetjobs.smoke-test=true', '-Dgetjobs.open-browser=false', '-Dgetjobs.desktop=true', '-Dplaywright.cli.dir=' + path.join(resources, 'backend/patchright-driver'), '-jar', path.join(root, 'build/libs/get_jobs-2.0.1.jar'), '--server.address=127.0.0.1', '--server.port=' + port], { cwd: directory, windowsHide: true, stdio: ['pipe', log, log], env: { ...process.env, PLAYWRIGHT_NODEJS_PATH: runtime.node } })
    nativeFs.closeSync(log); java.stdin.on('error', () => {})
    const deadline = Date.now() + 90000
    while (!await isBackendHealthy('http://127.0.0.1:' + port)) { if (java.exitCode !== null || Date.now() > deadline) throw new Error('Isolated backend failed: ' + directory); await new Promise(resolve => setTimeout(resolve, 300)) }
    server = await startWeb({ dataDirectory: directory, backendPort: port, uiPort: 0, research: false, smoke: true, uiDirectory: path.join(root, 'build/local-upload-ui-stage') })
    const api = async (url, body) => { const response = await fetch(server.origin + url, body === undefined ? {} : { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }); if (!response.ok) throw new Error(await response.text()); return response.json() }
    browser = await chromium.launch({ channel: 'msedge', headless: true })
    page = await browser.newPage({ viewport: { width: 1440, height: 1000 } })
    page.on('pageerror', error => errors.push(error.message)); page.on('dialog', dialog => dialog.accept())
    await page.route('**/api/*/start', route => { starts.push(route.request().url()); return route.abort() })
    const input = () => page.getByLabel('本地上传简历', { exact: true })
    const upload = async (name, body, mimeType = 'text/plain') => { await input().setInputFiles({ name, mimeType, buffer: Buffer.isBuffer(body) ? body : Buffer.from(body) }); await page.getByRole('status').filter({ hasText: '已上传：' + name }).waitFor() }
    const localDraft = { documentId: '', title: '未保存草稿（虚构测试）', content: '当前原稿内容不得被上传覆盖。', revision: 0, jobTitle: '产品经理', jobDescription: '', targetText: '产品经理', inputKind: 'notes', step: 1 }
    await page.goto(server.origin)
    await page.getByRole('button', { name: '本地上传', exact: true }).waitFor()
    await page.evaluate(({ key, draft }) => localStorage.setItem(key, JSON.stringify(draft)), { key: draftKey, draft: localDraft })
    const draftBefore = await page.evaluate(key => localStorage.getItem(key), draftKey)
    let pdf, pdfArtifact
    await check('Homepage picker imports TXT and Markdown as exact editable source documents', async () => {
      const chooser = page.waitForEvent('filechooser'); await page.getByRole('button', { name: '本地上传', exact: true }).click(); await (await chooser).setFiles({ name: '本地原稿.txt', mimeType: 'text/plain', buffer: Buffer.from(original) }); await page.getByRole('status').filter({ hasText: '已上传：本地原稿.txt' }).waitFor()
      await upload('Markdown原稿.markdown', original)
      const documents = (await api('/api/resumes')).documents
      assert.equal(documents.length, 2); assert.ok(documents.every(item => item.content === original))
      assert.ok(documents.some(item => item.title === '本地原稿'))
    })
    await check('DOCX upload extracts real Word text and preserves names and sections', async () => {
      await upload('上传验收.docx', await fs.readFile(path.join(root, 'src/test/fixtures/local-upload.docx')), 'application/vnd.openxmlformats-officedocument.wordprocessingml.document')
      const document = (await api('/api/resumes')).documents.find(item => item.title === '上传验收')
      assert.ok(document); assert.match(document.content, /测试大学 2024/); assert.match(document.content, /原始贡献与指标须完整保留/)
    })
    await check('PDF upload stores original bytes and survives a reload in the library', async () => {
      const document = (await api('/api/resumes')).documents[0]
      pdf = Buffer.from(await (await fetch(server.origin + '/api/resumes/documents/' + document.id + '/pdf')).arrayBuffer())
      await upload('上传原稿.pdf', pdf, 'application/pdf')
      pdfArtifact = (await api('/api/resumes/artifacts'))[0]
      assert.equal(pdfArtifact.sha256, crypto.createHash('sha256').update(pdf).digest('hex'))
      const stored = Buffer.from(await (await fetch(server.origin + '/api/resumes/artifacts/' + pdfArtifact.id + '/pdf')).arrayBuffer())
      assert.ok(stored.equals(pdf)); await page.reload()
      await page.getByRole('link').filter({ has: page.getByRole('heading', { name: '上传原稿.pdf', exact: true }) }).waitFor()
      assert.equal(await page.evaluate(key => localStorage.getItem(key), draftKey), draftBefore)
      await page.screenshot({ path: path.join(output, '01-upload-library.png'), fullPage: true })
    })
    await check('Dragging a local file uploads it and hides the drop overlay', async () => {
      const transfer = await page.evaluateHandle(text => { const data = new DataTransfer(); data.items.add(new File([text], '拖拽简历.md', { type: 'text/markdown' })); return data }, original)
      const area = page.locator('.flow-home-upload')
      await area.dispatchEvent('dragenter', { dataTransfer: transfer }); await page.getByText('松开以上传简历', { exact: true }).waitFor()
      await area.dispatchEvent('drop', { dataTransfer: transfer }); await transfer.dispose()
      await page.getByRole('status').filter({ hasText: '已上传：拖拽简历.md' }).waitFor()
      assert.equal(await page.getByText('松开以上传简历', { exact: true }).count(), 0)
      assert.equal((await api('/api/resumes')).documents.find(item => item.title === '拖拽简历').content, original)
    })
    await check('Unsupported, empty and oversized files do not change documents or the active draft', async () => {
      const before = JSON.stringify(await api('/api/resumes'))
      for (const file of [{ name: '旧版.doc', buffer: Buffer.from('invalid') }, { name: '空文件.txt', buffer: Buffer.alloc(0) }, { name: '超限.pdf', buffer: Buffer.alloc(5 * 1024 * 1024 + 1) }]) {
        await input().setInputFiles({ mimeType: 'application/octet-stream', ...file }); await page.locator('.web-notice[role=alert]').waitFor()
      }
      assert.equal(JSON.stringify(await api('/api/resumes')), before)
      assert.equal(await page.evaluate(key => localStorage.getItem(key), draftKey), draftBefore)
    })
    await check('A failed upload reports an error and permits retrying the same file', async () => {
      await page.route('**/api/resumes/import', route => route.fulfill({ status: 503, json: { message: '隔离测试：暂时无法导入' } }))
      await input().setInputFiles({ name: '重试原稿.txt', mimeType: 'text/plain', buffer: Buffer.from(original) })
      await page.getByRole('alert').filter({ hasText: '隔离测试：暂时无法导入' }).waitFor()
      await page.unroute('**/api/resumes/import'); await upload('重试原稿.txt', original)
    })
    await check('An uploaded PDF can be extracted for optimization while the original file remains intact', async () => {
      await page.goto(server.origin + '/resume?artifact=' + pdfArtifact.id)
      await page.getByRole('button', { name: '提取文字并优化', exact: true }).click()
      await page.getByLabel('目标岗位或 JD', { exact: true }).waitFor(); await page.waitForURL(server.origin + '/resume')
      await page.getByRole('button', { name: '编辑', exact: true }).click()
      assert.match(await page.getByLabel('实际经历', { exact: true }).inputValue(), /虚构上传验收/)
      assert.equal((await api('/api/resumes/artifacts/' + pdfArtifact.id)).sha256, pdfArtifact.sha256)
    })
    await check('The upload button remains accessible on mobile and in a populated library', async () => {
      await page.goto(server.origin); await page.setViewportSize({ width: 390, height: 844 })
      await page.getByRole('button', { name: '本地上传', exact: true }).waitFor()
      assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1))
      await page.screenshot({ path: path.join(output, '02-upload-mobile.png'), fullPage: true })
    })
    assert.deepEqual(errors, []); assert.deepEqual(starts, [])
    await fs.writeFile(path.join(output, 'results.json'), JSON.stringify({ checks, errors, startedApplications: starts, scope: 'Actual isolated database, imports and immutable PDF storage; no AI generation or platform task started.', directory }, null, 2))
    console.log(JSON.stringify({ checks: checks.length, errors: errors.length, output }))
  } catch (error) { if (page) await page.screenshot({ path: path.join(output, 'failure.png'), fullPage: true }).catch(() => {}); console.log('Isolated backend log: ' + directory); throw error }
  finally {
    if (browser) await browser.close(); if (server) await server.close()
    if (java && java.exitCode === null) { const closed = once(java, 'exit'); java.stdin.end(); const timer = setTimeout(() => java.kill(), 12000); await closed; clearTimeout(timer) }
  }
}
main().catch(error => { console.error(error); process.exitCode = 1 })
