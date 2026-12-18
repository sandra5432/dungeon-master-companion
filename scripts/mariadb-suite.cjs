// Runs only inside the verified disposable instance owned by test-mariadb.cjs.
const fs = require('node:fs');
const path = require('node:path');
const { spawn } = require('node:child_process');
const { once } = require('node:events');

module.exports = async function suite({cwd, root, port, pw, query, prepare, launch, ready, jar}) {
  const backend = path.join(root, 'backend');
  const url = db => 'jdbc:mysql://127.0.0.1:' + port + '/' + db + '?useSSL=false&serverTimezone=UTC';
  const fixture = fs.readFileSync(path.join(backend, 'src/main/resources/import.sql'), 'utf8');
  const settings = {
    SPRING_DATASOURCE_PASSWORD: pw, SPRING_DATASOURCE_USERNAME: 'root',
    SPRING_DATASOURCE_DRIVER_CLASS_NAME: 'com.mysql.cj.jdbc.Driver',
    SPRING_JPA_DATABASE_PLATFORM: 'org.hibernate.dialect.MySQLDialect',
    SPRING_JPA_HIBERNATE_DDL_AUTO: 'validate', SPRING_JPA_SHOW_SQL: 'false',
    SPRING_FLYWAY_ENABLED: 'true', DISCORD_WEBHOOK_URL: ''
  };
  for (const version of [25,28,29,30,31]) query('CREATE DATABASE lab_v' + version);
  for (const db of ['integration','cleanup','upload','browser','legacy']) {
    query('CREATE DATABASE ' + db);
    prepare(db, 32);
    // Replace only the bootstrap rows in these newly created test schemas.
    const tables = query("SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name <> 'flyway_schema_history'",db);
    const reset = tables.split(/\r?\n/).map(t => 'TRUNCATE TABLE `' + t + '`;').join('\n');
    query('SET FOREIGN_KEY_CHECKS=0;\n' + reset + '\nSET FOREIGN_KEY_CHECKS=1;\n' + fixture,db);
  }

  async function run(name, exe, args, dir=root, extra={}) {
    const file = path.join(cwd,name+'.log');
    const fd = fs.openSync(file,'w');
    console.log(name, file);
    try {
      const proc = spawn(exe,args,{cwd:dir, windowsHide:true, env:{...process.env,...extra},
        stdio:['ignore',fd,fd]});
      const [code] = await once(proc,'close');
      console.log(name, code === 0 ? 'passed' : 'FAILED');
      if (code !== 0) throw Error(name+' failed, see '+file);
    } finally { fs.closeSync(fd); }
  }

  async function browser(db, testDir, http) {
    const log = path.join(cwd,db+'-app.log');
    const proc = launch('java',['-jar',jar,'--spring.profiles.active=dev',
      '--server.address=127.0.0.1','--server.port='+http,'--app.discord.webhook-url=',
      '--spring.datasource.url='+url(db)],log,settings);
    try {
      await ready(proc,log,/Started PardurApplication in/);
      const config = path.join(cwd,db+'.cjs');
      const options = {...require('../playwright.config.js'),testDir:path.join(root,testDir),
        outputDir:path.join(cwd,db+'-results'),use:{baseURL:'http://127.0.0.1:'+http}};
      fs.writeFileSync(config,'module.exports='+JSON.stringify(options));
      await run(db,process.execPath,[require.resolve('@playwright/test/cli'),'test','-c',config,
      ...(process.env.PARDUR_DESKTOP_ONLY==='1' ? ['--grep-invert','mobile[.]spec|at 390|AL-MOB-'] : [])]);
    } finally { proc.kill(); }
  }

  const results = await Promise.allSettled([
    run('java','powershell.exe',['-NoProfile','-Command','& $env:MAVEN_CMD test; exit $LASTEXITCODE'],backend,{
      ...settings, PARDUR_WIDGET_BROWSER:'1', SPRING_DATASOURCE_URL:url('integration'), PARDUR_LAB_PORT:String(port),
      PARDUR_LAB_CLEANUP:url('cleanup'), PARDUR_LAB_UPLOAD:url('upload'), MYSQL_PWD:pw
    }),
    run('javascript',process.execPath,['scripts/test-js.cjs']),
    browser('browser','e2e',port+1100),
    browser('legacy','backend/src/test/e2e',port+1101)
  ]);
  const errors = results.filter(r => r.status === 'rejected');
  if (errors.length) throw Error(errors.map(r => r.reason.message).join('\n'));
};
