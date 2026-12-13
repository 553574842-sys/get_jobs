const assert = require('node:assert/strict')
const fs = require('node:fs/promises')
const path = require('node:path')
const os = require('node:os')
const { once } = require('node:events')
const root = path.resolve(__dirname, '../../..')
const release = path.join(root, 'desktop/release/GetJobs-workbench-local/resources')
const { startResearch } = require(path.join(release, 'app/research.cjs'))
const { createUiServer } = require(path.join(release, 'app/runtime.cjs'))
const { resolveCodex } = require(path.join(root, 'desktop/codex.cjs'))
process.env.GETJOBS_COMPANY_DIRECTORY ||= path.join(root, 'companies-house-export')

async function main() {
  const directory = await fs.mkdtemp(path.join(os.tmpdir(), 'getjobs-packaged-research-'))
  const checks = []
  let research, server
  try {
    for (const name of ['panel.py','research.py','company_directory.py','reference_material.json']) await fs.access(path.join(release,'research',name))
    await assert.rejects(fs.access(path.join(release,'research','预建资料库.json')))
    checks.push('Packaged research modules use the external Companies House export')
    research = await startResearch(release, directory, resolveCodex())
    server = createUiServer(path.join(release,'ui'), 'http://127.0.0.1:1', research.origin)
    server.listen(0,'127.0.0.1');await once(server,'listening')
    const origin = 'http://127.0.0.1:'+server.address().port
    const query = new URLSearchParams({role:'会计',country:'英国',city:'伦敦',start:'2024-09',end:'2025-09',company_size:'any'})
    const response = await fetch(origin+'/research/candidates?'+query)
    assert.equal(response.status,200)
    const candidates = await response.json()
    assert.ok(candidates.total > 55)
    assert.equal(candidates.companies.length, 100)
    assert.ok(candidates.companies.every(company => company.score > 0 && !('projects' in company)))
    checks.push('Bundled embedded Python starts and serves local candidates through the same-origin UI proxy')
    const invalid = await fetch(origin+'/research/candidates?start=bad&end=2026-11')
    assert.equal(invalid.status,400)
    assert.equal((await fetch(origin+'/experience.html')).status,200)
    checks.push('Invalid filters fail with a real error; the full research UI is served from the installed assets')
    const result = {checks,candidateCompanies:candidates.companies.length,errors:[]}
    console.log(JSON.stringify(result,null,2))
  } finally {
    if(server){server.closeAllConnections();await new Promise(resolve=>server.close(resolve))}
    if(research)await research.close()
  }
}
main().catch(error=>{console.error(error);process.exitCode=1})
