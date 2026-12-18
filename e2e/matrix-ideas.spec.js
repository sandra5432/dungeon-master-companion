const {test,expect}=require('./matrix');

test('AL-D-004 all three columns restore prior order',async ({page,lab})=>{
  const columns=['draft','doing','done'];
  for(const status of columns) {
    for(const n of [1,2]) {
      const idea=await lab.add('ideas',{title:lab.prefix+status+n,tags:[]});
      if(status!=='draft') await lab.api('PATCH','ideas/'+idea.id+'/status',{status});
      if(n===1) await lab.api('POST','ideas/'+idea.id+'/votes',{});
    }
  }
  await lab.login();
  await page.click('#nav-ideas');
  for(const order of [[2,1],[1,2],[2,1]]) {
    for(const status of columns){
      const cards=page.locator('#ideas-cards-'+status+' .icard').filter({hasText:lab.prefix});
      await expect(cards).toContainText(order.map(n=>lab.prefix+status+n));
    }
    await page.click('.ideas-sort-btn');
  }
});

test('AL-D1-002 AL-D1-008 AL-D2-001 AL-D2-002 AL-D2-003 AL-D4-003 edit, votes, comments and overlapping titles',async ({page,lab})=>{
  const {prefix,api,add,login}=lab;
  const w=await add('worlds',{name:prefix});
  const title=prefix+' Kingdom';
  for(const t of [prefix,title]) await api('POST','wiki',{worldId:w.id,type:'TERM',title:t,body:'Linked'});
  const idea=await add('ideas',{title:prefix+'Idea',tags:['remove','keep'],dueAt:'2031-01-01',description:title.toUpperCase()});
  const path='ideas/'+idea.id;
  for(const body of ['oldest','middle','**newest** '+title]) await api('POST',path+'/comments',{body});
  await login();
  await page.click('#nav-ideas');
  const card=page.locator('#ideas-cards-draft .icard[data-id="'+idea.id+'"]');
  await card.locator('.icard-vote-btn').click();
  await expect(card.locator('.icard-vote-btn')).toContainText('1');
  await card.click();
  await expect(page.locator('#idp-votes')).toHaveText('◆ 1');
  const comments=page.locator('.idp-comment');
  await expect(comments).toHaveText([/newest/,/middle/]);
  await expect(comments.first().locator('.idp-cmt-avatar')).toHaveText('AD');
  await expect(comments.first().locator('.md-body strong,.md-body b')).toHaveText('newest');
  await expect(page.locator('#ideas-detail-panel .wiki-inline-link')).toHaveText([title.toUpperCase(),title]);
  await page.click('.idp-cmt-expander');
  await expect(comments).toHaveText([/newest/,/middle/,/oldest/]);
  await page.click('.idp-cmt-expander');
  await expect(comments).toHaveCount(2);
  await page.fill('#idp-cmt-input','   ');
  await page.click('.idp-cmt-compose-actions button');
  expect(await api('GET',path+'/comments')).toHaveLength(3);
  await page.click('.idp-actions button:has-text("Bearbeiten")');
  await page.fill('#idea-f-tags','keep');
  await page.fill('#idea-f-due','2031-03-05');
  await page.click('[onclick="saveIdeaModal()"]');
  await expect(page.locator('#ideas-modal-bg')).toBeHidden();
  await page.reload();
  await expect(page.locator('#ideas-detail-panel')).toContainText('2031-03-05');
  expect((await api('GET',path)).tags).toEqual(['keep']);
});

test('AL-D4-002 wiki notification closes after five seconds',async ({page,lab})=>{
  await lab.login();
  await page.clock.install();
  await page.clock.pauseAt(new Date(Date.now()+2000));
  await page.evaluate(()=>showWikiStubToast('Test'));
  const toast=page.locator('#wiki-stub-toast');
  await page.clock.fastForward(4999);
  await expect(toast).toHaveClass(/show/);
  await page.clock.fastForward(1);
  await expect(toast).not.toHaveClass(/show/);
});
