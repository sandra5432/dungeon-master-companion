// Windows-only disposable MariaDB lab. Never accepts an external DB or dump.
const fs = require('node:fs');
const path = require('node:path');
const { spawn, execFileSync } = require('node:child_process');
const { randomBytes, createHash } = require('node:crypto');
const assert = require('node:assert/strict');
const { setTimeout: wait } = require('node:timers/promises');
const root = path.resolve(__dirname, '..');
const base = path.join(root, 'target/maria1058');
const dist = 'mariadb-10.5.8-winx64';
const zip = fs.readFileSync(path.join(base, dist + '.zip'));
assert.equal(createHash('sha256').update(zip).digest('hex'),
  '0cb42847637a321740b4776b630a0ab9fea226834db17923b3c8bef341c6b89d');
const bin = name => path.join(base, dist, 'bin', name + '.exe');
const cwd = fs.mkdtempSync(path.join(base, 'probe-'));
const jar = path.join(root, 'backend/target/pardur-app-0.0.1-SNAPSHOT.jar');
const pw = randomBytes(24).toString('hex');
const mode = 'NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_AUTO_CREATE_USER';
const env = { SystemRoot:process.env.SystemRoot, Path:process.env.Path, TEMP:cwd, TMP:cwd,
  USERPROFILE:cwd, MYSQL_PWD:pw };
const opts = {cwd, env, windowsHide:true, encoding:'utf8'};
const port = 33060 + Math.floor(Math.random()*1000);
const args = ['--no-defaults','--protocol=tcp','-h127.0.0.1','-P'+port,'-uroot'];
function query(sql, db) {
  return execFileSync(bin('mysql'), [...args,'-BN',...(db?[db]:[])],
    {...opts,input:sql,stdio:['pipe','pipe','pipe']}).trim();
}
function launch(exe, params, file, extra={}) {
  const fd=fs.openSync(file,'w');
  try { return spawn(exe,params,{...opts,env:{...env,...extra},stdio:['ignore',fd,fd]}); }
  finally { fs.closeSync(fd); }
}
async function ready(proc,file,pattern) {
  for(let i=0;i<240;i++) {
    if(proc.exitCode!==null) break;
    if(pattern.test(fs.readFileSync(file,'utf8'))) return;
    await wait(250);
  }
  throw Error('Startup failed, see '+file);
}
function prepare(db, version) {
  // Only Flyway can run against V30. The current OAuth client requires V31.
  if (!fs.existsSync(path.join(cwd,'BOOT-INF'))) execFileSync('jar',['xf',jar,'BOOT-INF/lib','BOOT-INF/classes/db/migration'],opts);
  fs.writeFileSync(path.join(cwd,'Prepare.java'), `
    import org.flywaydb.core.Flyway;
    class Prepare {
      public static void main(String[] args) throws Exception {
        var flyway = Flyway.configure().dataSource("jdbc:mysql://127.0.0.1:${port}/${db}?useSSL=false&serverTimezone=UTC",
            "root", System.getenv("MYSQL_PWD")).target("${version}").load();
        try (var connection = flyway.getConfiguration().getDataSource().getConnection();
             var statement = connection.createStatement();
             var row = statement.executeQuery("SELECT @@SESSION.sql_mode, @@explicit_defaults_for_timestamp")) {
          if (!row.next() || !"STRICT_TRANS_TABLES,${mode}".equals(row.getString(1)) || row.getInt(2) != 0)
            throw new IllegalStateException("Unexpected lab JDBC session settings");
        }
        flyway.migrate();
      }
    }`);
  execFileSync('java',['-cp','BOOT-INF/classes;BOOT-INF/lib/*','Prepare.java'],opts);
  assert.equal(query('SELECT COUNT(*) FROM flyway_schema_history WHERE success=1',db),String(version));
}
async function app(db) {
  const log = path.join(cwd,db+'-v32.log');
  const appPort=port+1100;
  const proc=launch('java',['-jar',jar,'--spring.profiles.active=prod',
    '--server.address=127.0.0.1','--server.port='+appPort,
    '--spring.datasource.url=jdbc:mysql://127.0.0.1:'+port+'/'+db+'?useSSL=false&serverTimezone=UTC',
    '--spring.datasource.username=root','--app.discord.webhook-url='],log,
    {SPRING_DATASOURCE_PASSWORD:pw,APP_REMEMBERMEKEY:randomBytes(32).toString('hex')});
  try {
    await ready(proc,log,/Started PardurApplication in/);
    const url='http://127.0.0.1:'+appPort;
    const res=await fetch(url+'/api/login',{method:'POST',headers:{'Content-Type':'application/json'},
      body:JSON.stringify({username:'admin',password:'4711'}),redirect:'manual'});
    assert.equal(res.status,200);
    assert.ok((await res.json()).loggedIn);
    console.log(db,'startup + login OK');
    const columns = query(`SELECT c.is_nullable,r.delete_rule FROM information_schema.columns c
      JOIN information_schema.key_column_usage k USING(table_schema,table_name,column_name)
      JOIN information_schema.referential_constraints r ON r.constraint_schema=k.table_schema
        AND r.constraint_name=k.constraint_name
      WHERE c.table_schema=DATABASE() AND k.referenced_table_name='users'
      AND (c.table_name,c.column_name) IN (('wiki_entries','created_by_user_id'),('map_poi','created_by'))
      ORDER BY c.table_name`,db);
    assert.equal(columns.replaceAll('\r',''),'YES\tCASCADE\nYES\tRESTRICT');
    const history=query("SELECT GROUP_CONCAT(version ORDER BY installed_rank) FROM flyway_schema_history WHERE success=1",db);
    assert.equal(history,Array.from({length:32},(_,i)=>i+1).join(','));
    {
      const count=query('SELECT COUNT(*) FROM wiki_entries',db);
      assert.ok(+count>0);
      const cookie = res.headers.get('set-cookie').split(';')[0];
      const headers = {cookie, 'Content-Type':'application/json'};
      const change = await fetch(url+'/api/auth/change-password', {method:'POST', headers,
        body:JSON.stringify({currentPassword:'4711',newPassword:randomBytes(16).toString('hex')})});
      assert.equal(change.status,204);
      const id = Number(query('SELECT MIN(id) FROM wiki_entries',db));
      const endpoint = url+'/api/wiki/'+id;
      const original = await fetch(endpoint,{headers});
      assert.equal(original.status,200);
      const {title,type,body,parentId} = await original.json();
      const update = await fetch(endpoint,{method:'PUT',headers,
        body:JSON.stringify({title,type,body,parentId})});
      assert.equal(update.status,200);
      assert.equal((await update.json()).title,title);
      assert.equal((await fetch(endpoint)).status,403);
      assert.equal((await fetch(endpoint,{headers})).status,200);
      console.log(db,'wiki read, update and guest access checks OK, rows:',count);
    }
  } finally { proc.kill(); await wait(700); }
}
async function main(){
  console.log(cwd);
  execFileSync(bin('mariadb-install-db'),['--datadir='+path.join(cwd,'data'),'--password='+pw,'--port='+port],
    {...opts,stdio:'ignore'});
  const log=path.join(cwd,'server.log');
  const server=launch(bin('mysqld'),['--no-defaults','--datadir='+path.join(cwd,'data'),
    '--bind-address=127.0.0.1','--port='+port,'--sql-mode='+mode,'--character-set-server=utf8',
    '--collation-server=utf8_general_ci','--explicit-defaults-for-timestamp=0','--console'],log);
  let verified=false;
  try {
    await ready(server,log,/ready for connections/i);
    const values=query('SELECT VERSION(),@@GLOBAL.sql_mode,@@SESSION.sql_mode,@@explicit_defaults_for_timestamp,@@character_set_server,@@collation_server,@@port');
    console.log(values);
    assert.equal(values,['10.5.8-MariaDB',mode,mode,'0','utf8','utf8_general_ci',port].join('\t'));
    verified=true;
    query('CREATE DATABASE fresh; CREATE DATABASE upgrade_lab; CREATE DATABASE restored; CREATE DATABASE deployed; CREATE DATABASE restored31;');
    if (process.argv.includes('--suite')) {
      await require('./mariadb-suite.cjs')({cwd, root, port, pw, query, prepare, launch, ready, jar});
      return;
    }
    let failures=0;
    for(const db of ['fresh','upgrade_lab','deployed']) {
      try {
        if(db==='fresh'){await app(db);continue;}
        const version=db==='deployed'?31:30;
        const restore=version===31?'restored31':'restored';
        prepare(db,version);
        query("INSERT INTO poi_type(name,icon) VALUES ('Fixture','test'); INSERT INTO map_poi(world_id,poi_type_id,x_pct,y_pct,label,created_by) SELECT world_id,LAST_INSERT_ID(),12,34,'Fixture',created_by_user_id FROM wiki_entries LIMIT 1",db);
        query("INSERT INTO wiki_entries(title,world_id,type,body,created_by_user_id,parent_id) SELECT 'Fixture',world_id,type,'Body',created_by_user_id,id FROM wiki_entries ORDER BY id LIMIT 1; INSERT INTO wiki_images(entry_id,data) VALUES(LAST_INSERT_ID(),0x00FFAA)",db);
        const snapshot='SELECT id,title,world_id,type,SHA2(body,256),created_by_user_id,parent_id FROM wiki_entries ORDER BY id; SELECT entry_id,HEX(data) FROM wiki_images ORDER BY id; SELECT id,username,role FROM users ORDER BY id; SELECT * FROM map_poi ORDER BY id; SELECT version,checksum FROM flyway_schema_history WHERE installed_rank <= '+version+' ORDER BY installed_rank;';
        const before=query(snapshot,db);
        assert.ok(before.includes('Fixture') && before.includes('00FFAA'));
        const dump=execFileSync(bin('mysqldump'),[...args,'--single-transaction','--hex-blob',db],opts);
        await app(db);
        assert.equal(query(snapshot,db),before);
        query(dump,restore);
        assert.equal(query(snapshot,restore),before);
        assert.equal(query('SELECT MAX(installed_rank) FROM flyway_schema_history',restore),String(version));
        console.log('V'+version+' restore + data comparison OK');
        await app(restore);
      } catch(e) {console.error(db,e.message.replaceAll(pw,'[redacted]').slice(0,400));failures++;}
    }
    assert.equal(failures,0);
  } finally {
    try {if(verified) execFileSync(bin('mysqladmin'),[...args,'shutdown'],{...opts,timeout:15000});}
    finally {if(server.exitCode===null)server.kill();}
  }
}
main().catch(e=>{console.error(e.message.replaceAll(pw,'[redacted]').slice(0,400));process.exitCode=1;});
