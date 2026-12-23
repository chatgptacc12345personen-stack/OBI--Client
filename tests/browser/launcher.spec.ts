import {test,expect} from '@playwright/test';
test('real profile CRUD and persisted settings in prototype shell',async({page})=>{
 await page.goto('/');await expect(page.getByRole('heading',{name:'Willkommen bei OBI'})).toBeVisible();await page.getByRole('button',{name:'Profile',exact:true}).click();await page.getByRole('button',{name:'Profil erstellen'}).click();await page.getByRole('textbox',{name:'Name',exact:true}).fill('Integration');await page.getByRole('combobox',{name:'Minecraft',exact:true}).selectOption('1.21.11');await page.getByRole('button',{name:'Profil speichern'}).click();await page.getByRole('button',{name:/Integration.*Profil auswählen/}).click();await page.reload();await expect(page.locator('.profile strong')).toHaveText('Integration');await page.getByRole('button',{name:'Einstellungen',exact:true}).click();await page.getByRole('switch',{name:'Bewegte Szenen'}).click();await page.getByRole('combobox',{name:'Sprache'}).selectOption('en');await page.reload();await expect(page.locator('.native-stage')).toHaveClass(/still/);await expect(page.getByRole('heading',{name:'Welcome to OBI'})).toBeVisible();
});
test('all pages keep fixed shell, presets persist, dropdown overlays cards',async({page})=>{
 await page.goto('/');await expect(page.locator('.launcher')).toBeVisible();const size=await page.locator('.launcher').boundingBox();for(const name of ['Profile','Mods','AI Studio','Designs','Community','Einstellungen']){await page.getByRole('navigation').getByRole('button',{name,exact:true}).click();const next=await page.locator('.launcher').boundingBox();expect(next?.height).toBe(size?.height);expect(next?.width).toBe(size?.width);}
 await page.getByRole('navigation').getByRole('button',{name:'Designs',exact:true}).click();await page.getByRole('radio',{name:'Golden Hour'}).click();await page.getByRole('navigation').getByRole('button',{name:'Home',exact:true}).click();await expect(page.locator('.scene-meta')).toContainText('Golden Hour');await page.reload();await expect(page.locator('.scene-meta')).toContainText('Golden Hour');await page.locator('.profile-wrap > button').click();await expect(page.locator('#profile-menu')).toBeVisible();expect(await page.locator('#profile-menu').evaluate(el=>{const r=el.getBoundingClientRect();return el.contains(document.elementFromPoint(r.x+20,r.y+r.height-10))})).toBe(true);await page.locator('#profile-menu button').first().click();await expect(page.locator('#profile-menu')).toHaveCount(0);
 await page.setViewportSize({width:720,height:800});expect(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth)).toBe(true);
});
test('account dialog, reduced motion and visible network failure',async({page})=>{
 await page.emulateMedia({reducedMotion:'reduce'});await page.route('https://piston-meta.mojang.com/**',r=>r.abort());await page.goto('/');await expect(page.getByRole('alert')).toBeVisible();await expect(page.locator('.scene-picture')).toHaveCSS('animation-name','none');await page.getByRole('button',{name:'Konto ansehen'}).click();await expect(page.getByRole('dialog')).toBeVisible();await expect(page.getByRole('button',{name:'Mit Microsoft anmelden'})).toBeDisabled();await page.keyboard.press('Escape');await expect(page.getByRole('dialog')).toHaveCount(0);
});
test('home world switcher retints the launcher and persists',async({page})=>{
 await page.goto('/');await page.getByRole('button',{name:'Welt: Ocean'}).click();await expect(page.getByRole('button',{name:'Welt: Ocean'})).toHaveAttribute('aria-pressed','true');await expect(page.locator('.scene-meta')).toContainText('Ocean');await page.reload();await expect(page.locator('.scene-meta')).toContainText('Ocean');await page.getByRole('button',{name:'Welt: Amethyst'}).click();await expect(page.locator('.scene-meta')).toContainText('Amethyst');
});
test('account sits top right, launch card bottom right in full screen, mods page is honest in browser',async({page})=>{
 await page.setViewportSize({width:1920,height:1080});await page.goto('/');const chip=await page.getByRole('button',{name:'Konto ansehen'}).boundingBox();expect(chip!.y).toBeLessThan(40);expect(chip!.x+chip!.width).toBeGreaterThan(1840);const dock=await page.locator('.launch-card').boundingBox();expect(dock!.x+dock!.width).toBeGreaterThan(1800);expect(dock!.y).toBeGreaterThan(700);const worlds=await page.locator('.world-strip').boundingBox();expect(worlds!.x+worlds!.width).toBeLessThan(dock!.x);await expect(page.locator('.launch-card .launch-socket')).toBeVisible();
 await page.getByRole('navigation').getByRole('button',{name:'Mods',exact:true}).click();await expect(page.locator('.mod-callout')).toContainText('Desktop-App');await expect(page.getByRole('tab',{name:'Installiert'})).toBeVisible();
});
test('studio has no classic sword tab and the browser preview honestly has no AI',async({page})=>{
 await page.goto('/');await page.getByRole('navigation').getByRole('button',{name:'AI Studio'}).click();
 await expect(page.getByRole('button',{name:'Schwert (klassisch)'})).toHaveCount(0);
 await page.getByRole('button',{name:'Himmel',exact:true}).click();
 const before=await page.locator('.design-summary').textContent();
 await page.getByPlaceholder(/nordlicht/).fill('Himmel nur gelb');await page.keyboard.press('Enter');
 await expect(page.getByText(/In der Browser-Vorschau gibt es keine KI/).first()).toBeVisible();
 expect(await page.locator('.design-summary').textContent()).toBe(before);
});
test('studio tool kit builds a fake-hand karambit with the premium controls and saves it',async({page})=>{
 await page.goto('/');await page.getByRole('navigation').getByRole('button',{name:'AI Studio'}).click();
 await expect(page.locator('.preview3d canvas')).toBeVisible();
 await expect(page.getByRole('button',{name:'Wie im Spiel'})).toHaveAttribute('aria-pressed','true');
 await page.getByRole('button',{name:'Karambit',exact:true}).click();
 await expect(page.locator('.design-summary')).toContainText('Karambit');
 await page.getByRole('button',{name:'Schlag',exact:true}).click();await page.getByRole('button',{name:'Inspect',exact:true}).click();
 await page.getByRole('button',{name:'Frei drehen'}).click();await expect(page.locator('.preview3d canvas')).toBeVisible();
 await page.getByRole('button',{name:'Speichern'}).click();await expect(page.getByRole('heading',{name:'Deine Designs · Messer & Schwerter'})).toBeVisible();
 const set=page.getByRole('navigation',{name:/Dein Set im Spiel/});await expect(set).toBeVisible();
 await set.getByRole('button',{name:/^Axt/}).click();await expect(page.locator('.design-summary')).toContainText(/axt/i);
 await expect(page.locator('.saved-design')).toHaveCount(0); // only the axe's designs are listed
 await set.getByRole('button',{name:/^Messer/}).click();await expect(page.locator('.saved-design').first()).toContainText('Karambit');
});

test('studio has no effects, sound or HUD tab any more and the skin gets a 3D layer',async({page})=>{
 await page.goto('/');await page.getByRole('navigation').getByRole('button',{name:'AI Studio'}).click();
 for(const tab of ['Effekte','Sound','HUD'])await expect(page.getByRole('button',{name:tab,exact:true})).toHaveCount(0);
 await page.getByRole('button',{name:'Skin',exact:true}).click();
 await page.getByText('Mehr: 3D-Layer').click();await expect(page.getByRole('button',{name:'3D-Layer an'})).toBeVisible();
 await expect(page.getByRole('button',{name:'3D-Layer im Spiel'})).toBeVisible();
});

test('crosshair, animations and block outline each have their own tab and keep their settings',async({page})=>{
 const studio=async(area:string,part:string)=>{await page.getByRole('navigation').getByRole('button',{name:'AI Studio'}).click();await page.getByRole('button',{name:area,exact:true}).click();await page.getByRole('tab',{name:part,exact:true}).click();};
 await page.goto('/');await studio('Fadenkreuz','Fadenkreuz');
 await page.getByRole('button',{name:'Punkt',exact:true}).click();await expect(page.getByRole('button',{name:'Punkt',exact:true})).toHaveAttribute('aria-pressed','true');
 await page.getByRole('button',{name:'Im Spiel nutzen'}).click();
 await studio('Waffen','Bewegung');await expect(page.getByRole('checkbox',{name:/Flügel tragen/})).toHaveCount(0);await expect(page.getByRole('button',{name:'Inspect abspielen'})).toBeVisible();
 await page.getByRole('button',{name:'Sanft',exact:true}).click();await expect(page.getByRole('button',{name:'Sanft',exact:true})).toHaveAttribute('aria-pressed','true');
 await page.getByRole('button',{name:'Im Spiel nutzen'}).click();await expect(page.getByRole('status')).toContainText('Gespeichert');
 await studio('Fadenkreuz','Blockrand');await page.getByRole('checkbox',{name:'Eigener Blockrand'}).check();
 await page.getByRole('button',{name:'Im Spiel nutzen'}).click();await expect(page.getByRole('status')).toContainText('Gespeichert');
 await page.reload();await studio('Fadenkreuz','Fadenkreuz');await expect(page.getByRole('button',{name:'Punkt',exact:true})).toHaveAttribute('aria-pressed','true');
 await studio('Waffen','Bewegung');await expect(page.getByRole('button',{name:'Sanft',exact:true})).toHaveAttribute('aria-pressed','true');
 await studio('Fadenkreuz','Blockrand');await expect(page.getByRole('checkbox',{name:'Eigener Blockrand'})).toBeChecked();
});

test('launcher style is picked under Designs, applied to the whole app and kept after reload',async({page})=>{
 await page.goto('/');await page.getByRole('navigation').getByRole('button',{name:'Designs'}).click();
 await page.getByRole('radio',{name:/^Block/}).click();
 await expect(page.locator('html')).toHaveAttribute('data-ui','block');
 await page.reload();await expect(page.locator('html')).toHaveAttribute('data-ui','block');
 await page.getByRole('navigation').getByRole('button',{name:'Designs'}).click();
 await page.getByRole('radiogroup',{name:'Stil'}).getByRole('radio',{name:/^Obsidian/}).click();await expect(page.locator('html')).toHaveAttribute('data-ui','obsidian');
 await page.getByLabel('Eigene Akzentfarbe').fill('#12ab34');await expect(page.locator('.look-own')).toHaveClass(/picked/);
});

test('skin editor builds a skin with the controls, wears it and keeps it after reload',async({page})=>{
 await page.goto('/');await page.getByRole('navigation').getByRole('button',{name:'AI Studio'}).click();await page.getByRole('button',{name:'Skin',exact:true}).click();await page.getByText('Selbst zusammenstellen').click();
 await expect(page.getByRole('img',{name:'3D-Vorschau deines Skins'})).toBeVisible();
 await page.getByRole('radio',{name:'Ninja'}).click();await page.getByRole('button',{name:'Schmale Arme'}).click();
 await expect(page.locator('.skin-editor .design-summary')).toContainText('Ninja, schmale Arme');
 await expect(page.getByRole('radio',{name:'Ninja'})).toHaveAttribute('aria-checked','true');
 await page.getByRole('button',{name:'Im Spiel nutzen'}).click();await expect(page.getByRole('status')).toContainText('Gespeichert');
 await page.reload();await page.getByRole('navigation').getByRole('button',{name:'AI Studio'}).click();await page.getByRole('button',{name:'Skin',exact:true}).click();
 await expect(page.getByText('Im Spiel aktiv')).toBeVisible();await page.getByText('Selbst zusammenstellen').click();await expect(page.getByRole('radio',{name:'Ninja'})).toHaveAttribute('aria-checked','true');
 await page.getByRole('button',{name:'Im Spiel aus'}).click();await expect(page.getByText('Nicht im Spiel')).toBeVisible();
});

test('items area: choose a look, use it, it stays after a reload',async({page})=>{
 await page.goto('/');await page.getByRole('navigation').getByRole('button',{name:'AI Studio',exact:true}).click();await page.getByRole('button',{name:'Items',exact:true}).click();
 await page.getByRole('button',{name:'Obsidian',exact:true}).click();
 await page.getByRole('button',{name:'Herz',exact:true}).click();
 await page.getByRole('button',{name:'Rubin',exact:true}).click();
 await page.getByRole('button',{name:'Im Spiel nutzen',exact:true}).click();
 await expect(page.getByRole('button',{name:'Im Spiel aktiv'})).toBeDisabled();
 await page.reload();await page.getByRole('navigation').getByRole('button',{name:'AI Studio',exact:true}).click();await page.getByRole('button',{name:'Items',exact:true}).click();
 await page.getByRole('button',{name:'Obsidian',exact:true}).click();
 await expect(page.getByRole('button',{name:'Im Spiel aktiv'})).toBeVisible();
});test('a new version opens one big message, only once, and tells Windows once',async({page})=>{
 await page.addInitScript(()=>{const w=window as any;w.isTauri=true;w.alerts=JSON.parse(sessionStorage.getItem('alerts')||'[]');let n=1;
  w.__TAURI_EVENT_PLUGIN_INTERNALS__={unregisterListener(){}};
  w.__TAURI_INTERNALS__={metadata:{currentWindow:{label:'main'},currentWebview:{label:'main',windowLabel:'main'}},transformCallback:()=>n++,unregisterCallback(){},invoke:async(c:string,a:any)=>{
   if(c==='plugin:updater|check')return{rid:1,available:true,currentVersion:'1.0.5',version:'9.9.9',body:'',rawJson:{}};
   if(c==='plugin:app|version')return'1.0.5';if(c==='update_alert'){w.alerts.push(a);sessionStorage.setItem('alerts',JSON.stringify(w.alerts));return}
   if(c==='portable'||c==='friends_on')return false;if(c==='account_status')return{configured:true,account:null};if(c==='restore_account')return null;
   if(c==='plugin:event|listen')return n++;return/^(versions|news|scan_import_profiles|mod_)/.test(c)?[]:/config/.test(c)?null:Promise.reject('not in this test')}}});
 await page.goto('/');const d=page.getByRole('dialog',{name:'OBI 9.9.9 ist da'});await expect(d).toBeVisible({timeout:10000});
 await expect(d.getByRole('button',{name:'Jetzt aktualisieren'})).toBeFocused();
 if(process.env.SHOT){await page.waitForTimeout(600);await page.screenshot({path:process.env.SHOT});}
 await d.getByRole('button',{name:'Später'}).click();await expect(d).toHaveCount(0);await expect(page.locator('.update-pill')).toContainText('9.9.9');
 await page.reload();await expect(page.locator('.update-pill')).toContainText('9.9.9',{timeout:10000});await page.waitForTimeout(3500);await expect(page.getByRole('dialog')).toHaveCount(0);
 expect(await page.evaluate(()=>(window as any).alerts)).toEqual([{version:'9.9.9',en:false}]);
});
test('a saved sky says whether it is on and goes into the game with one click, rare preset settings stay folded',async({page})=>{
 await page.goto('/');await page.getByRole('navigation').getByRole('button',{name:'AI Studio'}).click();await page.getByRole('button',{name:'Himmel',exact:true}).click();
 await page.getByRole('textbox',{name:'Name',exact:true}).fill('Testhimmel');await page.getByRole('button',{name:'Speichern',exact:true}).click();
 await expect(page.getByText(/noch nicht eingeschaltet/)).toBeVisible();
 await page.getByRole('button',{name:'Im Spiel nutzen: Testhimmel'}).click();await expect(page.getByRole('button',{name:'Im Spiel aus: Testhimmel'})).toHaveAttribute('aria-pressed','true');
 await page.reload();await page.getByRole('navigation').getByRole('button',{name:'AI Studio'}).click();await page.getByRole('button',{name:'Himmel',exact:true}).click();await expect(page.getByRole('button',{name:'Im Spiel aus: Testhimmel'})).toBeVisible();
 await page.getByRole('button',{name:'Grafik & FPS',exact:true}).click();await expect(page.getByText('Mipmap')).toBeHidden();await page.getByText('Mehr Einstellungen').click();await expect(page.getByText('Mipmap')).toBeVisible();
});
test('one profile: rare tools live in its editor, the button on Home opens it right away',async({page})=>{
 await page.goto('/');await page.locator('.launch-card').getByRole('button',{name:'Profil bearbeiten'}).click();
 await expect(page.getByRole('heading',{name:'Profil bearbeiten'})).toBeVisible();await expect(page.getByRole('button',{name:'Duplizieren'})).toBeHidden();
 await page.getByText('Mehr: Bild').click();await expect(page.getByRole('button',{name:'Löschen'})).toBeDisabled();
 await page.getByRole('button',{name:'Duplizieren'}).click();await expect(page.locator('.profile-tile')).toHaveCount(2);await expect(page.locator('.native-editor')).toHaveCount(0);
 await page.getByRole('navigation').getByRole('button',{name:'Home',exact:true}).click();await page.getByRole('navigation').getByRole('button',{name:'Profile',exact:true}).click();await expect(page.locator('.native-editor')).toHaveCount(0);
});
test('the tour starts from the settings, points at every place and can be left at any time',async({page})=>{
 await page.goto('/');const start=async()=>{await page.getByRole('navigation').getByRole('button',{name:'Einstellungen',exact:true}).click();await page.getByRole('button',{name:'Tour starten'}).click();};
 await start();const box=page.locator('.tour-box');
 for(let i=1;i<=15;i++){await expect(box).toContainText(i+' / 15');if(i<15)await expect(page.locator('.tour-hole')).toBeVisible({timeout:15000});await page.waitForTimeout(700);if(process.env.SHOTS)await page.screenshot({path:process.env.SHOTS+'/tour-'+i+'.png'});
  const b=(await box.boundingBox())!;expect(b.x>=0&&b.y>=0&&b.x+b.width<=1280&&b.y+b.height<=900).toBe(true);
  await box.getByRole('button',{name:i<15?'Weiter':'Fertig'}).click();}
 await expect(box).toHaveCount(0);await expect(page.locator('.launch-card')).toBeVisible();
 await start();await page.keyboard.press('ArrowRight');await expect(box).toContainText('2 / 15');await page.keyboard.press('Escape');await expect(box).toHaveCount(0);
});
test('the tour is offered once after signing in',async({page})=>{
 await page.addInitScript(()=>{const w=window as any;w.isTauri=true;let n=1;w.__TAURI_EVENT_PLUGIN_INTERNALS__={unregisterListener(){}};
  w.__TAURI_INTERNALS__={metadata:{currentWindow:{label:'main'},currentWebview:{label:'main',windowLabel:'main'}},transformCallback:()=>n++,unregisterCallback(){},invoke:async(c:string)=>{
   if(c==='plugin:updater|check')return null;if(c==='plugin:app|version')return'1.0.7';if(c==='portable'||c==='friends_on')return false;
   if(c==='account_status')return{configured:true,account:{id:'0',name:'Steve'}};if(c==='plugin:event|listen')return n++;
   return/^(versions|news|scan_import_profiles|mod_)/.test(c)?[]:/config/.test(c)?null:Promise.reject('not in this test')}}});
 await page.goto('/');const d=page.getByRole('dialog',{name:'Kurze Tour durch OBI?'});await expect(d).toBeVisible({timeout:10000});
 await d.getByRole('button',{name:'English'}).click();const en=page.getByRole('dialog',{name:'A short tour of OBI?'});await expect(en).toBeVisible();await en.getByRole('button',{name:'Deutsch'}).click();
 await d.getByRole('button',{name:'Nein, danke'}).click();await expect(d).toHaveCount(0);
 await page.reload();await expect(page.getByRole('heading',{name:/Steve/})).toBeVisible();await page.waitForTimeout(4000);await expect(d).toHaveCount(0);
});
test('the tour waits until the credits window is closed',async({page})=>{
 await page.addInitScript(()=>{const w=window as any;w.isTauri=true;let n=1;w.__TAURI_EVENT_PLUGIN_INTERNALS__={unregisterListener(){}};
  w.__TAURI_INTERNALS__={metadata:{currentWindow:{label:'main'},currentWebview:{label:'main',windowLabel:'main'}},transformCallback:()=>n++,unregisterCallback(){},invoke:async(c:string)=>{
   if(c==='scan_import_profiles')return new Promise(r=>{w.scanDone=()=>r([])});
   if(c==='plugin:updater|check')return null;if(c==='plugin:app|version')return'1.0.7';if(c==='portable'||c==='friends_on')return false;
   if(c==='account_status')return{configured:true,account:{id:'0',name:'Steve'}};if(c==='plugin:event|listen')return n++;
   return/^(versions|news|mod_)/.test(c)?[]:/config/.test(c)?null:Promise.reject('not in this test')}}});
 await page.goto('/');await page.getByRole('button',{name:'Schlüssel einlösen',exact:true}).click();const credits=page.getByRole('dialog',{name:'Schlüssel einlösen'}),d=page.getByRole('dialog',{name:'Kurze Tour durch OBI?'});
 await expect(credits).toBeVisible();await page.evaluate(()=>(window as any).scanDone());await page.waitForTimeout(4000);await expect(d).toHaveCount(0);await expect(credits).toBeVisible();
 await page.keyboard.press('Escape');await expect(credits).toHaveCount(0);await expect(d).toBeVisible();
});
