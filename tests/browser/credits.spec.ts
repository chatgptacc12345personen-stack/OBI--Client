import {expect,test} from '@playwright/test';
test('credits panel: balance, prices, the switch and a code; Premium is nowhere',async({page})=>{
 await page.addInitScript(()=>{const w=window as any;w.isTauri=true;w.calls=[];let n=1,on=false,credits=150;
  w.__TAURI_EVENT_PLUGIN_INTERNALS__={unregisterListener(){}};
  w.__TAURI_INTERNALS__={metadata:{currentWindow:{label:'main'},currentWebview:{label:'main',windowLabel:'main'}},transformCallback:()=>n++,unregisterCallback(){},invoke:async(c:string,a:any)=>{
   if(c==='ai_quota')return{plan:'free',premium:false,left:4,limit:20,free:20,resetsAt:1798848000000,credits:on?credits:null,prices:{normal:10,web:25,picture:40},payOn:on,hasKey:false};
   if(c==='ai_pay_set'){on=a.on;w.calls.push(c+a.on);return}
   if(c==='credits_redeem'){if(a.code==='OBI-2222-2222-2222-2222')throw'Shop: bad_code';credits+=500;return{credits,key:false}}
   if(c==='plugin:app|version')return'1.0.7';
   if(c==='portable'||c==='friends_on')return false;if(c==='account_status'||c==='restore_account')return{configured:true,account:null};
   if(c==='plugin:event|listen')return n++;return/^(versions|news|scan_import_profiles|mod_)/.test(c)?[]:/config|updater/.test(c)?null:Promise.reject('not in this test')}}});
 await page.goto('/');const b=page.getByRole('button',{name:'Schlüssel einlösen',exact:true});await expect(b).toContainText('KI 4 frei');await b.click();
 const d=page.getByRole('dialog',{name:'Schlüssel einlösen'});await expect(d).toContainText('4 von 20 kostenlosen KI-Anfragen');await expect(d).toContainText('mit einem Bild 40');
 const s=d.getByRole('switch',{name:'Credits für die KI benutzen'});await expect(s).toHaveAttribute('aria-checked','false');await s.click();
 await expect(s).toHaveAttribute('aria-checked','true');await expect(b).toContainText('150');expect(await page.evaluate(()=>(window as any).calls)).toEqual(['ai_pay_settrue']);
 const code=d.getByRole('textbox',{name:'Schlüssel'});
 await code.fill('OBI-2222-2222-2222-2222');await d.getByRole('button',{name:'Einlösen'}).click();await expect(d.getByRole('status')).toContainText('Diesen Code gibt es nicht');
 await code.fill('OBI-3333-3333-3333-3333');await d.getByRole('button',{name:'Einlösen'}).click();await expect(d.getByRole('status')).toContainText('650 Credits');
 if(process.env.SHOT_CREDITS){await page.waitForTimeout(6000);await page.screenshot({path:process.env.SHOT_CREDITS});}
 // the news card may tell that Premium is gone, nothing else may name it
 await page.locator('.news').evaluate(e=>e.remove());await expect(page.locator('body')).not.toContainText('Premium');
});
