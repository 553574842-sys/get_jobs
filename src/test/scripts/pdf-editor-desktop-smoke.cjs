const fs = require('node:fs')
const path = require('node:path')
const os = require('node:os')
const net = require('node:net')
const assert = require('node:assert/strict')
const { spawn } = require('node:child_process')
const { once } = require('node:events')
const root = path.resolve(__dirname, '../../..')
const { chromium } = require(path.join(root, 'build/patchright-driver/package/index.js'))
const executable = path.join(root, 'desktop/release/GetJobs-workbench-local/GetJobs.exe')
const output = path.join(root, 'build/pdf-editor-qa')
const isolated = fs.mkdtempSync(path.join(os.tmpdir(), 'getjobs-pdf-editor-desktop-'))
const delay = ms => new Promise(resolve => setTimeout(resolve, ms))
async function freePort() {
  const server = net.createServer().listen(0, '127.0.0.1'); await once(server, 'listening')
  const port = server.address().port; await new Promise(resolve => server.close(resolve)); return port
}
async function main() {
  const settings = path.join(isolated, 'settings.json'), backendPort = await freePort()
  fs.writeFileSync(settings, JSON.stringify({ dataDirectory: path.join(isolated, 'data'), backendPort, bossDailySuccessLimit: 0 }))
  let child, browser, page
  const origins = [], errors = []
  async function launch() {
    const debugPort = await freePort(), descriptor = fs.openSync(path.join(isolated, `desktop-${origins.length}.log`), 'w')
    child = spawn(executable, [`--remote-debugging-port=${debugPort}`], { windowsHide: true, stdio: ['ignore', descriptor, descriptor], env: { ...process.env, GETJOBS_SMOKE_TEST: '1', GETJOBS_HEADLESS_SMOKE: '1', GETJOBS_SETTINGS: settings, PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD: '1' } })
    fs.closeSync(descriptor)
    const deadline = Date.now() + 100000
    while (Date.now() < deadline) {
      if (child.exitCode !== null) throw new Error('Packaged application exited during startup')
      try {
        const targets = await (await fetch(`http://127.0.0.1:${debugPort}/json/list`)).json()
        const target = targets.find(item => item.type === 'page' && item.url.startsWith('http://127.0.0.1:'))
        if (target) {
          browser = await chromium.connectOverCDP(`http://127.0.0.1:${debugPort}`)
          page = browser.contexts()[0].pages()[0]
          page.on('pageerror', error => errors.push(error.message))
          origins.push(new URL(target.url).origin); return origins.at(-1)
        }
      } catch {}
      await delay(300)
    }
    throw new Error('Packaged startup timed out')
  }
  async function close() {
    if (child?.exitCode === null) {
      await page.evaluate(() => window.close()).catch(() => {})
      const deadline = Date.now() + 25000
      while (child.exitCode === null && Date.now() < deadline) await delay(200)
      assert.equal(child.exitCode, 0, 'Desktop must close its owned services cleanly')
    }
    await browser?.close().catch(() => {}); browser = undefined
  }
  try {
    const origin = await launch()
    assert.equal((await (await fetch(origin + '/api/health')).json()).status, 'UP')
    const created = await fetch(origin + '/api/resumes/documents', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ title: 'PDF编辑器桌面验证', content: '测试候选人\n求职意向：AI 产品经理\n教育经历\n示例大学 信息管理 2024\n项目经历\n个人项目：需求分析与原型设计。\n处理 30 份需求，覆盖 3 个使用场景。\n本段内容保持原样。' }) })
    assert.equal(created.status, 200)
    await page.goto(origin + '/resume')
    await page.getByRole('link', { name: /^自由编辑 PDF/ }).waitFor()
    await page.getByRole('button', { name: /^我的简历/ }).click()
    await page.getByText(/^资料母版 ·/).click()
    await page.getByRole('button', { name: '直接排版', exact: true }).click()
    await page.getByRole('button', { name: '自由微调 PDF', exact: true }).click()
    await page.getByRole('heading', { name: 'PDF编辑器桌面验证.pdf', exact: true }).waitFor({ timeout: 45000 })
    const text = page.locator('[data-kind="text"]').first()
    await text.click()
    await page.getByLabel('文字内容', { exact: true }).fill('桌面编辑验证')
    await page.getByRole('button', { name: '应用修改', exact: true }).click()
    await page.locator('[data-kind="text"]').and(page.getByLabel('文字：桌面编辑验证', { exact: true })).waitFor()
    await page.getByText('已暂存到本机', { exact: true }).waitFor({ timeout: 20000 })
    const stored = await (await fetch(origin + '/api/pdf-editor/draft')).json()
    fs.writeFileSync(path.join(output, 'desktop-editor-verified.pdf'), Buffer.from(stored.edited, 'base64'))
    await page.screenshot({ path: path.join(output, '07-installed-desktop.png'), fullPage: true })
    await close()
    const secondOrigin = await launch()
    assert.notEqual(secondOrigin, origin, 'Restart should exercise a different ephemeral UI origin')
    await page.goto(secondOrigin + '/resume/editor')
    await page.getByRole('button', { name: '恢复上次编辑', exact: true }).click()
    await page.locator('[data-kind="text"]').and(page.getByLabel('文字：桌面编辑验证', { exact: true })).waitFor()
    const exportSession = await page.context().newCDPSession(page)
    const exportResult = await exportSession.send('Runtime.evaluate', { awaitPromise: true, returnByValue: true, expression: `(async () => {
      let captured
      const createUrl = URL.createObjectURL
      URL.createObjectURL = value => { captured = value; return createUrl.call(URL, value) }
      const click = HTMLAnchorElement.prototype.click
      HTMLAnchorElement.prototype.click = function () { if (!this.download) click.call(this) }
      try { Array.from(document.querySelectorAll('button')).find(button => button.textContent.trim() === '导出 PDF').click() }
      finally { HTMLAnchorElement.prototype.click = click; URL.createObjectURL = createUrl }
      if (!captured) throw new Error('Export did not create a PDF download')
      const bytes = new Uint8Array(await captured.arrayBuffer())
      let binary = ''; for (let i = 0; i < bytes.length; i += 8192) binary += String.fromCharCode(...bytes.subarray(i, i + 8192))
      return btoa(binary)
    })()` })
    if (exportResult.exceptionDetails) throw new Error(JSON.stringify(exportResult.exceptionDetails))
    const exported = exportResult.result.value
    fs.writeFileSync(path.join(output, 'desktop-export-after-restart.pdf'), Buffer.from(exported, 'base64'))
    await page.getByText('已暂存到本机', { exact: true }).waitFor()
    await page.screenshot({ path: path.join(output, '08-desktop-restored.png'), fullPage: true })
    assert.deepEqual(errors, [])
    await close()
    const report = { executable, isolated, checks: ['packaged startup and real backend', 'workspace entry', 'real generated PDF handoff', 'native Chinese editing under Electron CSP', 'persistent draft', 'graceful close', 'restart on different UI origin', 'restore edited document', 'explicit PDF export after restart'], errors }
    fs.writeFileSync(path.join(output, 'desktop-results.json'), JSON.stringify(report, null, 2))
    console.log(JSON.stringify(report, null, 2))
  } catch (error) {
    if (page) { await page.screenshot({ path: path.join(output, 'desktop-failure.png'), fullPage: true }).catch(() => {}); console.error(JSON.stringify({ errors, alerts: await page.getByRole('alert').allTextContents().catch(() => []) })) }
    throw error
  } finally {
    await browser?.close().catch(() => {})
    if (child?.exitCode === null) { const kill = spawn('taskkill.exe', ['/PID', String(child.pid), '/T', '/F'], { windowsHide: true, stdio: 'ignore' }); await once(kill, 'exit') }
  }
}
main().catch(error => { console.error(error); process.exitCode = 1 })
