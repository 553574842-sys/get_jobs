const fs = require('node:fs')
const path = require('node:path')
const net = require('node:net')
const { spawn } = require('node:child_process')
const { once } = require('node:events')
const assert = require('node:assert/strict')
const root = path.resolve(__dirname, '../../..')
const executable = path.join(root, 'desktop/release/GetJobs-resume/GetJobs.exe')
const output = path.join(root, 'build/resume-desktop-check')
const delay = ms => new Promise(resolve => setTimeout(resolve, ms))
async function port() {
  const server = net.createServer().listen(0, '127.0.0.1')
  await once(server, 'listening')
  const value = server.address().port
  await new Promise(resolve => server.close(resolve))
  return value
}
async function main() {
  fs.mkdirSync(output, { recursive: true })
  const settingsFile = path.join(output, 'settings.json')
  const backendPort = await port(), debugPort = await port()
  fs.writeFileSync(settingsFile, JSON.stringify({ dataDirectory: path.join(output, 'data'), backendPort }))
  const descriptor = fs.openSync(path.join(output, 'electron.log'), 'w')
  const child = spawn(executable, [`--remote-debugging-port=${debugPort}`], { windowsHide: true, stdio: ['ignore', descriptor, descriptor],
    env: { ...process.env, GETJOBS_SMOKE_TEST: '1', GETJOBS_SETTINGS: settingsFile, PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD: '1' } })
  fs.closeSync(descriptor)
  let socket
  try {
    let target
    const deadline = Date.now() + 120_000
    while (Date.now() < deadline) {
      if (child.exitCode !== null) throw new Error('Packaged desktop exited during startup')
      try {
        const targets = await (await fetch(`http://127.0.0.1:${debugPort}/json/list`)).json()
        target = targets.find(item => item.type === 'page' && item.url.startsWith('http://127.0.0.1:'))
        if (target) break
      } catch {}
      await delay(500)
    }
    assert.ok(target, 'Packaged desktop should open its local UI')
    socket = new WebSocket(target.webSocketDebuggerUrl)
    await once(socket, 'open')
    let sequence = 0
    const pending = new Map()
    socket.addEventListener('close', () => {
      for (const handler of pending.values()) handler.reject(new Error('Desktop debugger disconnected'))
      pending.clear()
    })
    socket.addEventListener('message', event => {
      const message = JSON.parse(event.data), handler = pending.get(message.id)
      if (handler) { pending.delete(message.id); message.error ? handler.reject(new Error(JSON.stringify(message.error))) : handler.resolve(message.result) }
    })
    const command = (method, params = {}) => new Promise((resolve, reject) => {
      const id = ++sequence; pending.set(id, { resolve, reject }); socket.send(JSON.stringify({ id, method, params }))
    })
    const evaluate = async expression => {
      const result = await command('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true })
      if (result.exceptionDetails) throw new Error(JSON.stringify(result.exceptionDetails))
      return result.result.value
    }
    const origin = new URL(target.url).origin
    assert.equal((await (await fetch(origin + '/api/health')).json()).status, 'UP')
    const content = '测试候选人\n项目经历\n' + Array.from({ length: 70 }, (_, i) => `第 ${i + 1} 项：使用 SQL 处理报表，保留真实经历。`).join('\n')
    const response = await fetch(origin + '/api/resumes/documents', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ title: '桌面验证简历', content }) })
    assert.equal(response.status, 200)
    await command('Page.enable')
    await command('Page.navigate', { url: origin + '/resume' })
    const loaded = Date.now() + 30_000
    while (Date.now() < loaded && !await evaluate("Boolean(document.querySelector('#resume-content'))")) await delay(200)
    assert.equal(await evaluate("Boolean(document.querySelector('#resume-content'))"), true)
    await evaluate("[...document.querySelectorAll('button')].find(b => b.textContent === '检查 PDF 分页').click()")
    const previewDeadline = Date.now() + 60_000
    let preview
    while (Date.now() < previewDeadline) {
      preview = await evaluate("({ image:[...document.querySelectorAll('img')].find(image=>image.alt==='PDF 第 1 页' && image.complete)?.naturalWidth, text:document.body.innerText })")
      if (preview.image > 500) break
      await delay(300)
    }
    assert.ok(preview.image > 500, JSON.stringify(preview))
    assert.match(preview.text, /共 [2-9]\d* 页/)
    const screenshot = await command('Page.captureScreenshot', { format: 'png' })
    fs.writeFileSync(path.join(output, 'resume-desktop.png'), Buffer.from(screenshot.data, 'base64'))
    const report = { executable, checks: ['isolated packaged startup', 'new resume API and database tables', 'resume navigation', 'multi-page PDF preview', 'packaged Node/browser runtime'], backendPort }
    fs.writeFileSync(path.join(output, 'report.json'), JSON.stringify(report, null, 2))
    await evaluate('window.close()').catch(() => {})
    socket.close(); socket = null
    const stopDeadline = Date.now() + 25_000
    while (Date.now() < stopDeadline && child.exitCode === null) await delay(250)
    assert.equal(child.exitCode, 0, 'Desktop must close and stop its own backend')
    console.log(JSON.stringify(report))
  } finally {
    socket?.close()
    if (child.exitCode === null) {
      const killer = spawn('taskkill.exe', ['/PID', String(child.pid), '/T', '/F'], { windowsHide: true, stdio: 'ignore' })
      await once(killer, 'exit')
    }
  }
}
main().catch(error => { console.error(error); process.exitCode = 1 })
