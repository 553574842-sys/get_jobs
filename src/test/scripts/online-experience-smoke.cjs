const assert = require('node:assert/strict')
const { once } = require('node:events')
const fs = require('node:fs/promises')
const http = require('node:http')
const path = require('node:path')
const root = path.resolve(__dirname, '../../..')
const { createUiServer } = require(path.join(root, 'desktop/runtime.cjs'))
const { chromium } = require(path.join(root, 'build/patchright-driver/package/index.js'))

const assets = path.resolve(process.argv[2] || path.join(root, 'front/build/online-experience-platforms-ui'))
const evidence = path.resolve(process.argv[3] || path.join(root, 'build/online-experience-platforms-qa'))
const original = [
  '项目经历',
  '库存分析｜个人项目',
  '- 整理原始记录',
  '项目角色：项目成员',
  '2024-01 至 2024-03',
  '',
  '流程模拟｜独立模拟项目',
  '- 保留独立模拟标识',
  '项目角色：项目成员',
  '2024-04 至 2024-05',
  '教育经历',
  '隔离大学',
].join('\n')
const document = {
  id: 'isolated-source', title: '隔离测试简历', content: original, kind: 'MASTER', revision: 1,
  updatedAt: '2026-01-01T00:00:00Z', createdAt: '2026-01-01T00:00:00Z',
}
const changes = []
const online = '/api/resumes/online-experience/'

const backend = http.createServer(async (request, response) => {
  const uri = new URL(request.url, 'http://localhost')
  let data = {}
  if (uri.pathname === '/api/resumes') data = { documents: [document], reviews: [] }
  if (uri.pathname === '/api/resumes/artifacts') data = []
  if (uri.pathname === online + 'platforms') {
    data = [
      { id: 'boss', name: 'BOSS直聘', status: 'trial', message: '已接入试用。真实保存待验证。' },
      { id: 'liepin', name: '猎聘', status: 'edit_trial', message: '已有条目的描述更新试用。' },
      { id: '51job', name: '51job', status: 'edit_trial', message: '已有条目的描述更新试用。' },
      { id: 'zhilian', name: '智联招聘', status: 'edit_trial', message: '支持已有条目的描述和实习标记更新试用。' },
      { id: 'linkedin', name: 'LinkedIn', status: 'unverified', message: '个人档案待验证。', url: 'https://www.linkedin.com/login/' },
    ]
  }
  if (request.method === 'POST' && uri.pathname.startsWith(online)) {
    const buffers = []
    for await (const chunk of request) buffers.push(chunk)
    const input = JSON.parse(Buffer.concat(buffers))
    changes.push({ path: uri.pathname, input, header: request.headers['x-getjobs-online-experience'] })
    if (uri.pathname.endsWith('/preview')) {
      const after = input.entries[0].entry
      const before = { id: 'project:10', entry: { ...after, description: '网站上的原文' } }
      data = { status: 'ready', token: input.platform === 'boss' ? 'isolation-token' : input.platform + '-token',
        resumeLabel: input.platform === 'boss' ? null : '当前网站简历',
        existing: [before], changes: [{ index: 0, action: 'UPDATE', before, after }] }
    } else if (uri.pathname.endsWith('/connect')) {
      data = { status: 'login_required', message: '请在已打开的浏览器登录，再重新检查。' }
    } else if (uri.pathname.endsWith('/stage')) data = { status: 'ready_to_save', message: '表单已与预览核对。', fields: [] }
    else if (uri.pathname.endsWith('/save')) data = { status: 'verified', message: '网站保存成功，回读一致。', fields: [] }
    else data = { status: 'cancelled', message: '已关闭本次填写。', fields: [] }
  }
  response.writeHead(200, { 'Content-Type': 'application/json; charset=UTF-8' })
  response.end(JSON.stringify(data))
})

async function main() {
  await fs.mkdir(evidence, { recursive: true })
  backend.listen(0, '127.0.0.1')
  await once(backend, 'listening')
  const server = createUiServer(assets, 'http://127.0.0.1:' + backend.address().port)
  server.listen(0, '127.0.0.1')
  await once(server, 'listening')
  const origin = 'http://127.0.0.1:' + server.address().port
  let browser
  try {
    browser = await chromium.launch({ channel: 'chrome', headless: true })
    const page = await browser.newPage({ viewport: { width: 1280, height: 850 } })
    const errors = []
    page.on('pageerror', error => errors.push(error.message))
    await page.route('**/*', route => route.request().url().startsWith(origin + '/') ? route.continue() : route.abort())
    await page.goto(origin + '/resume')
    await page.getByRole('button', { name: '在线经历', exact: true }).click()
    let panel = page.getByRole('dialog', { name: '招聘网站在线经历', exact: true })
    await panel.getByLabel('平台').selectOption('zhilian')
    await panel.getByRole('button', { name: '打开网站', exact: true }).click()
    await panel.getByText('请在已打开的浏览器登录，再重新检查。', { exact: true }).waitFor()
    for (const platform of ['liepin', 'zhilian']) {
      await panel.getByLabel('平台').selectOption(platform)
      await panel.getByLabel('经历来源').selectOption(document.id)
      await panel.getByRole('checkbox', { name: '库存分析', exact: true }).check()
      await panel.getByRole('button', { name: '读取网站并预览（1）' }).click()
      await panel.getByText('当前简历 · 当前网站简历', { exact: true }).waitFor()
      assert.equal(await panel.getByText('网站上的原文', { exact: true }).count(), 1)
      await panel.getByRole('button', { name: '填写此项', exact: true }).click()
      await panel.getByRole('checkbox', { name: '我已核对这条变更，同意保存到真实网站。', exact: true }).waitFor()
      assert.equal(await panel.getByRole('button', { name: '保存并核对', exact: true }).isEnabled(), false)
      assert.equal(changes.filter(event => event.path.endsWith('/save')).length, 0)
      await page.screenshot({ path: path.join(evidence, platform + '-authorization.png') })
      await panel.getByRole('button', { name: '取消本次填写', exact: true }).click()
    }
    await panel.getByLabel('平台').selectOption('boss')
    await panel.getByLabel('经历来源').selectOption(document.id)
    await panel.getByRole('checkbox', { name: '库存分析', exact: true }).check()
    assert.equal(await panel.getByRole('checkbox', { name: '流程模拟 · 模拟', exact: true }).isChecked(), false)
    await panel.getByRole('button', { name: '读取网站并预览（1）' }).click()
    await panel.getByRole('heading', { name: '预览变更', exact: true }).waitFor()
    const bossPreview = changes.find(event => event.path.endsWith('/preview') && event.input.platform === 'boss')
    assert.equal(bossPreview.header, '1')
    assert.deepEqual(bossPreview.input.entries.map(item => item.entry), [{
      kind: 'PROJECT', name: '库存分析', role: '项目成员', start: '2024-01', end: '2024-03',
      description: '- 整理原始记录', achievement: '', industry: '', simulated: false,
    }])
    assert.equal(await panel.getByText('网站上的原文', { exact: true }).count(), 1)
    await page.screenshot({ path: path.join(evidence, 'preview.png') })
    await panel.getByRole('button', { name: '填写此项', exact: true }).click()
    await panel.getByRole('checkbox', { name: '我已核对这条变更，同意保存到真实网站。', exact: true }).waitFor()
    const save = panel.getByRole('button', { name: '保存并核对', exact: true })
    assert.equal(await save.isEnabled(), false)
    assert.equal(changes.filter(event => event.path.endsWith('/save')).length, 0)
    await panel.getByRole('checkbox', { name: '我已核对这条变更，同意保存到真实网站。', exact: true }).check()
    await save.click()
    await panel.getByText('网站保存成功，回读一致。', { exact: false }).waitFor()
    assert.equal(changes.filter(event => event.path.endsWith('/save')).length, 1)
    assert.deepEqual(changes.at(-1).input, { token: 'isolation-token', index: 0 })
    await panel.getByLabel('平台').selectOption('51job')
    await panel.getByRole('checkbox', { name: '库存分析', exact: true }).check()
    await panel.getByRole('button', { name: '读取网站并预览（1）' }).click()
    await panel.getByText('当前简历 · 当前网站简历', { exact: true }).waitFor()
    await panel.getByRole('button', { name: '填写此项', exact: true }).click()
    const authorize51 = panel.getByRole('checkbox', { name: '我已核对这条变更，同意保存到真实网站。', exact: true })
    await authorize51.waitFor()
    assert.equal(await authorize51.isChecked(), false)
    assert.equal(await save.isEnabled(), false)
    assert.equal(changes.filter(event => event.path.endsWith('/save')).length, 1)
    await page.screenshot({ path: path.join(evidence, '51job-authorization.png') })
    await panel.getByRole('button', { name: '取消本次填写', exact: true }).click()
    await page.setViewportSize({ width: 390, height: 844 })
    await panel.getByRole('button', { name: '在线经历说明', exact: true }).click()
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true)
    await panel.getByRole('button', { name: '关闭在线经历说明', exact: true }).click()
    await page.screenshot({ path: path.join(evidence, 'mobile.png') })
    assert.deepEqual(errors, [])
    console.log('PASS: portal login indication, partial selection, all four approval gates and mobile layout.')
  } finally {
    if (browser) await browser.close()
    server.closeAllConnections()
    backend.closeAllConnections()
    await Promise.all([new Promise(resolve => server.close(resolve)), new Promise(resolve => backend.close(resolve))])
  }
}

main().catch(error => { console.error(error); process.exitCode = 1 })
