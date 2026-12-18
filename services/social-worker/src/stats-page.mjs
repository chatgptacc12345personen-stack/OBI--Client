// The private overview: https://obi-social.obiclient.workers.dev/zahlen#<key>. The page itself holds no numbers;
// it asks /api/stats with the key, which stays in this browser. scripts/zahlen.ps1 makes the shortcut.
export const PAGE_HEADERS = {
  "content-type": "text/html; charset=utf-8", "cache-control": "no-store", "x-content-type-options": "nosniff", "referrer-policy": "no-referrer", "x-robots-tag": "noindex, nofollow",
  "content-security-policy": "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; img-src data:; frame-ancestors 'none'; base-uri 'none'; form-action 'none'",
};
export const PAGE = String.raw`<!doctype html>
<html lang="de"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="robots" content="noindex"><title>OBI Zahlen</title>
<style>
:root{color-scheme:dark;--bg:#0b0912;--card:#14111e;--line:#272236;--text:#f1edf9;--soft:#a49bb8;--a:#9b7bff}
*{box-sizing:border-box;margin:0}
body{background:var(--bg);color:var(--text);font:15px/1.45 "Instrument Sans",system-ui,"Segoe UI",sans-serif;padding:28px 20px 48px}
main{max-width:1120px;margin:auto;display:grid;gap:16px}
header{display:flex;flex-wrap:wrap;align-items:center;gap:12px}
h1{font-size:26px;letter-spacing:-.02em;margin-right:auto}h1 span{color:var(--a)}
h2{font-size:16px}small,.soft{color:var(--soft);font-size:13px}
button{font:inherit;font-size:14px;color:var(--soft);background:none;border:1px solid var(--line);border-radius:9px;padding:7px 13px;cursor:pointer}
button:hover{color:var(--text)}button[aria-pressed=true]{color:var(--text);background:#2a2144;border-color:var(--a)}
button:focus-visible{outline:2px solid var(--a);outline-offset:2px}
.tiles{display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:12px}
.card{background:var(--card);border:1px solid var(--line);border-radius:14px;padding:16px 18px}
.tile b{display:block;font-size:30px;line-height:1.2;letter-spacing:-.02em;margin:4px 0 2px;font-variant-numeric:tabular-nums}
.two{display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:16px}
.head{display:flex;justify-content:space-between;align-items:baseline;gap:12px;margin-bottom:10px}
svg{display:block;width:100%;height:170px;overflow:visible}
rect.bar{fill:var(--a)}g.day:hover rect.bar{fill:#c7b5ff}text{fill:var(--soft);font-size:11px}
.tip{position:fixed;pointer-events:none;background:#241d38;border:1px solid var(--line);border-radius:8px;padding:6px 10px;font-size:13px;display:none;white-space:nowrap}
table{width:100%;border-collapse:collapse}td{padding:8px 0;border-top:1px solid var(--line)}td:last-child{text-align:right;font-variant-numeric:tabular-nums}
.tag{font-size:12px;color:#ffcf7a;border:1px solid #5a4520;border-radius:6px;padding:1px 6px;margin-left:6px}
#msg{padding:40px;text-align:center}[hidden]{display:none!important}
</style></head><body><main>
<header><h1>OBI <span>Zahlen</span></h1><small id="when"></small>
<div role="group" aria-label="Zeitraum"><button data-r="7">7 Tage</button> <button data-r="30">30 Tage</button> <button data-r="90">90 Tage</button></div><button id="again">Neu laden</button></header>
<div id="msg" class="card">Lade …</div>
<div id="all" hidden style="display:grid;gap:16px"><section class="tiles" id="tiles"></section><section class="card" id="c0"></section>
<section class="two"><div class="card" id="c1"></div><div class="card" id="c2"></div></section>
<section class="two"><div class="card" id="last"></div><div class="card" id="more"></div></section></div>
</main><div class="tip" id="tip"></div>
<script>
var $=function(i){return document.getElementById(i)},K="obi-zahlen",D=null,R=30;
try{if(location.hash.length>20){localStorage.setItem(K,location.hash.slice(1));history.replaceState(null,"",location.pathname)}}catch(e){}
var eur=function(c){return(c/100).toLocaleString("de-DE",{style:"currency",currency:"EUR"})},num=function(n){return Number(n).toLocaleString("de-DE")};
var date=function(d){return new Date(d*864e5).toLocaleDateString("de-DE",{day:"numeric",month:"short",timeZone:"UTC"})};
var NAME=function(w){return w==="premium"?"OBI Premium":/^\D*(\d+)\D*$/.test(w)?w.replace(/\D/g,"")+" Tokens":w};
var esc=function(s){return String(s).replace(/[&<>"]/g,function(c){return"&#"+c.charCodeAt(0)+";"})};
function series(f){var t=Math.floor((D.now+36e5)/864e5),o=[];for(var i=R-1;i>=0;i--)o.push([t-i,f(t-i)||0]);return o}
function sum(f){return series(f).reduce(function(s,x){return s+x[1]},0)}
function chart(el,title,f,fmt,note,total){
  var s=series(f),W=el.clientWidth-36,H=170,top=16,base=H-22,max=Math.max.apply(null,s.map(function(x){return x[1]})),w=W/s.length,g="";
  s.forEach(function(x,i){var h=max?x[1]/max*(base-top):0,b=Math.max(1.5,w-(R>40?1.5:4));
    g+='<g class="day" data-t="'+esc(date(x[0])+": "+fmt(x[1]))+'"><rect x="'+i*w+'" y="0" width="'+w+'" height="'+base+'" fill="transparent"/>'+(h?'<rect class="bar" rx="'+Math.min(4,b/2)+'" x="'+(i*w+(w-b)/2)+'" y="'+(base-h)+'" width="'+b+'" height="'+h+'"/>':"")+"</g>"});
  el.innerHTML='<div class="head"><h2>'+title+'</h2><span class="soft">'+total+'</span></div><svg viewBox="0 0 '+W+" "+H+'" role="img" aria-label="'+esc(title+", "+total)+'"><line x1="0" x2="'+W+'" y1="'+base+'" y2="'+base+'" stroke="#272236"/>'+(max?'<text x="0" y="10">Höchster Tag: '+esc(fmt(max))+"</text>":'<text x="'+W/2+'" y="'+H/2+'" text-anchor="middle">Noch nichts in diesem Zeitraum</text>')+g+'<text x="0" y="'+(H-4)+'">'+date(s[0][0])+'</text><text x="'+W+'" y="'+(H-4)+'" text-anchor="end">heute</text></svg>'+(note?"<small>"+note+"</small>":"")}
function draw(){
  document.querySelectorAll("[data-r]").forEach(function(b){b.setAttribute("aria-pressed",Number(b.dataset.r)===R)});
  var p=D.players,s=D.shop,d=D.downloads,money=function(x){return(s.days[x]||{}).cents},act=function(x){return Math.max(p.active[x]||0,s.played[x]||0)},dl=function(x){return d.days[x]};
  var t=function(a,b,c){return'<div class="card tile"><span class="soft">'+a+"</span><b>"+b+"</b><small>"+c+"</small></div>"};
  $("tiles").innerHTML=t("Einnahmen gesamt",eur(s.cents),num(s.n)+(s.n===1?" Verkauf":" Verkäufe")+(s.tests?", dazu "+num(s.tests)+" Testkäufe":""))+t("Downloads",num(d.all),"über die Webseite"+(D.since?", gezählt seit "+date(D.since):""))+t("Spieler gesamt",num(p.all),num(p.week)+" in den letzten 7 Tagen")+t("Gerade online",num(p.game+p.launcher),num(p.game)+" im Spiel, "+num(p.launcher)+" im Launcher")+t("Premium aktiv",num(s.premium),"Spieler mit Premium");
  chart($("c0"),"Einnahmen pro Tag",money,eur,"Vor Gebühren und Steuern. Testkäufe zählen nicht mit.",eur(sum(money))+" in "+R+" Tagen");
  chart($("c1"),"Downloads pro Tag",dl,num,"Klicks auf Herunterladen. Automatische Updates sind nicht dabei.",num(sum(dl))+" in "+R+" Tagen");
  chart($("c2"),"Aktive Spieler pro Tag",act,num,"Angemeldete Spieler, jeder zählt einmal am Tag.",num(sum(function(x){return p.fresh[x]}))+" neu in "+R+" Tagen");
  $("last").innerHTML="<h2>Letzte Käufe</h2>"+(s.last.length?"<table>"+s.last.map(function(x){return"<tr><td>"+esc(NAME(x.what))+(x.test?'<span class="tag">Test</span>':"")+'<br><small>'+new Date(x.at).toLocaleString("de-DE",{dateStyle:"medium",timeStyle:"short"})+"</small></td><td>"+eur(x.cents)+"</td></tr>"}).join("")+"</table>":'<p class="soft" style="margin-top:8px">Noch keine Käufe.</p>');
  var w=Object.keys(s.what).map(function(k){return"<tr><td>"+esc(NAME(k))+"</td><td>"+num(s.what[k].n)+" mal, "+eur(s.what[k].cents)+"</td></tr>"}).join("");
  $("more").innerHTML="<h2>Mehr</h2><table>"+w+"<tr><td>Ausgegebene Tokens</td><td>"+num(s.spent)+"</td></tr><tr><td>Bewertungen</td><td>"+(s.reviews.n?num(s.reviews.n)+", im Schnitt "+s.reviews.stars.toLocaleString("de-DE",{maximumFractionDigits:1})+" Sterne":"noch keine")+"</td></tr></table>"}
function load(){
  var k="";try{k=localStorage.getItem(K)||""}catch(e){}
  var bad=function(m){$("msg").textContent=m;$("msg").hidden=false;$("all").hidden=true};
  if(!k)return bad("Diese Seite ist privat. Öffne sie über die Verknüpfung „OBI Zahlen“ auf deinem Desktop.");
  fetch("/api/stats",{headers:{"x-obi-stats":k}}).then(function(r){if(r.status===401)throw"Der Schlüssel stimmt nicht. Öffne die Seite über die Verknüpfung „OBI Zahlen“ auf deinem Desktop.";if(!r.ok)throw"Der Server antwortet gerade nicht. Versuch es gleich noch mal.";return r.json()}).then(function(j){D=j;$("msg").hidden=true;$("all").hidden=false;$("when").textContent="Stand "+new Date(j.now).toLocaleTimeString("de-DE",{timeStyle:"short"});draw()}).catch(function(e){bad(typeof e==="string"?e:"Keine Verbindung zum Server.")})}
document.querySelectorAll("[data-r]").forEach(function(b){b.onclick=function(){R=Number(b.dataset.r);if(D)draw()}});
$("again").onclick=load;addEventListener("resize",function(){if(D)draw()});
addEventListener("pointermove",function(e){var g=e.target.closest&&e.target.closest("g.day"),t=$("tip");t.style.display=g?"block":"none";if(g){t.textContent=g.dataset.t;t.style.left=Math.min(innerWidth-t.offsetWidth-8,e.clientX+12)+"px";t.style.top=e.clientY-38+"px"}});
load();
</script></body></html>`;