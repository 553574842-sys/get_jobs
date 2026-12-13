const assert = require('node:assert/strict')
const fs = require('node:fs/promises')
const path = require('node:path')
const os = require('node:os')
const {startWeb, freePort} = require('../../../desktop/web.cjs')

async function main() {
  const output = 'C:/Users/55357/OneDrive/文档/ChatGPT/CV/outputs/GetJobs-经历生成实测-20261122'
  const research = JSON.parse(await fs.readFile(path.join(output,'企业自动研究结果.json'),'utf8'))
  const handoff = research.handoffs.find(item => item.envelope)
  assert.ok(handoff, 'The live research must yield a reviewed signed candidate')
  const input = JSON.parse(await fs.readFile(path.join(output,'02-synthesia/输入材料.json'),'utf8'))
  const markdown = await fs.readFile(path.join(output,'02-synthesia/模型生成.md'),'utf8')
  const directory = await fs.mkdtemp(path.join(os.tmpdir(),'getjobs-research-compose-'))
  const server = await startWeb({dataDirectory:directory,backendPort:await freePort(),uiPort:0,research:false,smoke:true})
  async function api(route, data, method='POST') {
    const response = await fetch(server.origin+'/api/resumes'+route, data === undefined ? {} : {method,headers:{'Content-Type':'application/json'},body:JSON.stringify(data)})
    const body = await response.json()
    assert.equal(response.status,200,route+': '+JSON.stringify(body))
    return body
  }
  try {
    const checked = await api('/experience/validate',{title:'合成基底',markdown,experience:input.experience})
    const source = await api('/documents',{title:'独立模拟整合验收（非本人简历）',content:checked.content,revision:0})
    const layout = {template:'reference-01',fontSize:10.5,lineHeight:1.6}
    await api('/documents/'+source.id+'/layout',layout,'PUT')
    const envelope = typeof handoff.envelope==='string' ? handoff.envelope : JSON.stringify(handoff.envelope)
    const draft = await api('/research-case',{markdown:envelope,jobDescription:input.jd})
    assert.equal(draft.work.length,4)
    assert.match(draft.heading,/独立模拟/)
    assert.match(draft.heading,/causaLens/)
    assert.ok(draft.work.every(item=>!/^以独立模拟|^假设|^逐步/.test(item.body)))
    const version = await api('/research-draft/resume',{draftId:draft.id,revision:draft.revision,sourceId:source.id,sourceRevision:source.revision,items:[0,1,2,3]})
    assert.ok(version.content.includes('门槛90%') && version.content.includes('门槛95%'))
    assert.match(version.content,/拟制作|拟交付/)
    assert.deepEqual(await api('/documents/'+version.id+'/layout'),layout)
    const state = await api('')
    assert.equal(state.documents.find(item=>item.id===source.id).content,source.content)
    const report = await api('/project-quality',{content:version.content})
    assert.equal(report.passed,true)
    assert.equal(report.projects.length,3)
    const artifact = await api('/documents/'+version.id+'/artifact',{revision:version.revision,layout})
    const pdfResponse = await fetch(server.origin+'/api/resumes/artifacts/'+artifact.id+'/pdf')
    const bytes = Buffer.from(await pdfResponse.arrayBuffer())
    assert.equal(bytes.subarray(0,4).toString(),'%PDF')
    await fs.writeFile(path.join(output,'企业研究_独立模拟整合测试.pdf'),bytes)
    await fs.writeFile(path.join(output,'企业研究_实际整合正文.md'),version.content)
    const forged = JSON.parse(envelope)
    const payload = JSON.parse(Buffer.from(forged.payload,'base64').toString('utf8'))
    payload.project='未经过原签名的替换项目'
    forged.payload=Buffer.from(JSON.stringify(payload)).toString('base64')
    const invalid = await fetch(server.origin+'/api/resumes/research-case',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({markdown:JSON.stringify(forged),jobDescription:input.jd})})
    assert.notEqual(invalid.status,200)
    const result={passed:true,isolatedDatabase:true,realResearchSignedHandoff:true,sourceUnchanged:true,layoutInherited:true,projects:report.projects.length,workPoints:draft.work.length,simulationPreserved:true,targetsNotPresentedAsAchievements:true,pdfPages:artifact.pages,pdfBytes:bytes.length,tamperedHandoffRejected:invalid.status}
    await fs.writeFile(path.join(output,'企业研究整合验收.json'),JSON.stringify(result,null,2))
    console.log(JSON.stringify(result))
  } finally { await server.close() }
}
main().catch(error=>{console.error(error);process.exitCode=1})
