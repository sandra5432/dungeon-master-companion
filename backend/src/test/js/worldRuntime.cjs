const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');
const sidebar = {};
const context = vm.createContext({console, document:{addEventListener(){},getElementById:()=>sidebar}});
for (const name of ['core','timeline','map']) {
  const file = path.join(__dirname, '../../main/resources/static/js', name+'.js');
  vm.runInContext(fs.readFileSync(file, 'utf8'), context, {filename:file});
}
const state = vm.runInContext('state', context);

/** Exercise the production helpers and the actual POI sidebar renderer. */
module.exports = {
  worldComparator:context.worldComparator, parseSeq:context.parseSeq,
  canEditActiveWorld(input) { Object.assign(state,input); return context.canEditActiveWorld(); },
  canDeleteActiveWorld(input) { Object.assign(state,input); return context.canDeleteActiveWorld(); },
  poiButtonDisabled(input) {
    Object.assign(state,input);
    state.map.poiTypes = [{id:1, name:'Test', shape:'circle'}];
    context.renderPoiTypeSidebar();
    if (!sidebar.innerHTML.includes('<button')) throw Error('Missing POI button');
    return sidebar.innerHTML.includes('disabled');
  }
};
