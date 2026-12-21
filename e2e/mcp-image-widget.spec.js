const { test, expect } = require('@playwright/test');
const fs = require('node:fs');
const path = require('node:path');
const widget = fs.readFileSync(path.join(__dirname, '../backend/src/main/resources/mcp/wiki-image.html'), 'utf8');
const png = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=', 'base64');

/** Isolate the ChatGPT bridge and all preview requests from real accounts. */
async function openWidget(page, mode) {
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));
  page.on('console', m => { if (m.type() === 'error') errors.push(m.text()); });
  page.on('requestfailed', r => errors.push(r.failure().errorText));
  await page.route('**/*', route => route.fulfill({ contentType:'image/png', body:png }));
  await page.evaluate(mode => {
    window.calls = [];
    let urls = 0;
    window.openai = {
      toolOutput:{id:42, title:'Das Nordtor', world:'Testwelt', caption:'Südansicht'},
      selectFiles:mode === 'local' ? undefined : async () => [{fileId:'library', fileName:'Tor.png', mimeType:'image/png'}],
      uploadFile:async () => ({fileId:'local'}),
      getFileDownloadUrl:async () => ({downloadUrl:'https://files.oaiusercontent.com/test/' + ++urls}),
      callTool:async (tool, args) => {
        window.calls.push({tool, args});
        if (mode === 'uncertain') throw Error();
        return {content:[{type:'text', text:JSON.stringify({entryId:42, image:{id:2}, fileName:'tor.webp'})}]};
      }
    };
  }, mode);
  await page.setContent(widget);
  await expect(page.locator('#article')).toHaveText('Das Nordtor');
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);
  return errors;
}

for (const mode of ['version omitted', 'early result', 'opaque origin']) {
  test('MCP startup: ' + mode, async ({page}) => {
    const errors = [];
    page.on('pageerror', e => errors.push(e.message));
    page.on('console', m => { if (m.type() === 'error') errors.push(m.text()); });
    await page.evaluate(({widget,mode}) => {
      const frame = document.createElement('iframe');
      frame.sandbox = 'allow-scripts';
      window.methods = [];
      window.addEventListener('message', ({source,data}) => {
        if (source !== frame.contentWindow) return;
        window.methods.push(data.method);
        const send = body => source.postMessage({jsonrpc:'2.0',...body}, '*');
        const article = () => send({method:'ui/notifications/tool-result',
          params:{structuredContent:{id:42,title:'Tor',world:'Testwelt'}}});
        if (data.method === 'ui/initialize') {
          if (mode === 'early result') article();
          send({id:data.id,result:mode === 'version omitted' ? {} : {protocolVersion:'2026-01-26'}});
        }
        if (data.method === 'ui/notifications/initialized' && mode !== 'early result') article();
      });
      frame.srcdoc = widget;
      document.body.append(frame);
    }, {widget,mode});
    await expect(page.frameLocator('iframe').locator('#article')).toHaveText('Tor',{timeout:2000});
    expect(await page.evaluate(() => window.methods)).toEqual(['ui/initialize','ui/notifications/initialized']);
    expect(errors).toEqual([]);
  });
}

for (const width of [390, 1280]) {
  test('MCP iframe handshake and delayed host extensions at ' + width, async ({page}) => {
    const errors = [];
    page.on('pageerror', e => errors.push(e.message));
    page.on('console', m => { if (m.type() === 'error') errors.push(m.text()); });
    await page.route('https://files.oaiusercontent.com/**', r => r.fulfill({contentType:'image/png', body:png}));
    await page.setViewportSize({width, height:844});
    await page.evaluate(html => {
      const frame = document.createElement('iframe');
      frame.style.cssText = 'width:100%;height:740px;border:0';
      window.methods = [];
      window.addEventListener('message', ({source, data}) => {
        if (source !== frame.contentWindow) return;
        window.methods.push(data.method);
        const reply = result => source.postMessage({jsonrpc:'2.0', id:data.id, result}, '*');
        if (data.method === 'ui/initialize') reply({protocolVersion:'2026-01-26'});
        if (data.method === 'ui/notifications/initialized') {
          source.postMessage({jsonrpc:'2.0',method:'ui/notifications/tool-result',
            params:{structuredContent:{id:42,title:'Tor',world:'Testwelt'}}}, '*');
        }
        if (data.method === 'tools/call') window.confirmUpload = () =>
          reply({structuredContent:{entryId:42,image:{id:7},fileName:'tor.webp'}});
      });
      frame.srcdoc = html;
      document.body.append(frame);
    }, widget);
    const frame = page.frameLocator('iframe');
    await expect(frame.locator('#article')).toHaveText('Tor', {timeout:3000});
    await page.evaluate(() => {
      const child = document.querySelector('iframe').contentWindow;
      child.openai = {
        selectFiles:async () => [{fileId:'image', mimeType:'image/png'}],
        getFileDownloadUrl:async () => ({downloadUrl:'https://files.oaiusercontent.com/test'})
      };
      child.dispatchEvent(new child.Event('openai:set_globals'));
    });
    await frame.locator('#library').click();
    await frame.locator('img').evaluate(img => img.decode());
    await frame.locator('#send').click();
    await page.waitForFunction(() => !!window.confirmUpload);
    await frame.locator('body').evaluate(() => window.dispatchEvent(new Event('openai:set_globals')));
    await expect(frame.locator('#send')).toBeDisabled();
    expect(await page.evaluate(() => window.methods)).toEqual(['ui/initialize','ui/notifications/initialized','tools/call']);
    await page.evaluate(() => window.confirmUpload());
    await expect(frame.getByRole('status')).toContainText('tor.webp');
    expect(errors).toEqual([]);
  });

  test('Library upload requires confirmation at ' + width, async ({page}) => {
    await page.setViewportSize({width, height:844});
    const errors = await openWidget(page, 'library');
    await page.locator('#library').click();
    await expect(page.locator('img')).toBeVisible();
    await page.locator('img').evaluate(img => img.decode());
    expect(await page.evaluate(() => window.calls)).toEqual([]);
    await page.locator('#send').click();
    await expect(page.getByRole('status')).toContainText('tor.webp');
    expect(await page.evaluate(() => window.calls)).toEqual([{tool:'attach_wiki_image', args:{
      id:42, caption:'Südansicht', source:'chat',
      file:{file_id:'library', download_url:'https://files.oaiusercontent.com/test/2'}
    }}]);
    expect(errors).toEqual([]);
  });
}

test('Local file when library is unavailable', async ({page}) => {
  const errors = await openWidget(page, 'local');
  await expect(page.locator('#library')).toBeHidden();
  await page.locator('#file').setInputFiles({name:'tor.png', mimeType:'image/png', buffer:png});
  await page.locator('img').evaluate(img => img.decode());
  await page.locator('#send').click();
  await expect(page.getByRole('status')).toContainText('tor.webp');
  expect(await page.evaluate(() => window.calls[0].args.source)).toBe('attachment');
  expect(errors).toEqual([]);
});

test('Cancel never writes', async ({page}) => {
  await openWidget(page, 'library');
  await page.locator('#library').click();
  await page.locator('#cancel').click();
  await expect(page.locator('#send')).toBeHidden();
  expect(await page.evaluate(() => window.calls)).toEqual([]);
});

test('No retry after ambiguous write', async ({page}) => {
  await openWidget(page, 'uncertain');
  await page.locator('#library').click();
  await page.locator('#send').click();
  await expect(page.getByRole('status')).toContainText('nicht bestätigt');
  await expect(page.locator('#send')).toBeHidden();
  expect(await page.evaluate(() => window.calls.length)).toBe(1);
});

for (const stage of ['selectFiles','getFileDownloadUrl','uploadFile','callTool']) {
  test('Bounded wait for '+stage, async ({page}) => {
    await page.clock.install();
    await openWidget(page, 'library');
    await page.evaluate(stage => {
      window.openai[stage] = () => new Promise(() => {});
    },stage);
    if (stage === 'uploadFile') {
      await page.locator('#file').setInputFiles({name:'tor.png', mimeType:'image/png', buffer:png});
    } else await page.locator('#library').click();
    if (stage === 'callTool') await page.locator('#send').click();
    await page.clock.fastForward(95000);
    await expect(page.getByRole('status')).toContainText(stage === 'callTool' ? 'nicht bestätigt' : 'erneut auswählen');
    if (stage === 'callTool') await expect(page.locator('#panel')).toBeHidden();
    else await expect(page.locator('#library')).toBeEnabled();
  });
}

test('Broken image cannot be confirmed',async ({page})=>{
  await openWidget(page,'library');
  await page.route('**/*',r=>r.fulfill({contentType:'image/png',body:'invalid'}));
  await page.locator('#library').click();
  await expect(page.getByRole('status')).toContainText('Vorschau nicht verfügbar');
  await expect(page.locator('#send')).toBeDisabled();
});

test('Switching article discards the previous selection',async ({page})=>{
  await openWidget(page,'library');
  await page.locator('#library').click();
  await expect(page.locator('#send')).toBeEnabled();
  await page.evaluate(()=>{
    window.openai.toolOutput={id:55,title:'Anderes Ziel',world:'Testwelt'};
    dispatchEvent(new Event('openai:set_globals'));
  });
  await expect(page.locator('#article')).toHaveText('Anderes Ziel');
  await expect(page.locator('#send')).toBeDisabled();
  await expect(page.locator('#caption')).toHaveValue('');
});

test('Widget reports a stalled host before five seconds without blocking readiness', async ({page}) => {
  await page.clock.install();
  await page.clock.pauseAt(new Date(Date.now()+2000));
  await page.route('https://widget.test/', route => route.fulfill({contentType:'text/html',body:'<body></body>'}));
  await page.goto('https://widget.test/');
  await page.evaluate(html => {
    const frame = document.createElement('iframe');
    window.events = [];
    window.addEventListener('message', ({source,data}) => {
      if (source !== frame.contentWindow) return;
      if (data.method === 'ui/initialize') window.reply = () => source.postMessage({jsonrpc:'2.0',id:data.id,result:{}},'*');
      if (data.method === 'ui/notifications/initialized') window.ready = true;
    });
    frame.srcdoc = '<script>window.fetch = (url,options) => {parent.events.push(options);return Promise.reject(Error())}</script>' + html;
    document.body.append(frame);
  }, widget.replace('__REPORT_KEY__','00000000-0000-0000-0000-000000000000'));
  await expect.poll(()=>page.evaluate(()=>!!window.reply)).toBe(true);
  await page.clock.fastForward(3600);
  const events = await page.evaluate(()=>window.events);
  expect(events.map(e=>e.body.split(' ')[2])).toEqual(['boot','init_sent','capabilities','init_pending']);
  for (const e of events) {
    expect(e.credentials).toBe('omit');
    expect(e.body).toMatch(/^[a-f0-9-]{36} [a-f0-9]{12} [a-z_]+ \d+( 000000)?$/);
  }
  await page.evaluate(()=>window.reply());
  await expect.poll(()=>page.evaluate(()=>window.ready)).toBe(true);
  const frame = page.frameLocator('iframe');
  await frame.locator('summary').click();
  await expect(frame.locator('#diagnosis')).toContainText('selectFiles=NEIN');
  await expect(frame.locator('#diagnosis')).toContainText('mcpBridge=JA');
  await page.evaluate(()=>{
    const child=document.querySelector('iframe').contentWindow;
    child.openai={selectFiles(){}, getFileDownloadUrl(){},token:'private-canary'};
    for(let i=0;i<2;i++) child.dispatchEvent(new child.Event('openai:set_globals'));
  });
  await expect(frame.locator('#diagnosis')).toContainText('selectFiles=JA');
  const reports = await page.evaluate(()=>window.events.map(e=>e.body));
  expect(reports.filter(s=>s.includes(' capabilities ')).map(s=>s.split(' ').pop())).toEqual(['000000','000001','111001']);
  expect(reports.join()).not.toContain('private-canary');
});

for (const invalid of [true,false]) {
  test('Host without '+(invalid?'valid handshake':'article'),async ({page})=>{
    await page.clock.install();
    await page.evaluate(({widget,invalid})=>{
      const frame=document.createElement('iframe');
      window.ready=false;
      window.addEventListener('message',({source,data})=>{
        if(source!==frame.contentWindow)return;
        if(data.method==='ui/initialize')source.postMessage({jsonrpc:'2.0',id:data.id,
          ...(invalid ? {error:{code:-32602,message:'Unsupported version'}} : {result:{protocolVersion:'2026-01-26'}})},'*');
        if(data.method==='ui/notifications/initialized')window.ready=true;
      });
      frame.srcdoc=widget;
      document.body.append(frame);
    },{widget,invalid});
    const frame=page.frameLocator('iframe');
    if(!invalid){
      await page.waitForFunction(()=>window.ready);
      await page.clock.fastForward(16000);
    }
    await expect(frame.getByRole('status')).toContainText(invalid?'nicht initialisiert':'Kein Wiki-Eintrag');
    expect(await page.evaluate(()=>window.ready)).toBe(!invalid);
    await expect(frame.locator('#send')).toBeDisabled();
  });
}
