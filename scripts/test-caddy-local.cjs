// AL-G-004 AL-E1-001. Run with node scripts/test-caddy-local.cjs path/to/caddy dev-port
// Only a disposable loopback upstream. No public ACME, admin API or system trust changes.
const {execFileSync,spawn}=require('node:child_process');
const fs=require('node:fs'),path=require('node:path'),https=require('node:https');
const assert=require('node:assert/strict');
const {setTimeout:delay}=require('node:timers/promises');
const bin=path.resolve(process.argv[2]);
const port=Number(process.argv[3]);
assert(Number.isInteger(port)&&port>1024&&port<65536);
const dir=fs.mkdtempSync(path.join(require('node:os').tmpdir(),'pardur-tls-'));
const env={...process.env,HOME:dir,APPDATA:dir,LOCALAPPDATA:dir,XDG_DATA_HOME:dir,XDG_CONFIG_HOME:dir};
const cfg=JSON.parse(execFileSync(bin,['adapt','--config',path.resolve(__dirname,'../Caddyfile')],{env,windowsHide:true}));
const srv=cfg.apps.http.servers.srv0;
const route=srv.routes[0], proxy=route.handle[0].routes[0].handle[0];
assert.deepEqual(srv.listen,[':443']);
assert.equal(srv.automatic_https.disable_redirects,true);
assert.equal(proxy.handler,'reverse_proxy');
assert.deepEqual(proxy.upstreams,[{dial:'127.0.0.1:3000'}]);
const automation=cfg.apps.tls.automation, policy=automation.policies[0];
assert.equal(policy.issuers[0].module,'acme');
assert.equal(policy.issuers[0].challenges.http.disabled,true);
assert.deepEqual(policy.subjects,route.match[0].host);
assert.equal(policy.subjects.length,1);
const servername=policy.subjects[0];
proxy.upstreams[0].dial='127.0.0.1:'+port;
cfg.admin={disabled:true};
cfg.storage={module:'file_system',root:dir};
cfg.apps.pki={certificate_authorities:{local:{install_trust:false}}};
automation.renew_interval='1s';
policy.issuers=[{module:'internal',lifetime:'30s'}];
const cert=path.join(dir,'pki','authorities','local','root.crt');
async function run(){
  const socket=require('node:net').createServer();
  await new Promise(resolve=>socket.listen(0,'127.0.0.1',resolve));
  const tlsPort=socket.address().port;
  await new Promise(resolve=>socket.close(resolve));
  srv.listen=['127.0.0.1:'+tlsPort];
  srv.tls_connection_policies=[{}];
  fs.writeFileSync(path.join(dir,'test.json'),JSON.stringify(cfg));
  const child=spawn(bin,['run','--config','test.json'],{cwd:dir,env,windowsHide:true,stdio:'inherit'});
  try {
    let first;
    for(let i=0;i<55;i++){
      await delay(1000);
      assert.equal(child.exitCode,null);
      if(!fs.existsSync(cert))continue;
      const response=await new Promise((resolve,reject)=>{
        https.get({host:'127.0.0.1',port:tlsPort,servername,headers:{Host:servername},ca:fs.readFileSync(cert),
          agent:false,path:'/mcp',timeout:4000},res=>{
            res.resume();
            resolve({status:res.statusCode,serial:res.socket.getPeerCertificate().serialNumber});
          }).on('error',reject).on('timeout',function(){this.destroy(new Error('timeout'))});
      });
      assert.equal(response.status,401);
      assert(response.serial);
      if(!first) first=response.serial;
      if(response.serial!==first){console.log('PASS TLS, MCP rejection and certificate renewal');return}
    }
    throw Error('No renewal observed');
  } finally {
    if(child.exitCode===null) {
      const closed=new Promise(resolve=>child.once('close',resolve));
      child.kill();
      await closed;
    }
  }
}
run().finally(()=>fs.rmSync(dir,{recursive:true,force:true}));
