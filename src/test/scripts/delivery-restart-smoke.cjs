// Exercises real JVM restarts against an isolated fixture DB. It never opens a recruiting browser.
const fs=require('node:fs'),path=require('node:path'),net=require('node:net'),assert=require('node:assert/strict')
const {spawn}=require('node:child_process'),{once}=require('node:events'),{DatabaseSync}=require('node:sqlite')
const root=path.resolve(__dirname,'../../..'),out=path.join(root,'outputs/next-step-20261212')
async function launch(directory){
  const probe=net.createServer().listen(0,'127.0.0.1');await once(probe,'listening');const port=probe.address().port;await new Promise(r=>probe.close(r))
  const log=fs.openSync(path.join(directory,'backend.log'),'a'),java=process.env.JAVA_HOME?path.join(process.env.JAVA_HOME,'bin/java.exe'):'java'
  const child=spawn(java,['-Dgetjobs.open-browser=false','-Dgetjobs.playwright-on-startup=false','-Dgetjobs.smoke-test=true','-Dgetjobs.desktop=true','-jar',path.join(root,'build/libs/get_jobs-2.0.1.jar'),'--server.address=127.0.0.1','--server.port='+port],{cwd:directory,windowsHide:true,stdio:['pipe',log,log]});fs.closeSync(log);child.stdin.on('error',()=>{});const exited=once(child,'exit')
  const origin='http://127.0.0.1:'+port
  const close=async()=>{child.stdin.end('shutdown\n');const timer=setTimeout(()=>child.kill(),15000);try{await exited}finally{clearTimeout(timer)}}
  let ready=false
  for(let n=0;n<120;n++){
    if(child.exitCode!==null)break
    try{const r=await fetch(origin+'/api/runtime',{headers:{'X-GetJobs-Workspace':'1'},signal:AbortSignal.timeout(500)});if(r.ok){assert.equal(path.resolve((await r.json()).dataDirectory),directory);ready=true;break}}catch{}
    await new Promise(r=>setTimeout(r,300))
  }
  if(!ready){await close();throw Error('Restart test backend did not become ready')}
  return {origin,close}
}
async function main(){
  const directory=path.join(out,'restart-smoke-'+Date.now());fs.mkdirSync(path.join(directory,'db'),{recursive:true});const file=path.join(directory,'db/getjobs.db');fs.copyFileSync(path.join(root,'desktop/getjobs.db.template'),file)
  let app=await launch(directory);await app.close()
  const db=new DatabaseSync(file)
  db.prepare('INSERT INTO delivery_tasks VALUES(?,?,?,?,?,?,?,?,?,?,?)').run('isolated-checkpoint','51job','waiting','隔离夹具：等待下一轮',1,2,0,3,1,1,null);db.close()
  app=await launch(directory)
  try{
    const status=await(await fetch(app.origin+'/api/51job/status')).json();assert.equal(status.taskId,'isolated-checkpoint');assert.equal(status.confirmedThisRun,3);assert.equal(status.resumeAvailable,true);assert.equal(status.isRunning,false)
    const stop=await fetch(app.origin+'/api/delivery/tasks/51job/stop',{method:'POST',headers:{'X-GetJobs-Delivery':'1'}});assert.equal(stop.status,200);assert.equal((await stop.json()).phase,'stopped')
  }finally{await app.close()}
  const uncertain=new DatabaseSync(file);uncertain.prepare('INSERT INTO delivery_tasks VALUES(?,?,?,?,?,?,?,?,?,?,?)').run('isolated-uncertain','boss','running','隔离夹具：操作中断',1,3,0,1,0,1,null);uncertain.close()
  app=await launch(directory)
  try{
    const status=await(await fetch(app.origin+'/api/51job/status')).json();assert.equal(status.taskId,'isolated-checkpoint');assert.equal(status.confirmedThisRun,3);assert.equal(status.resumeAvailable,false);assert.equal(status.phase,'stopped')
    const rejected=await fetch(app.origin+'/api/boss/start',{method:'POST'});assert.equal(rejected.status,409);assert.equal((await rejected.json()).status,'checkpoint_review_required')
    const history=await(await fetch(app.origin+'/api/delivery/tasks',{headers:{'X-GetJobs-Delivery':'1'}})).json();assert.equal(history.length,2);assert.equal(history.find(r=>r.platform==='51job').intent,false)
    assert(!fs.existsSync(path.join(directory,'browser-data')))
    const result={realJvmStarts:3,fixtureOnly:true,sameCheckpointRestored:true,confirmedCountRetained:true,manualStopSurvivedRestart:true,uncertainStartRejectedBeforeAcknowledgement:true,noBrowserStarted:true,noRealApplications:true}
    fs.writeFileSync(path.join(out,'delivery-restart-smoke.json'),JSON.stringify(result,null,2));console.log(JSON.stringify(result))
  }finally{await app.close()}
}
main().catch(e=>{console.error(e.message);process.exitCode=1})
