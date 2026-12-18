// Browser side of ImageUploadIntegrationTest. Standard input/output carry JSON-RPC only.
const {chromium} = require('@playwright/test');
const {createInterface} = require('node:readline');
const assert = require('node:assert/strict');

async function run() {
  const input = createInterface({input:process.stdin});
  const messages = input[Symbol.asyncIterator]();
  const receive = async () => JSON.parse((await messages.next()).value);
  const browser = await chromium.launch();
  try {
    const {html, picker, png} = await receive();
    const page = await browser.newPage({viewport:{width:1280,height:840}});
    page.setDefaultTimeout(8000);
    const errors = [];
    page.on('pageerror', e => errors.push(e.message));
    page.on('console', m => { if (m.type()==='error') errors.push(m.text()); });
    await page.route('**/*', r => r.request().url()==='https://files.oaiusercontent.com/roundtrip'
      ? r.fulfill({contentType:'image/png',body:Buffer.from(png,'base64')}) : r.abort());
    await page.evaluate(({html,picker})=>{
      const frame = document.createElement('iframe');
      frame.width='720';
      frame.height='760';
      window.writes=[];
      window.addEventListener('message',({source,data})=>{
        if(source!==frame.contentWindow)return;
        const send=message=>source.postMessage({jsonrpc:'2.0',...message},'*');
        if(data.method==='ui/initialize')send({id:data.id,result:{protocolVersion:'2026-01-26'}});
        if(data.method==='ui/notifications/initialized'){
          const child=frame.contentWindow;
          child.openai={
            selectFiles:async()=>[{fileId:'roundtrip',mimeType:'image/png'}],
            getFileDownloadUrl:async()=>({downloadUrl:'https://files.oaiusercontent.com/roundtrip'})
          };
          send({method:'ui/notifications/tool-result',params:picker});
        }
        if(data.method==='tools/call'){
          window.writes.push(data);
          window.reply=send;
        }
      });
      frame.srcdoc=html;
      document.body.append(frame);
    },{html,picker});
    const frame=page.frameLocator('iframe');
    await frame.locator('#library').click();
    await frame.locator('img').evaluate(img=>img.decode());
    assert.equal(await page.evaluate(()=>window.writes.length),0);
    await frame.locator('#send').click();
    await page.waitForFunction(()=>window.writes.length===1);
    console.log(JSON.stringify(await page.evaluate(()=>window.writes[0])));
    const reply=await receive();
    await page.evaluate(message=>window.reply(message),reply);
    const name=reply.result.structuredContent.fileName;
    await frame.getByText('Gespeichert als '+name,{exact:true}).waitFor();
    assert.equal(await page.evaluate(()=>window.writes.length),1);
    assert.deepEqual(errors,[]);
  } finally {
    input.close();
    await browser.close();
  }
}
run().catch(error=>{console.error(error);process.exitCode=1;});
