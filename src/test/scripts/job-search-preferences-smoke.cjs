// Explicit local integration check using a clean template DB, never the user's data/profile.
const fs=require('node:fs'),path=require('node:path'),{spawn}=require('node:child_process'),{once}=require('node:events')
const assert=require('node:assert/strict')
const net=require('node:net')
async function main(){
  const root=path.resolve(__dirname,'../../..'),evidence=path.join(root,'outputs/one-click-implementation-20261211')
  const data=path.join(evidence,'preferences-smoke-'+Date.now());fs.mkdirSync(path.join(data,'db'),{recursive:true})
  fs.copyFileSync(path.join(root,'desktop/getjobs.db.template'),path.join(data,'db/getjobs.db'))
  const java=process.env.JAVA_HOME?path.join(process.env.JAVA_HOME,'bin/java.exe'):'java'
  const probe=net.createServer().listen(0,'127.0.0.1');await once(probe,'listening');const port=probe.address().port
  await new Promise(resolve=>probe.close(resolve))
  const origin='http://127.0.0.1:'+port,log=fs.openSync(path.join(data,'backend.log'),'a')
  const child=spawn(java,['-Dgetjobs.open-browser=false','-Dgetjobs.playwright-on-startup=false','-Dgetjobs.smoke-test=true','-Dgetjobs.desktop=true',
    '-jar',path.join(root,'build/libs/get_jobs-2.0.1.jar'),'--server.address=127.0.0.1','--server.port='+port],
    {cwd:data,windowsHide:true,stdio:['pipe',log,log]});fs.closeSync(log)
  child.stdin.on('error',()=>{})
  const exited=once(child,'exit');let result
  try{
    let ready=false
    for(let n=0;n<120;n++){
      if(child.exitCode!==null)throw new Error('Integration backend exited; see private backend.log')
      try{const r=await fetch(origin+'/api/runtime',{headers:{'X-GetJobs-Workspace':'1'},signal:AbortSignal.timeout(500)});if(r.ok){const runtime=await r.json();assert.equal(path.resolve(runtime.dataDirectory),data);ready=true;break}}catch{}
      await new Promise(r=>setTimeout(r,300))
    }
    assert(ready,'Integration backend did not become ready')
    const headers={'X-GetJobs-Preferences':'1','Content-Type':'application/json'}
    async function request(suffix,method='GET',body){const r=await fetch(origin+'/api/job-search/preferences'+suffix,{method,headers,body:body?JSON.stringify(body):undefined});assert.equal(r.status,200,await r.clone().text());return r.json()}
    assert.equal((await fetch(origin+'/api/job-search/preferences')).status,403)
    const original=await request('');assert.equal(original.revision,0);assert.equal(original.criteria,null)
    const criteria={keywords:['AI产品经理','Agent产品经理'],city:'北京',minMonthly:15000,maxMonthly:30000,platforms:['boss','liepin','51job','zhilian']}
    const saved=await request('','PUT',{revision:0,criteria});assert(saved.mappings.every(m=>m.ready));assert.equal(saved.appliedPlatforms.length,0)
    const applied=await request('/apply','POST',{revision:saved.revision,platforms:criteria.platforms});assert.deepEqual([...applied.appliedPlatforms].sort(),[...criteria.platforms].sort())
    for(const platform of criteria.platforms){const r=await fetch(origin+'/api/'+platform+'/config');assert.equal(r.status,200)}
    assert.equal((await fetch(origin+'/api/job-search/preferences',{method:'PUT',headers,body:JSON.stringify({revision:0,criteria})})).status,409)
    const onlineHeaders={'X-GetJobs-Online-Experience':'1','Content-Type':'application/json'}
    async function api(url,method='GET',body){const r=await fetch(origin+url,{method,headers:onlineHeaders,body:body?JSON.stringify(body):undefined});assert.equal(r.status,200,await r.clone().text());return r.json()}
    const content='教育背景\n示例大学｜2019-2024\n建筑学（五年制）\n工作经历\n示例公司｜产品经理｜2026.07–至今\n• 保留原文  两个空格。\n实习经历\n示例实习公司｜实习生｜2025.01–2025.03\n• 保留实习内容。\n项目经历\n示例工具｜个人项目｜2026.11\n• 保留项目内容。'
    const document=await api('/api/resumes/documents','POST',{title:'隔离测试简历',content})
    const ts=require(path.join(root,'front/node_modules/typescript')),vm=require('node:vm'),compiled={exports:{}}
    vm.runInNewContext(ts.transpileModule(fs.readFileSync(path.join(root,'front/app/resume/online-experience-source.ts'),'utf8'),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText,{exports:compiled.exports,module:compiled})
    const parsed=compiled.exports.sourceItems(document);assert.equal(parsed.length,4)
    const profile=await api('/api/resumes/profiles','POST',{documentId:document.id,sourceRevision:document.revision,items:parsed})
    const education=profile.items.find(row=>row.entry.kind==='EDUCATION')
    const updated=await api('/api/resumes/profiles/'+profile.id,'PUT',{revision:profile.revision,entries:[{entryId:education.source.entryId,entry:{...education.entry,start:'2019-09',end:'2024-06',degree:'本科'}}]})
    const reloaded=await api('/api/resumes/profiles','POST',{documentId:document.id,sourceRevision:document.revision,items:parsed});assert.equal(reloaded.revision,updated.revision);assert.equal(reloaded.items.find(r=>r.entry.kind==='EDUCATION').entry.end,'2024-06')
    assert.deepEqual((await api('/api/resumes')).documents.find(d=>d.id===document.id),document)
    await api('/api/resumes/documents/'+document.id,'PUT',{title:document.title,content:content+'\n补充原文',revision:document.revision})
    assert.equal((await api('/api/resumes/profiles/'+profile.id)).sourceCurrent,false)
    const stale=await api('/api/resumes/online-experience/preview','POST',{platform:'51job',entries:[{entry:reloaded.items[0].entry,source:reloaded.items[0].source,targetId:'',distinctEntry:false}]});assert.equal(stale.status,'source_changed')
    const history=await fetch(origin+'/api/delivery/tasks',{headers:{'X-GetJobs-Delivery':'1'}});assert.equal(history.status,200);assert.deepEqual(await history.json(),[])
    result={contextStarted:true,cleanTemplate:true,noBrowserStarted:!fs.existsSync(path.join(data,'browser-data')),mappedPlatforms:applied.appliedPlatforms,revision:applied.revision,scopePersistence:(await request('')).revision===applied.revision,profileEntries:4,correctionsPersisted:true,sourcePreserved:true,staleSourceBlockedBeforeBrowser:true,noDeliveryTasksCreated:true}
    fs.writeFileSync(path.join(evidence,'preferences-smoke.json'),JSON.stringify(result,null,2));console.log(JSON.stringify(result))
  }finally{
    child.stdin.end('shutdown\n');const timer=setTimeout(()=>child.kill(),15000);await exited;clearTimeout(timer)
  }
}
main().catch(error=>{console.error(error.message);process.exitCode=1})
