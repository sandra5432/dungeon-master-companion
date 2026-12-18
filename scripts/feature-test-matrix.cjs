// Validate the desktop feature inventory and render a self-contained searchable view.
const fs=require('node:fs');
const read=p=>fs.readFileSync(p,'utf8');
const files=fs.readdirSync('docs').filter(f=>/^features.*\.md$/.test(f));
const rows=files.flatMap(f=>read('docs/'+f).split(/\r?\n/)
  .filter(l=>l.startsWith('| AL-')).map(l=>l.split('|').slice(1,-1).map(c=>c.trim())));
const md=read('docs/feature-test-matrix.md').replaceAll('\r',''), esc=s=>s.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;');
const counts=[0,0,0,0], groups={};
let area, areas=[], body='', extras='',ids=[], links=0;
function refs(s){return esc(s).replace(/\[(.*?)\]\((.+?)#L(\d+)\)/g,(_,label,file,line)=>{
 const p=require('path').posix.normalize('docs/'+file);const source=read(p).split('\n')[line-1];if(!source?.trim() || (label.startsWith('AL-') && !source.startsWith('| '+label+' |'))) {
   throw Error('Ungültiger Verweis '+file+'#L'+line+' für '+label);
 }
 links++;return '<a target="_blank" rel="noopener" title="'+esc(p+':'+line)+'" href="../'+esc(p)+'#L'+line+'">'+label+'</a>';
});}
for(const l of md.split('\n')){
 if(/^## [A-Z]\d? – /.test(l)){area=l.split(' – ')[1];areas.push(area)}
 if(l.startsWith('| [AL-')){
 const [id,n,s,c,t,g]=l.split('|').slice(1,-1).map(a=>a.trim());if(!g)throw Error(l);
 const code=id.match(/\[(.*?)\]/)[1]; ids.push(code);
 const group = code.split('-')[1].toLowerCase();
 const stats = groups[group] ??= [0,0,0,0];
 const index = ['Alle','Kern geprüft','Teilweise','Offen'].indexOf(s);
 if(index<1 || !t.includes('#L') || (index===1)!==(g==='—')) throw Error('Status oder Beleg fehlt bei '+code);
 stats[0]++; stats[index]++; counts[0]++; counts[index]++;
 const r=rows.find(x=>x[0]===code);if(!r||r[1]!==n)throw Error(code);
 body+='<tr data-area="'+area+'" data-status="'+s+'"><td>'+refs(id)+'<strong>'+esc(n)+'</strong><small>'+area+'</small></td><td><span>'+s+'</span></td><td>'+esc(c)+'</td><td>'+esc(g)+'</td><td>'+refs(t)+'</td></tr>';
 }else if(/^\| [^[][^|]+\|[^|]+\| \[(Browser|Java|API)/.test(l))extras+='<li>'+l.split('|').slice(1,-1).map(refs).join(' · ')+'</li>';
}
if(ids.length!==rows.length||new Set(ids).size!==rows.length||areas.length!==Object.keys(groups).length)throw Error('integrity');
for (const [area,nums] of Object.entries(groups)) {
 if(!md.includes('](#bereich-'+area+') | '+nums.join(' | ')+' |')) throw Error('Summen im Bereich '+area);
}
if (!md.includes('| **Gesamt** | **'+counts.join('** | **')+'** |')) throw Error('Gesamtsumme');
for (const dir of ['e2e','backend/src/test/e2e']) {
 for (const f of fs.readdirSync(dir).filter(f=>f.endsWith('.spec.js')&&!f.includes('mobile'))) {
  for (const id of read(dir+'/'+f).match(/AL-[A-Z]\d?-\d{3}/g)||[]) {
   if(!ids.includes(id))throw Error(f+' unbekannte ID '+id);
   if(f.startsWith('matrix-')){
    const record=md.split('\n').find(l=>l.startsWith('| ['+id+']'));
    const number=read(dir+'/'+f).split('\n').findIndex(l=>l.startsWith('test(')&&l.includes(id))+1;
    if(!record.includes('../'+dir+'/'+f+'#L'+number+')'))throw Error('Fehlender Testverweis '+f+' '+id);
   }
  }
 }
}
fs.mkdirSync('target',{recursive:true});
console.log(ids.length+' IDs, '+areas.length+' Bereiche, '+links+' Verweise geprüft');
const lastRun=md.match(/^\*\*Letzter Testlauf\*\* (.+)$/m)?.[1];
const html=`<!DOCTYPE html><html lang="de"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Pardur · Feature-Test-Matrix</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#f6f7f5;font:15px/1.48 system-ui;color:#192f34}main{max-width:1550px;margin:auto;padding:32px 4vw}h1{font-size:36px;margin:6px 0;letter-spacing:-1.3px}p{margin:4px 0 15px}header{font-weight:700;letter-spacing:.12em;font-size:12px;color:#35655e}nav,section{display:flex;flex-wrap:wrap;gap:10px;margin:18px 0}button,input,select{font:inherit;padding:10px 16px;border:1px solid #ccd6d2;border-radius:8px;color:inherit;background:white}button{cursor:pointer}nav button{flex:1;text-align:left;min-width:145px;font-weight:600}b{font-size:26px;display:block}button[aria-pressed=true]{background:#153e41;color:white;border-color:#153e41}input{flex:1;min-width:210px}output{align-self:center;font-weight:600}table{width:100%;border-spacing:0;background:white;min-width:930px}th,td{text-align:left;padding:14px;vertical-align:top;border-bottom:1px solid #dfe6e2}th{background:#e5ebe8}td:first-child{width:21%}td:nth-child(3),td:nth-child(4){width:27%}td:last-child{width:13%}td strong,small{display:block}small{color:#5d7274}a{color:#146264;text-underline-offset:3px}td a{font-size:13px;white-space:nowrap}tr:hover{background:#fafbf9}span{padding:4px 9px;border-radius:5px;font-weight:650;font-size:13px;white-space:nowrap;background:#daf2e7;color:#12654f}[data-status=Offen] span{background:#fce1df;color:#992b30}[data-status=Teilweise] span{background:#fff0cd;color:#755014}details{margin:14px 0}summary{cursor:pointer;font-weight:600}div{overflow:auto;max-height:68vh;border:1px solid #dae2de;border-radius:10px}th{position:sticky;top:0}li{margin:8px 0}
</style><main><header>PARDUR &nbsp; / &nbsp; ${esc(md.match(/Stand ([\d.]+)/)[1])} &nbsp; / &nbsp; DESKTOP · API · BACKEND</header>
<h1>Feature-Test-Matrix</h1><p>${ids.length} dokumentierte Feature-IDs. Mobile ist ausgenommen. <a href="../docs/feature-test-matrix.md">Zur Projektdatei</a></p>
${lastRun ? '<p><strong>Letzter Testlauf</strong> '+esc(lastRun)+'</p>' : ''}
<nav>${['Alle','Kern geprüft','Teilweise','Offen'].map((s,i)=>'<button data-state="'+s+'" aria-pressed="'+(i===0)+'"><b>'+counts[i]+'</b>'+s+'</button>').join('')}</nav>
<details><summary>Bewertung und Grenzen</summary><p>„Kern geprüft“ belegt das zentrale Ergebnis. „Teilweise“ weist auf fehlende Schritte oder Simulationen hin. „Offen“ bezeichnet fehlende direkte Prüfungen. Die Zahlen beziehen sich auf Feature-IDs, auch wenn Abläufe überlappen. Die Links führen zu lokalen Quelltexten und Testgruppen im Projekt. Die Anwendung und ChatGPT wurden nicht live miteinander getestet.</p><ul>${extras}</ul></details>
<section><input type="search" aria-label="Suche" placeholder="ID, Funktion oder Testfall suchen"><select aria-label="Bereich"><option value="">Alle Bereiche</option>${areas.map(a=>'<option>'+a+'</option>').join('')}</select><button id="reset">Zurücksetzen</button><output aria-live="polite">${ids.length} Treffer</output></section>
<div><table><thead><tr><th>Feature</th><th>Status</th><th>Geprüft bzw. beobachtet</th><th>Nächster Test oder Klärung</th><th>Belege</th></tr></thead><tbody>${body}</tbody></table></div></main>
<script>
const field=document.querySelector('input'), area=document.querySelector('select'), buttons=[...document.querySelectorAll('nav button')];
let state='Alle';
/** Filter the local snapshot without network requests. */
function filter(){
 let count=0;
 for(const row of document.querySelectorAll('tbody tr')){
 row.hidden=(state!=='Alle'&&row.dataset.status!==state)||(area.value&&area.value!==row.dataset.area)||!row.textContent.toLowerCase().includes(field.value.trim().toLowerCase());
 if(!row.hidden)count++;
 }
 document.querySelector('output').textContent=count+' Treffer';
 for(const b of buttons)b.setAttribute('aria-pressed',String(b.dataset.state===state));
}
buttons.forEach(b=>b.onclick=()=>{state=b.dataset.state;filter()});
field.oninput=area.onchange=filter;
document.querySelector('#reset').onclick=()=>{field.value=area.value='';state='Alle';filter()};
</script></html>`;
fs.writeFileSync('target/feature-test-matrix.html',html,'utf8');
