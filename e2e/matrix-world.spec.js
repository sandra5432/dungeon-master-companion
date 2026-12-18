const {test, expect} = require('./matrix');

test('AL-B-002 AL-B-010 AL-C2-001 AL-C2-002 AL-C2-003 AL-C2-005 two worlds, exports and deletion',async ({page,lab})=>{
  const {prefix,add,api,login,open,cleanup}=lab;
  const a=await add('worlds',{name:prefix+'a',description:'Later',sortOrder:22,chronicleEnabled:false});
  const b=await add('worlds',{name:prefix+'b',description:'Earlier',sortOrder:21,mapEnabled:false});
  for(const w of [a,b]) {
    await api('POST','wiki',{title:w.name,type:'TERM',worldId:w.id,body:w.name});
    await api('POST','worlds/'+w.id+'/events',{title:w.name,type:'WORLD',tags:['saved']});
  }
  await login();
  await page.click('#btn-config');
  const rows=page.locator('#config-worlds-body tr').filter({hasText:prefix});
  await expect(rows).toHaveText([/Earlier/,/Later/]);
  for(const w of [a,b]) {
    const dl=page.waitForEvent('download');
    await rows.filter({hasText:w.name}).locator('[title="Wiki exportieren"]').click();
    const zip=await dl;
    expect(zip.suggestedFilename()).toBe(w.name+'-wiki-export.zip');
    expect(await zip.failure()).toBeNull();
  }
  await open(a,'wiki');
  await expect(page.locator('#tab-timeline')).toBeHidden();
  await open(b,'wiki');
  await expect(page.locator('#tab-map')).toBeHidden();
  await expect(page.locator('#tab-timeline')).toBeVisible();
  await api('PUT','worlds/'+a.id,{name:a.name,chronicleEnabled:true,mapEnabled:false,milesPerCell:13});
  await open(a,'timeline');
  await expect(page.locator('#tab-map')).toBeHidden();
  expect((await api('GET','worlds')).find(w=>w.id===a.id).milesPerCell).toBe(13);
  await api('DELETE',cleanup.shift());
  const worlds=await api('GET','worlds');
  expect(worlds.map(w=>w.id)).not.toContain(a.id);
  for(const path of ['wiki?worldId='+b.id,'worlds/'+b.id+'/events/unpositioned']) {
    expect((await api('GET',path)).map(o=>o.title)).toEqual([b.name]);
  }
});

async function timeline(lab,count=3) {
  const {add,api,prefix,login,open}=lab;
  const w=await add('worlds',{name:prefix});
  const base='worlds/'+w.id+'/events';
  await api('POST','wiki',{worldId:w.id,title:'Asteron',type:'PERSON',body:'Target details'});
  const ids=[];
  for(const title of ['First','Second','Third']) {
    const event=await api('POST',base,{title,type:title==='Second'?'LOCAL':'WORLD',
      tags:[title==='First'?'amber':'blue'],characters:['Asteron'],description:'See Asteron'});
    if(ids.length<count) await api('PATCH',base+'/'+event.id+'/assign-position',{afterEventId:ids.at(-1)});
    ids.push(event.id);
  }
  await login();
  await open(w,'timeline');
  return {w,ids};
}

test('AL-B1-001 AL-B1-011 AL-B1-012 drag between sidebar and gaps',async ({page,lab})=>{
  const {w,ids}=await timeline(lab,2);
  const titles=page.locator('.event-card .ev-title');
  await expect(titles).toHaveText(['Second','First']);
  await page.locator('#undated-list .undated-card').dragTo(page.locator('.rope-gap[data-predecessor="'+ids[0]+'"]'));
  await expect(titles).toHaveText(['Second','Third','First']);
  await lab.open(w,'timeline');
  await expect(titles).toHaveText(['Second','Third','First']);
  await page.locator('.event-card').last().dragTo(page.locator('.rope-gap').first());
  await expect(titles).toHaveText(['First','Second','Third']);
  await page.locator('.event-card').last().dragTo(page.locator('.sidebar-right'));
  await expect(page.locator('#undated-list')).toContainText('Third');
  await lab.open(w,'timeline');
  await expect(titles).toHaveText(['First','Second']);
  await expect(page.locator('#undated-list')).toContainText('Third');
});

test('AL-B1-002 AL-B1-007 AL-B1-008 AL-B1-013 filters, details and linked article',async ({page,lab})=>{
  await timeline(lab);
  const titles=page.locator('.event-card:visible .ev-title');
  const local=page.locator('#type-filter-list button:has(.local)');
  await local.click();
  await expect(titles).toHaveText(['Second']);
  await local.click();
  const tag=page.locator('#tag-list button').filter({hasText:'blue'});
  if(!await tag.isVisible()) await page.click('#tags-toggle');
  await tag.click();
  await expect(titles).toHaveText(['Third','Second']);
  await titles.last().click();
  await expect(page.locator('#dp-meta')).toContainText('Lokales Ereignis');
  await expect(page.locator('#dp-tags')).toHaveText('blue');
  await expect(page.locator('#dp-chars')).toContainText('Asteron');
  await expect(page.locator('#dp-chars .wiki-inline-link')).toHaveText('Asteron');
  await page.locator('#dp-desc .wiki-inline-link').click();
  await expect(page.locator('#wiki-article-content')).toContainText('Target details');
});

test('AL-B1-015 AL-B1-016 AL-B1-017 AL-B1-018 AL-B1-019 epoch lifecycle',async ({page,lab})=>{
  const {w,ids}=await timeline(lab);
  await page.click('.ep-add-btn');
  await page.fill('#fe-label','Age One');
  const range=async (start,end,index)=>{
    await page.selectOption('#fe-start',String(ids[start]));
    await page.selectOption('#fe-end',String(ids[end]));
    const swatch=page.locator('.ep-swatch').nth(index);
    const color=await swatch.getAttribute('title');
    await swatch.click();
    await page.click('#m-save');
    await expect(page.locator('#modal')).toBeHidden();
    return color;
  };
  const band=page.locator('.epoch-band');
  const check=async (names,color)=>{
    await expect(band).toContainText('Age One');
    if(await band.evaluate(el=>el.classList.contains('collapsed'))) await band.locator('.epoch-collapse-btn').click();
    await expect(band.locator('.ev-title')).toHaveText(names);
    expect(await band.evaluate(el=>el.style.getPropertyValue('--ep-color'))).toBe(color);
  };
  await check(['Second','First'],await range(0,1,1));
  await page.locator('.ep-list-btn').first().click();
  const color=await range(1,2,3);
  await lab.open(w,'timeline');
  await check(['Third','Second'],color);
  await band.locator('.epoch-collapse-btn').click();
  await expect(band).toHaveClass(/collapsed/);
  const other=await lab.add('worlds',{name:'Other'+lab.prefix});
  await lab.open(other,'timeline');
  expect(await page.evaluate(()=>[...state.ui.collapsedEpochs])).toEqual([]);
  await lab.open(w,'timeline');
  await expect(band).toHaveClass(/collapsed/);
  await check(['Third','Second'],color);
  await page.locator('.ep-list-btn').last().click();
  await expect(page.locator('#f-del')).toContainText('Age One');
  await page.click('#m-save');
  await expect(band).toHaveCount(0);
  await expect(page.locator('.event-card .ev-title')).toHaveText(['Third','Second','First']);
});
