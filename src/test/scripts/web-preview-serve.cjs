const http = require('node:http')
const fs = require('node:fs')
const path = require('node:path')

const root = path.resolve(__dirname, '../../..')
const directories = [path.join(root, 'front/public'), path.join(root, 'front/out')]
const types = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.css': 'text/css; charset=utf-8', '.svg': 'image/svg+xml', '.png': 'image/png', '.jpg': 'image/jpeg', '.ico': 'image/x-icon', '.wasm': 'application/wasm', '.ttf': 'font/ttf', '.woff2': 'font/woff2', '.json': 'application/json' }

function createPreviewServer() {
  return http.createServer((request, response) => {
    let pathname
    try { pathname = decodeURIComponent(new URL(request.url, 'http://localhost').pathname) }
    catch { response.writeHead(400).end(); return }
    if (!['GET', 'HEAD'].includes(request.method)) { response.writeHead(405).end(); return }
    if (pathname === '/') { response.writeHead(302, { Location: '/web-preview/index.html' }).end(); return }
    if (pathname.startsWith('/api/') || pathname.startsWith('/research')) {
      response.writeHead(404, { 'Content-Type': 'application/json' })
      response.end(JSON.stringify({ message: '交互预览不连接业务服务' }))
      return
    }
    const relative = pathname === '/' ? 'web-preview/index.html' : pathname.replace(/^\/+/, '')
    let file
    for (const directory of directories) {
      const candidate = path.resolve(directory, relative)
      if (!candidate.startsWith(directory + path.sep) || pathname.includes('\\') || pathname.includes('\0')) continue
      file = [candidate, candidate + '.html', path.join(candidate, 'index.html')]
        .find(name => { try { return fs.statSync(name).isFile() } catch { return false } })
      if (file) break
    }
    if (!file) { response.writeHead(404).end(); return }
    response.writeHead(200, { 'Content-Type': types[path.extname(file)] || 'application/octet-stream', 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff' })
    if (request.method === 'HEAD') response.end()
    else fs.createReadStream(file).pipe(response)
  })
}

if (require.main === module) {
  const server = createPreviewServer()
  const port = Number(process.env.GETJOBS_PREVIEW_PORT || 8787)
  server.on('error', error => { console.error(error.message); process.exitCode = 1 })
  server.listen(port, '127.0.0.1', () => console.log(`Get Jobs Web preview: http://127.0.0.1:${server.address().port}/web-preview/index.html`))
}
module.exports = { createPreviewServer }
