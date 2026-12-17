/* Resumable end-to-end tests: each small batch has an isolated dev database. */
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { spawn, spawnSync } = require('node:child_process');

const root = path.resolve(__dirname, '..');
const backend = path.join(root, 'backend');
const storage = path.join(root, 'target', 'playwright-resume');
const current = path.join(storage, 'current.json');
const cli = path.join(root, 'node_modules', '@playwright', 'test', 'cli.js');
const args = process.argv.slice(2);
const batchSize = 8;
const parallel = 4;
const limitArg = args.find(a => a.startsWith('--limit='));
const limit = limitArg ? Number(limitArg.split('=')[1]) : Infinity;
if (!(limit === Infinity || Number.isSafeInteger(limit) && limit > 0))
  throw new Error('--limit must be a positive integer');

function read(file) { return JSON.parse(fs.readFileSync(file, 'utf8').replace(/^\uFEFF/, '')); }
function write(file, value) {
  const tmp = file + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(value, null, 2));
  fs.renameSync(tmp, file);
}
function walk(suite, parents = [], tests = []) {
  for (const spec of suite.specs || []) {
    for (const t of spec.tests || []) tests.push({
      id: spec.id, file: spec.file, line: spec.line, titles: [...parents, spec.title], status: t.status,
      results: t.results || [],
    });
  }
  for (const s of suite.suites || []) walk(s, [...parents, s.title], tests);
  return tests;
}
function allTests(report) { return report.suites.flatMap(s => walk(s)); }
function files(dir) {
  return fs.readdirSync(dir, {withFileTypes:true}).sort((a,b)=>a.name.localeCompare(b.name))
    .flatMap(e=>e.isDirectory()?files(path.join(dir,e.name)):[path.join(dir,e.name)]);
}
function fingerprint() {
  const h=crypto.createHash('sha256');
  const sources=[...files(path.join(backend,'src/main')),...files(path.join(backend,'src/test/e2e')),...files(path.join(root,'e2e')),
    path.join(backend,'pom.xml'),path.join(root,'package-lock.json'),path.join(root,'playwright.config.js'),__filename];
  for(const f of sources){h.update(path.relative(root,f));h.update(fs.readFileSync(f));}
  return h.digest('hex').slice(0,16);
}
function status(run) {
  const p=read(path.join(run,'plan.json'));
  const completed=p.batches.filter(b=>fs.existsSync(path.join(run,b.name+'.done.json')));
  const sums={total:p.total,passed:0,failed:0,skipped:0,flaky:0};
  for(const b of completed) {
    const s=read(path.join(run,b.name+'.done.json'));
    sums.passed+=s.expected;sums.failed+=s.unexpected;sums.skipped+=s.skipped;sums.flaky+=s.flaky;
  }
  return {...sums,remaining:p.total-sums.passed-sums.failed-sums.skipped-sums.flaky,completedBatches:completed.length,batches:p.batches.length,updatedAt:new Date().toISOString()};
}
function show(run) {const s=status(run);write(path.join(run,'status.json'),s);console.log(JSON.stringify(s));return s;}
function config(file, additional={}) {
  // Only collect the two live suites, never archived copies or other worktrees.
  const opts={testDir:root,testMatch:['e2e/*.spec.js','backend/src/test/e2e/*.spec.js'],
    testIgnore:['**/.local-archive/**','**/.worktrees/**','**/target/**'],
    workers:1,retries:0,...additional};
  fs.writeFileSync(file,'const {defineConfig}=require('+JSON.stringify(require.resolve('@playwright/test'))+');module.exports=defineConfig('+JSON.stringify(opts)+');\n');
}
function getPlan(run) {
  const cfg=path.join(run,'discovery.config.cjs');
  config(cfg);
  const result=spawnSync(process.execPath,[cli,'test','--config',cfg,'--list','--reporter=json'],{cwd:root,encoding:'utf8',maxBuffer:20*1024*1024});
  if(result.status!==0)throw Error(result.stderr||result.stdout||'Test discovery failed');
  const tests=allTests(JSON.parse(result.stdout));
  if(!tests.length||new Set(tests.map(t=>t.id)).size!==tests.length) throw Error('Unexpected empty or duplicate test list');
  const list=tests.sort((a,b)=>a.file.localeCompare(b.file)||a.line-b.line);
  const batches=[];
  // Keep tests in a file together where possible; the current suites use independent per-test fixtures.
  for(let n=0;n<list.length;n+=batchSize){
    const selected=list.slice(n,n+batchSize), name='batch-'+String(batches.length+1).padStart(3,'0');
    const names=selected.map(t=>[t.file,...t.titles].join(' › '));
    if(selected.some(t=>t.titles.some(x=>x.includes('›')||x.includes('\n'))))throw Error('Unsupported test-list delimiter in title');
    fs.writeFileSync(path.join(run,name+'.txt'),names.join('\n')+'\n');
    batches.push({name,ids:selected.map(t=>t.id),size:selected.length});
  }
  const plan={total:tests.length,batchSize,batches};write(path.join(run,'plan.json'),plan);return plan;
}
function compile() {
  const mavenArgs=['-q','compile','dependency:build-classpath','-Dmdep.outputFile=target/e2e-runtime-classpath.txt','-DincludeScope=runtime'];
  const ideMaven='C:/Program Files/JetBrains/IntelliJ IDEA 2025.3.3/plugins/maven/lib/maven3/bin/mvn.cmd';
  const mvn=process.env.MAVEN_CMD||(process.platform==='win32'?(fs.existsSync(ideMaven)?ideMaven:'mvn.cmd'):'mvn');
  const result=process.platform==='win32'
    ?spawnSync('powershell.exe',['-NoProfile','-Command','Set-Location -LiteralPath $env:PARDUR_BACKEND; & $env:PARDUR_MVN -q compile dependency:build-classpath "-Dmdep.outputFile=target/e2e-runtime-classpath.txt" "-DincludeScope=runtime"; exit $LASTEXITCODE'],{cwd:backend,env:{...process.env,PARDUR_MVN:mvn,PARDUR_BACKEND:backend},stdio:'inherit',windowsHide:true})
    :spawnSync(mvn,mavenArgs,{cwd:backend,stdio:'inherit'});
  if(result.status!==0)throw Error('Maven compile/classpath preparation failed');
  return [path.join(backend,'target/classes'),fs.readFileSync(path.join(backend,'target/e2e-runtime-classpath.txt'),'utf8').trim()].join(path.delimiter);
}
const children=new Set();
function launch(exe,argv,cwd,log) {
  const fd=fs.openSync(log,'w'), p=spawn(exe,argv,{cwd,windowsHide:true,stdio:['ignore',fd,fd]});
  fs.closeSync(fd);children.add(p);p.once('exit',()=>children.delete(p));return p;
}
function exited(p){return new Promise((resolve,reject)=>{p.once('exit',(code,signal)=>resolve(code??(signal?130:1)));p.once('error',reject);})}
async function ready(port,p){
  for(let i=0;i<50;i++){
    if(p.exitCode!==null)throw Error('Dev server exited early');
    try{const r=await fetch('http://127.0.0.1:'+port+'/api/worlds',{signal:AbortSignal.timeout(1000)});if(r.ok&&(await r.text()).includes('Pardur'))return;}catch{}
    await new Promise(r=>setTimeout(r,1000));
  }
  throw Error('Dev server readiness timeout');
}
async function execute(run,batch,slot,cp){
  const tag=batch.name, port=8201+slot, report=path.join(run,tag+'.report.json'), cfg=path.join(run,tag+'.config.cjs');
  const chrome=process.env.PLAYWRIGHT_CHROME||(process.platform==='win32'&&fs.existsSync('C:/Program Files/Google/Chrome/Application/chrome.exe')?'C:/Program Files/Google/Chrome/Application/chrome.exe':undefined);
  config(cfg,{use:{baseURL:'http://127.0.0.1:'+port,launchOptions:chrome?{executablePath:chrome}:{}},reporter:[['list'],['json',{outputFile:report}]],outputDir:path.join(run,tag+'-artifacts')});
  // Every attempt uses its own fresh H2 database, never the production profile.
  const server=launch('java',['-Xmx512m','-cp',cp,'com.pardur.PardurApplication','--spring.profiles.active=dev','--server.port='+port,'--app.discord.webhook-url=','--spring.jpa.show-sql=false'],backend,path.join(run,tag+'.server.log'));
  try{
    await ready(port,server);
    const runner=launch(process.execPath,[cli,'test','--config',cfg,'--test-list',path.join(run,tag+'.txt')],root,path.join(run,tag+'.log'));
    const code=await exited(runner);
    if(!fs.existsSync(report))throw Error('No complete Playwright report');
    const result=read(report), actual=allTests(result), ids=actual.map(t=>t.id).sort();
    const s=result.stats;
    if(result.errors?.length || JSON.stringify(ids)!==JSON.stringify([...batch.ids].sort()) ||
       actual.some(t=>t.results.some(r=>r.status==='interrupted')) ||
       !s || s.expected+s.unexpected+s.skipped+s.flaky!==batch.size || ![0,1].includes(code))
      throw Error('Incomplete or mismatched report; batch remains pending');
    write(path.join(run,tag+'.done.json'),s);
    console.log(tag+' completed: '+s.expected+' passed, '+s.unexpected+' failed');
    show(run);
  }finally{if(server.exitCode===null){server.kill();await exited(server).catch(()=>{});}}
}
async function main(){
  fs.mkdirSync(storage,{recursive:true});
  if(args.includes('--status')){
    if(!fs.existsSync(current))throw Error('No resumable run yet');
    show(read(current).run);return;
  }
  const hash=fingerprint();
  let run;
  if(fs.existsSync(current)&&!args.includes('--new')){
    const active=read(current);
    if(active.hash!==hash)throw Error('Source changed. Run with --new to start a fresh test run.');
    run=active.run;
  }else{
    run=path.join(storage,hash+'-'+new Date().toISOString().replace(/[:.]/g,'-'));
    fs.mkdirSync(run,{recursive:true});getPlan(run);write(current,{run,hash});
  }
  const plan=read(path.join(run,'plan.json'));
  const pending=plan.batches.filter(b=>!fs.existsSync(path.join(run,b.name+'.done.json'))).slice(0,limit);
  show(run);if(!pending.length)return;
  const lock=path.join(run,'running.json');
  if(fs.existsSync(lock)){
    const old=read(lock);
    let running=false;try{process.kill(old.pid,0);running=true;}catch(e){running=e.code==='EPERM';}
    if(running)throw Error('A test runner is already active for this run');
  }
  write(lock,{pid:process.pid,start:new Date().toISOString()});
  const stop=()=>{for(const p of children)p.kill();process.exit(130);};
  process.on('SIGINT',stop);process.on('SIGTERM',stop);
  try{
    const cp=compile();
    let next=0,infra=false;
    await Promise.all(Array.from({length:Math.min(parallel,pending.length)},(_,slot)=>(async()=>{
      while(next<pending.length&&!infra){const batch=pending[next++];try{await execute(run,batch,slot,cp);}catch(e){console.error(batch.name,e.message);infra=true;}}
    })()));
    const final=show(run);
    if(infra||final.failed||final.flaky)process.exitCode=1;
  }finally{fs.rmSync(lock,{force:true});}
}
main().catch(e=>{console.error(e.message);process.exitCode=1});
