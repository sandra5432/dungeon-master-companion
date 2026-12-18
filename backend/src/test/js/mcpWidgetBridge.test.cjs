const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const assert = require('node:assert/strict');
const {test} = require('node:test');

test('widget initializes through MCP Apps before enabling its library', async () => {
  const html = fs.readFileSync(process.env.PARDUR_WIDGET_TEST_HTML || path.join(__dirname,'../../main/resources/mcp/wiki-image.html'),'utf8');
  const code = html.match(/<script>([\s\S]*?)<\/script>/)[1];
  const elements = new Map(), listeners = new Map(), messages = [];
  const element = id => {
    if (!elements.has(id)) elements.set(id,{textContent:'',disabled:true,hidden:false,value:'',removeAttribute(){},async decode(){}});
    return elements.get(id);
  };
  const host = {postMessage(msg) {
    messages.push(msg);
    if(msg.method==='ui/initialize') queueMicrotask(()=>listeners.get('message')({source:host,data:{jsonrpc:'2.0',id:msg.id,result:{protocolVersion:'2026-01-26'}}}));
    if(msg.method==='tools/call') queueMicrotask(()=>listeners.get('message')({source:host,data:{jsonrpc:'2.0',id:msg.id,result:{structuredContent:{entryId:10,image:{id:5},fileName:'veydran.webp'}}}}));
  }};
  const win = {parent:host,addEventListener(type,fn){listeners.set(type,fn);}};
  vm.runInNewContext(code,{window:win,document:{getElementById:element},console,URL,setTimeout,clearTimeout});
  assert.equal(messages[0]?.method,'ui/initialize','The iframe never requested MCP Apps initialization');
  await new Promise(resolve=>setImmediate(resolve));
  assert(messages.some(m=>m.method==='ui/notifications/initialized'),'The iframe never confirmed initialization');
  listeners.get('message')({source:host,data:{jsonrpc:'2.0',method:'ui/notifications/tool-result',params:{structuredContent:{id:10,title:'Veydran',world:'Pardur',caption:''}}}});
  assert.equal(element('article').textContent,'Veydran');
  win.openai={selectFiles:async()=>[{fileId:'test-image',mimeType:'image/webp'}],getFileDownloadUrl:async()=>({downloadUrl:'https://files.oaiusercontent.com/test'})};
  listeners.get('openai:set_globals')();
  assert.equal(element('panel').disabled,false,'File extensions arriving after tool result must enable selection');
  await element('library').onclick();
  assert.equal(messages.filter(m=>m.method==='tools/call').length,0,'Selection must not write');
  await element('send').onclick();
  const upload = messages.find(m=>m.method==='tools/call');
  assert.equal(upload.params.arguments.file.file_id,'test-image');
  assert.equal(upload.params.arguments.id,10);
  assert.equal(upload.params.name,'attach_wiki_image');
  assert.equal(element('status').textContent,'Gespeichert als veydran.webp');
});
