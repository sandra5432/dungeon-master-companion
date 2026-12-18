const { test, expect, USER_HEADERS } = require('./matrix');

test('AL-G-002 logout invalidates copied session', async ({page, request, lab}) => {
  await lab.login();
  const cookie = (await page.context().cookies()).map(c => c.name+'='+c.value).join('; ');
  const status = async () => (await request.get('/api/auth/status',{headers:{cookie}})).json();
  expect((await status()).loggedIn).toBe(true);
  await page.click('#btn-logout');
  await expect(page.locator('#btn-login')).toBeVisible();
  expect((await status()).loggedIn).toBe(false);
});

test('AL-A-001 AL-A-004 AL-A-005 AL-A-006 AL-A-007 AL-A-009 marketplace round trip', async ({page,lab}) => {
  const {prefix:p,add,login,cleanup} = lab;
  for (const [price,tags] of [[2,['left']],[30,['right']],[4,[]]]) {
    await add('items',{name:p+price,price,tags:tags.map(t=>p+t)});
  }
  await login();
  await page.click('button:has-text("+ Hinzufügen")');
  await page.fill('#fi-n',p+'100');
  await page.fill('#fi-p','100');
  await page.fill('#fi-tags',p+'left, '+p+'right');
  await page.fill('#fi-u','https://example.org/old');
  const created = page.waitForResponse(r=>r.url().endsWith('/api/items') && r.request().method()==='POST');
  await page.click('#m-save');
  cleanup.push('items/'+(await (await created).json()).id);
  await page.fill('#s-search',p);
  const row = page.locator('#items-body tr').filter({hasText:p+'100'});
  await row.locator('[title=Bearbeiten]').click();
  await page.fill('#fi-u','https://example.org/new');
  await page.fill('#fi-tags',p+'left, '+p+'right, '+p+'edited');
  await page.click('#m-save');
  await expect(page.locator('#modal')).toBeHidden();
  await page.reload();
  await page.fill('#s-search',p);
  await expect(row.locator('.i-price')).toHaveText('100 ⚜');
  await expect(row.locator('a')).toHaveAttribute('href','https://example.org/new');
  expect((await row.locator('.ev-tag').allTextContents()).sort()).toEqual(['edited','left','right'].map(t=>p+t));
  await page.click('#itf-trigger');
  for (const tag of ['left','right']) await page.check('#itf-dropdown input[value="'+p+tag+'"]');
  await page.click('#itf-trigger');
  const names = page.locator('#items-body .i-name');
  await page.click('th.col-price');
  await expect(names).toHaveText([2,30,100].map(n=>p+n));
  await page.click('th.col-price');
  await expect(names).toHaveText([100,30,2].map(n=>p+n));
  const md = await (await page.request.get('/api/export/items')).text();
  for (const n of [2,4,30,100]) expect(md).toContain(p+n);
});

test('AL-C1-001 AL-C1-002 AL-C1-003 AL-C1-007 AL-E1-004 accounts and access', async ({page,lab,request}) => {
  const {prefix,api,add,login}=lab;
  await api('GET','admin/users',undefined,USER_HEADERS,403);
  for (const role of ['USER','ADMIN']) {
    const account=await add('admin/users',{username:prefix+role,role,colorHex:'#123456'});
    expect(account.mcpEnabled).toBe(false);
  }
  await login();
  await page.click('#btn-gear');
  for (const role of ['USER','ADMIN']) {
    const row=page.locator('#users-body tr').filter({hasText:prefix+role});
    await expect(row.getByText(role,{exact:true})).toBeVisible();
    await expect(row).toContainText('#123456');
  }
  const username=prefix+'USER';
  const row=page.locator('#users-body tr').filter({hasText:username});
  await row.locator('button').first().click();
  await page.check('#um-mcp-enabled');
  await page.locator('#um-color').evaluate(el=>{el.value='#445566'; el.dispatchEvent(new Event('input'))});
  await page.click('#um-save');
  await expect(row).toContainText('Aktiv');
  const headers={Authorization:'Basic '+Buffer.from(username+':'+username).toString('base64')};
  const status=await (await request.get('/api/auth/status',{headers})).json();
  expect(status).toMatchObject({loggedIn:true,mustChangePassword:true,colorHex:'#445566'});
  expect((await api('GET','admin/users')).find(u=>u.username===username).mcpEnabled).toBe(true);
  await api('POST','auth/change-password',{currentPassword:username,newPassword:'test-only-changed'},headers);
  const changed={Authorization:'Basic '+Buffer.from(username+':test-only-changed').toString('base64'),'X-Pardur-MCP':'1'};
  const {token}=await api('POST','mcp/token',{},changed);
  const rpc=await request.post('/mcp',{headers:{Authorization:'Bearer '+token},data:{jsonrpc:'2.0',id:1,method:'tools/list'}});
  expect((await rpc.json()).result.tools.map(t=>t.name)).toContain('choose_wiki_image');
});

test('AL-B-006 AL-B-008 AL-B-009 AL-C2-004 six independent world permissions',async ({lab})=>{
  const {prefix:name,add,api}=lab;
  const w=await add('worlds',{name});
  const path='worlds/'+w.id;
  const flags=['guest','user'].flatMap(actor=>['Read','Edit','Delete'].map(op=>actor+'Can'+op));
  for (const flag of flags) {
    const values=Object.fromEntries(flags.map(k=>[k,k===flag]));
    await api('PUT',path,{name,...values});
    expect((await api('GET','worlds')).find(x=>x.id===w.id)).toMatchObject(values);
    const body={worldId:w.id,title:name+flag,type:'TERM',body:'Original'};
    const item='wiki/'+(await api('POST','wiki',body)).id;
    const event={title:name,type:'WORLD'};
    const target=path+'/events/'+(await api('POST',path+'/events',event)).id;
    for(const [actor,headers] of [['user',USER_HEADERS],['guest',{}]]) {
      const visible=(await api('GET','worlds',undefined,headers)).some(x=>x.id===w.id);
      expect(visible,flag+actor).toBe(flag.startsWith(actor));
      const edit=flag===actor+'CanEdit';
      await api('PUT',target,{...event,title:'Edited'},headers,edit?undefined:403);
      await api('PUT',item,{...body,body:'Edited'},headers,edit?undefined:403);
    }
    const actor=flag.startsWith('user')?USER_HEADERS:{};
    await api('DELETE',item,undefined,actor,flag.endsWith('Delete')?undefined:403);
  }
});
