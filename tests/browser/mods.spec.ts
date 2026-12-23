import {test,expect,type Page} from '@playwright/test';
// The desktop bridge as a stand-in: commands answer from `w.answers`, w.fire(event,payload) sends backend events.
const change=(title:string,from='',to='',reason='',detail='')=>({title,file:title.toLowerCase().replace(/ /g,'-')+'.jar',from,to,reason,detail});
const report={checkedAt:Math.floor(Date.now()/1000),gameVersion:'1.21.11',loader:'fabric',total:14,updated:[change('Sodium','0.8.0','0.8.15'),change('Iris Shaders','1.9.0','1.10.4'),change('Lithium','0.20.0','0.21.2')],added:[change('Fabric API','','0.141.7','Sodium')],switchedOff:[change('Old Menu','1.0.0','','minecraft')],switchedOn:[],kept:[],unknown:['Old Menu','Mein Mod'],failed:[],backup:'1'};
async function desktop(page:Page,en=false){
 await page.addInitScript(({report,en})=>{const w=window as any;w.isTauri=true;w.calls=[];localStorage.setItem('obi-tour','1');let n=1;const cbs:any={},on:any={};
  w.config={schemaVersion:1,activeProfile:'p1',profiles:[{id:'p1',name:'Mein Fabric',version:'1.21.11',loader:'fabric',ram:4096,jvmArgs:[],gameDirectory:''}],settings:{language:en?'en':'de',accent:'#9F86F0',animations:true,blur:false,gameDirectory:'',ram:4096,launchBehavior:'keep',world:'',aiEnabled:true,communityServer:'',uiStyle:'obsidian'}};
  w.update={fingerprint:'',lastCheck:report.checkedAt,lastChange:null,last:null,paused:false,held:{}};
  const mod=(title:string,enabled=true)=>({projectId:'x'+title,versionId:'v',title,versionNumber:'1.0',fileName:title.toLowerCase().replace(/ /g,'-')+'.jar',iconUrl:null,requiredBy:null,enabled});
  w.mods=[mod('Sodium'),mod('Iris Shaders'),mod('Lithium'),{...mod('Old Menu',false),projectId:''}];
  w.fire=(event:string,payload:any)=>(on[event]||[]).forEach((id:number)=>cbs[id]?.({event,id,payload}));
  w.__TAURI_EVENT_PLUGIN_INTERNALS__={unregisterListener(){}};
  w.__TAURI_INTERNALS__={metadata:{currentWindow:{label:'main'},currentWebview:{label:'main',windowLabel:'main'}},transformCallback:(f:any)=>{cbs[n]=f;return n++},unregisterCallback(id:number){delete cbs[id]},invoke:async(c:string,a:any)=>{
   if(c==='plugin:event|listen'){(on[a.event]??=[]).push(a.handler);return a.handler}
   if(/^(mods_|repair_|mod_toggle|launch|save_config)/.test(c))w.calls.push([c,a]);
   if(c==='load_config')return JSON.parse(JSON.stringify(w.config));if(c==='save_config'){w.config=a.config;return}
   if(c==='account_status'||c==='restore_account')return c==='restore_account'?{name:'Steve',uuid:'0'.repeat(32),skin_data_url:null}:{configured:true,account:{name:'Steve',uuid:'0'.repeat(32),skin_data_url:null}};
   if(c==='mods_update_state')return w.update;if(c==='mod_list')return a.kind==='mod'?w.mods:[];
   if(c==='mods_update'){w.update={...w.update,last:report,lastChange:report,paused:false};return report}
   if(c==='mods_update_undo'){w.update={...w.update,lastChange:null,paused:true};return}
   if(c==='launch')return new Promise((ok,no)=>{w.endLaunch=(e:string)=>e?no(e):ok('')});
   if(c==='repair_now'||c==='repair_undo')return;
   if(c==='mod_search')return{hits:[],offset:0,total:0};if(c==='versions')return[{id:'1.21.11',type:'release',url:'',sha1:''}];
   if(c==='portable'||c==='friends_on')return false;return/^(news|scan_import|mod_)/.test(c)?[]:Promise.reject('not in this test')}}},{report,en});
 await page.goto('/');
}
const shot=async(page:Page,name:string)=>{if(process.env.SHOTS){await page.waitForTimeout(name.startsWith('mods')?2500:400);await page.screenshot({path:`${process.env.SHOTS}/${name}.png`})}};
const fire=(page:Page,event:string,payload:unknown)=>page.evaluate(([e,p])=>(window as any).fire(e,p),[event,payload] as const);
const round=(o:object)=>({cause:'missing-dependency',evidence:"Mod 'Sodium' (sodium) 0.8 requires any version of fabric-api, which is missing!",name:'Sodium',fixes:[{kind:'updateMods'}],report,...o});

test('installed mods: update now, what changed in plain words, take it back, automatic off',async({page})=>{
 await desktop(page);await page.getByRole('navigation').getByRole('button',{name:'Mods',exact:true}).click();await page.getByRole('tab',{name:/Installiert/}).click();
 const box=page.getByRole('region',{name:'Mods aktuell halten'});await expect(box).toContainText('neueste Version für Minecraft 1.21.11');
 await box.getByRole('button',{name:'Jetzt aktualisieren'}).click();
 await expect(box).toContainText('3 Mods aktualisiert, Fabric API ergänzt, Old Menu ausgeschaltet');
 await expect(box).toContainText('Old Menu ist aus');await expect(box).toContainText('Gibt es noch nicht für Minecraft 1.21.11');
 await expect(box).toContainText('Bei Modrinth nicht gefunden, bleibt unverändert: Mein Mod.');
 await shot(page,'mods-kurz');
 await box.getByText('Anzeigen').click();await expect(box).toContainText('0.8.0 → 0.8.15');await expect(box).toContainText('gebraucht von Sodium');
 await shot(page,'mods-liste');
 await box.getByRole('button',{name:'Dieses Update zurücknehmen'}).click();await expect(box).toContainText('Pausiert');await expect(box).not.toContainText('Old Menu ist aus');
 await box.getByRole('switch').click();await expect(box.getByRole('switch')).toHaveAttribute('aria-checked','false');
 expect(await page.evaluate(()=>(window as any).config.settings.modUpdates)).toBe(false);
 await page.setViewportSize({width:720,height:800});expect(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth)).toBe(true);
});
test('a start crash is repaired in view: cause, change, undo, log folded away',async({page})=>{
 await desktop(page);await page.locator('.launch-card .launch').click();
 const card=page.locator('.repair'),log=page.locator('.launch-log pre');await expect(log).toBeVisible();
 await fire(page,'mods-updated',report);await expect(page.locator('.mods-note')).toContainText('3 Mods aktualisiert');
 await fire(page,'game-status','running');await fire(page,'game-log','Minecraft exited: Some(1)');await fire(page,'game-status','stopped');
 await fire(page,'repair',{profileId:'p1',state:'working',rounds:[],left:null});await expect(card).toContainText('OBI sucht den Fehler');await expect(log).toBeHidden();
 await fire(page,'repair',{profileId:'p1',state:'restarting',rounds:[round({})],left:null});await expect(card).toContainText('Versuch 1 von 3');
 await expect(card).toContainText('„Sodium“ braucht eine andere Mod, die gefehlt hat.');await expect(card.getByRole('button',{name:'Rückgängig'})).toHaveCount(0);
 await shot(page,'start-repariert-gerade');
 await fire(page,'game-status','running');
 const two=[round({}),round({cause:'entrypoint',name:'Lithium',report:null,fixes:[{kind:'restoreMod',file:'l.jar',name:'Lithium'}],evidence:'Could not execute entrypoint stage'})];
 await fire(page,'repair',{profileId:'p1',state:'fixed',rounds:two,left:null});await expect(card).toContainText('Startfehler behoben');await expect(card).toContainText('„Lithium“ auf die vorige Version zurückgesetzt');
 await fire(page,'game-log','Minecraft exited: Some(0)');await fire(page,'game-status','stopped');await page.waitForFunction(()=>(window as any).endLaunch);await page.evaluate(()=>(window as any).endLaunch(''));
 await expect(card.getByRole('button',{name:'Rückgängig'})).toHaveCount(2);await shot(page,'start-behoben');
 await card.getByRole('button',{name:'Rückgängig'}).last().click();
 expect(await page.evaluate(()=>(window as any).calls.filter((c:any)=>c[0]==='repair_undo'))).toEqual([['repair_undo',{profileId:'p1',round:1}]]);
 await page.getByRole('button',{name:'Log',exact:true}).click();await expect(log).toBeVisible();
});
test('unknown crash is said honestly, a later crash has the button (English)',async({page})=>{
 await desktop(page,true);await page.locator('.launch-card .launch').click();await fire(page,'game-status','running');await fire(page,'game-log','Minecraft exited: Some(1)');await fire(page,'game-status','stopped');
 await page.waitForFunction(()=>(window as any).endLaunch); await page.evaluate(()=>(window as any).endLaunch('Minecraft stopped with exit code Some(1). See launcher logs.'));
 await page.getByRole('button',{name:'Repair automatically'}).click();expect(await page.evaluate(()=>(window as any).calls.at(-1))).toEqual(['repair_now',{profileId:'p1'}]);
 await fire(page,'repair',{profileId:'p1',state:'unknown',rounds:[],left:null});await expect(page.locator('.repair')).toContainText('So OBI changed nothing');
 await fire(page,'repair',{profileId:'p1',state:'ready',rounds:[round({report:null,cause:'memory',name:'',fixes:[{kind:'ram',from:4096,to:6144}]})],left:null});
 await expect(page.locator('.repair')).toContainText('Memory changed from 4 to 6 GB');await shot(page,'spaeter-repariert-en');
 await page.locator('.repair').getByRole('button',{name:'Start Minecraft'}).click();await expect.poll(()=>page.evaluate(()=>(window as any).calls.at(-1)[0])).toBe('launch');
});
