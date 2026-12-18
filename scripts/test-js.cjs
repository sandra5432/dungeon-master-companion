const {readdirSync} = require('node:fs');
const {join} = require('node:path');
const {spawnSync} = require('node:child_process');
const dir = join(__dirname, '../backend/src/test/js');
const files = readdirSync(dir, {recursive:true}).filter(f => /\.test\.[cm]?js$/.test(f)).sort();
if (!files.length) throw Error('No JavaScript tests found');
const result = spawnSync(process.execPath, ['--test', ...files.map(f=>join(dir,f))], {stdio:'inherit'});
if (result.error) throw result.error;
process.exitCode = result.status ?? 1;
