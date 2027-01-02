(() => {
  'use strict';
  const asset = path => (window.LAYBY_ASSETS && window.LAYBY_ASSETS[path]) || path;
  const $ = (s, el=document) => el.querySelector(s), $$ = (s,el=document) => [...el.querySelectorAll(s)];
  const clamp = (x,a=0,b=1)=>Math.max(a,Math.min(b,x));
  const reduced=matchMedia('(prefers-reduced-motion: reduce)');
  const mobile=matchMedia('(max-width:700px)');
  const small=matchMedia('(max-height:560px)');
  const native=()=>mobile.matches||reduced.matches||small.matches;
  const nav=$('.nav'), menu=$('.mobile-menu'), toggle=$('.nav-toggle');
  toggle.addEventListener('click',()=>{let open=toggle.getAttribute('aria-expanded')==='true';toggle.setAttribute('aria-expanded',String(!open));toggle.setAttribute('aria-label',open?'Open menu':'Close menu');toggle.textContent=open?'☰':'×';menu.hidden=open});
  $$('a',menu).forEach(a=>a.addEventListener('click',()=>{menu.hidden=true;toggle.setAttribute('aria-expanded','false');toggle.setAttribute('aria-label','Open menu');toggle.textContent='☰'}));
  $$('a[href="#top"]').forEach(a=>a.addEventListener('click',e=>{e.preventDefault();window.scrollTo({top:0,behavior:reduced.matches?'auto':'smooth'})}));
  addEventListener('keydown',e=>{if(e.key==='Escape'&&!menu.hidden){toggle.click();toggle.focus()}});
  const field=$('.popcorn-field');
  for(let i=0;i<15;i++){
    const k=document.createElement('span');k.className='kernel';
    k.style.setProperty('--x',38+(i*29%30)+'%');k.style.setProperty('--sz',16+i%5*4+'px');k.style.setProperty('--dx',(i%2?1:-1)*(45+i*9)+'px');k.style.setProperty('--dy',(-80-(i%7)*24)+'px');k.style.setProperty('--rot',(i%2?1:-1)*(80+i*47)+'deg');k.style.setProperty('--dur',5.5+(i%4)*.69+'s');k.style.setProperty('--delay',(-i*.47)+'s');field.append(k);
  }
  const hero=$('.hero'), heroPhoto=$('.hero-photo'), art=$('.hero-art');
  let heroVisible=true;
  const io=new IntersectionObserver(entries=>entries.forEach(e=>{if(e.target===hero){heroVisible=e.isIntersecting;hero.classList.toggle('offscreen',!heroVisible)}}),{threshold:0});
  io.observe(hero);
  let mx=0,my=0,tx=0,ty=0;
  art.addEventListener('pointermove',e=>{if(reduced.matches||mobile.matches)return;const r=art.getBoundingClientRect();tx=(e.clientX-r.left-r.width/2)/r.width*11;ty=(e.clientY-r.top-r.height/2)/r.height*9});
  art.addEventListener('pointerleave',()=>{tx=ty=0});
  const stage=$('.experience'), pin=$('.experience-pin'), viewport=$('.scene-viewport'), track=$('.scene-track'), scenes=$$('.scene'), tabs=$$('.tabs button'), prev=$('#prev'), next=$('#next'), progress=$('#progress');
  const count=scenes.length;let current=0, visual=0,target=0,frame=0,stageVisible=true, lastMode=native();
  const stageWatch=new IntersectionObserver(([e])=>{stageVisible=e.isIntersecting;request()}, {threshold:0});stageWatch.observe(stage);
  function setCurrent(n){
    n=clamp(Math.round(n),0,count-1);if(n===current&&scenes[n].classList.contains('is-current'))return;
    current=n;$('#active-num').textContent=String(n+1).padStart(2,'0');
    tabs.forEach((b,i)=>b.setAttribute('aria-pressed',String(i===n)));
    scenes.forEach((s,i)=>s.classList.toggle('is-current',i===n));
    prev.disabled=n===0;next.disabled=n===count-1;
    const tabsEl=$('.tabs'), b=tabs[n], br=b.getBoundingClientRect(), tr=tabsEl.getBoundingClientRect();if(br.left<tr.left||br.right>tr.right){tabsEl.scrollTo({left:tabsEl.scrollLeft+br.left-tr.left-tabsEl.clientWidth/2+br.width/2,behavior:reduced.matches?'auto':'smooth'})}
    // Offscreen panels shouldn't receive keyboard focus, but remain available with JS disabled.
    scenes.forEach((s,i)=>{ s.querySelectorAll('button').forEach(b=>b.tabIndex=i===n?0:-1);});
  }
  function go(n){
    n=clamp(n,0,count-1);
    if(native()){
      viewport.scrollTo({left:viewport.clientWidth*n,behavior:reduced.matches?'auto':'smooth'});
    }else{
      const start=window.scrollY+stage.getBoundingClientRect().top;
      const travel=Math.max(1,stage.offsetHeight-pin.offsetHeight);
      window.scrollTo({top:start+travel*n/(count-1),behavior:reduced.matches?'auto':'smooth'});
    }
  }
  tabs.forEach((b,i)=>b.addEventListener('click',()=>go(i)));
  prev.addEventListener('click',()=>go(current-1));next.addEventListener('click',()=>go(current+1));
  $('.tabs').addEventListener('keydown',e=>{if(e.key==='ArrowRight'||e.key==='ArrowLeft'){e.preventDefault();const n=clamp(current+(e.key==='ArrowRight'?1:-1),0,count-1);go(n);tabs[n].focus({preventScroll:true})}});
  function request(){if(!frame)frame=requestAnimationFrame(tick)}
  function tick(){
    frame=0;nav.classList.toggle('scrolled',scrollY>45);
    let mode=native();if(mode!==lastMode){lastMode=mode;visual=target=current;track.style.transform='';if(mode)viewport.scrollLeft=viewport.clientWidth*current}
    if(mode){let n=viewport.scrollLeft/Math.max(1,viewport.clientWidth);setCurrent(n);progress.style.width=((n+1)/count*100)+'%'}
    else if(stageVisible){
      const r=stage.getBoundingClientRect();target=clamp(-r.top/Math.max(1,stage.offsetHeight-pin.offsetHeight))*(count-1);
      visual+=(target-visual)*.24;if(Math.abs(target-visual)<.002)visual=target;
      track.style.transform='translate3d('+(-visual*100)+'%,0,0)';setCurrent(visual);
      progress.style.width=((visual+1)/count*100)+'%';
    }
    if(heroVisible&&!reduced.matches&&!mobile.matches){
      heroPhoto.style.transform='translate3d(0,'+clamp(scrollY,0,500)*.15+'px,0) scale(1.03)';
      mx+=(tx-mx)*.1;my+=(ty-my)*.1;
      art.style.transform='rotateY('+mx+'deg) rotateX('+(-my)+'deg)';
    }
    if((!mode&&stageVisible&&Math.abs(target-visual)>.003)||(heroVisible&&Math.abs(tx-mx)+Math.abs(ty-my)>.03))request();
  }
  addEventListener('scroll',request,{passive:true});addEventListener('resize',request,{passive:true});viewport.addEventListener('scroll',request,{passive:true});art.addEventListener('pointermove',request);art.addEventListener('pointerleave',request);reduced.addEventListener('change',request);mobile.addEventListener('change',request);setCurrent(0);request();
  // Clickable previews retain the supplied application screenshots.
  $$('[data-game]').forEach(b=>b.addEventListener('click',()=>{ $$('[data-game]').forEach(x=>x.setAttribute('aria-pressed',String(x===b)));const img=$('#game-shot');img.src=asset('img/shots/'+b.dataset.game+'.webp');img.alt='Layby '+b.textContent+' game'}));
  const safeShot=$('#safety-shot'), safePanel=$('#safe-panel'), safeStatus=$('#safe-status'), safeScreen=$('.safety-screen');
  $$('[data-safety]').forEach(b=>b.addEventListener('click',()=>{const parked=b.dataset.safety==='parked';$$('[data-safety]').forEach(x=>x.setAttribute('aria-pressed',String(x===b)));safeScreen.classList.toggle('parked',parked);safeShot.src=asset('img/shots/'+(parked?'05-live-tv':'06-while-driving')+'.webp');safeShot.alt=parked?'TV interface while parked':'Layby hides video while moving';safePanel.textContent=parked?'Video allowed.':'Video off.';safeStatus.innerHTML='<i></i> '+(parked?'PARKED':'MOVING · VIDEO OFF')}));
  // A deliberately simulated instrument cluster, never a video player.
  const canvas=$('#cockpit'),ctx=canvas.getContext('2d');let skin='neon';
  const skins={neon:{bg:'#0a1028',color:'#68E2F8',second:'#E945C9',text:'#F4F1EA',shot:'13-cockpit-neon',name:'NEON FIELD'},gt:{bg:'#1a1012',color:'#FFD166',second:'#E94560',text:'#F4F1EA',shot:'12-cockpit-gt',name:'GT CLASSIC'},cartoon:{bg:'#FFE5A3',color:'#E94560',second:'#1E2340',text:'#14162B',shot:'14-cockpit-cartoon',name:'CARTOON'}};
  $$('[data-skin]').forEach(b=>b.addEventListener('click',()=>{skin=b.dataset.skin;$$('[data-skin]').forEach(x=>x.setAttribute('aria-pressed',String(x===b)));$('#cockpit-shot').src=asset('img/shots/'+skins[skin].shot+'.webp');$('.cockpit-fallback').src=asset('img/shots/'+skins[skin].shot+'.webp');draw(performance.now())}));
  function line(x1,y1,x2,y2,c,w=1){ctx.strokeStyle=c;ctx.lineWidth=w;ctx.beginPath();ctx.moveTo(x1,y1);ctx.lineTo(x2,y2);ctx.stroke()}
  function txt(t,x,y,size,c,align='center',family='Inter'){ctx.fillStyle=c;ctx.font='600 '+size+'px '+family;ctx.textAlign=align;ctx.textBaseline='middle';ctx.fillText(t,x,y)}
  function circle(x,y,r,c,w){ctx.strokeStyle=c;ctx.lineWidth=w;ctx.beginPath();ctx.arc(x,y,r,0,Math.PI*2);ctx.stroke()}
  function draw(t){
    if(!ctx)return;
    const W=960,H=440,s=skins[skin],ts=t/1000, speed=Math.round(62+37*Math.sin(ts*.78)),rpm=1800+3100*(speed/100),phase=(rpm-1000)/6500;
    ctx.fillStyle=s.bg;ctx.fillRect(0,0,W,H);
    const grad=ctx.createRadialGradient(480,240,20,480,240,420);grad.addColorStop(0,s.color+'33');grad.addColorStop(1,s.bg+'00');ctx.fillStyle=grad;ctx.fillRect(0,0,W,H);
    let grid=skin==='cartoon'?'#14162B15':s.color+'18';
    for(let i=0;i<15;i++)line(0,140+i*24,W,140+i*24,grid);
    for(let i=0;i<20;i++)line(480+i*28-280,140,i*120-650,H,grid);
    txt(s.name,480,35,16,s.color);txt('SIMULATION',885,35,11,s.text);
    for(let i=0;i<36;i++){let x=168+i*17.4;ctx.fillStyle=i/36<phase?(i>27?s.second:s.color):s.color+'24';ctx.fillRect(x,62,12,10)}
    const cx=480,cy=239,r=139;
    for(let i=0;i<49;i++){let a=Math.PI*.77+i/48*Math.PI*1.46,lit=i/48<speed/128;ctx.strokeStyle=lit?(i>37?s.second:s.color):s.color+'25';ctx.lineWidth=lit?7:4;if(lit&&skin!=='cartoon'){ctx.shadowColor=s.color;ctx.shadowBlur=12}ctx.beginPath();ctx.arc(cx,cy,r,a,a+.045);ctx.stroke();ctx.shadowBlur=0}
    circle(cx,cy,116,s.color+'66',1);
    txt(String(speed).padStart(2,'0'),cx,cy-8,102,s.text);txt('KM/H',cx,cy+55,16,s.color, 'center','Mono');txt('DEMO DATA',cx,cy+86,12,s.text);
    const gx=150,gy=222;circle(gx,gy,62,s.color+'90',2);circle(gx,gy,35,s.color+'55',1);line(gx-62,gy,gx+62,gy,s.color+'77');line(gx,gy-62,gx,gy+62,s.color+'77');ctx.fillStyle=s.second;ctx.beginPath();ctx.arc(gx+Math.sin(ts*1.2)*25,gy+Math.cos(ts*.95)*19,8,0,Math.PI*2);ctx.fill();
    txt('G-FORCE',gx,gy+96,13,s.color);txt('0.'+String(Math.round(12+Math.abs(Math.sin(ts))*45)).padStart(2,'0'),gx,gy+119,24,s.text);
    txt('GEAR',800,160,14,s.color);txt(String(Math.max(1,Math.floor(speed/22)+1)),800,214,85,s.text);txt('TRIP • 12.4 KM',800,285,14,s.color);txt('21°C  /  CLEAR',800,315,14,s.text);
    for(let i=0;i<32;i++){ctx.fillStyle=i%2?s.color+'95':s.second+'95';let ht=8+Math.abs(Math.sin(ts*3+i*.55))*19;ctx.fillRect(304+i*11,406-ht,6,ht)}
    txt('LAYBY COCKPIT',36,405,12,s.color,'left','Mono');txt('DASHBOARD ONLY · NO VIDEO',922,405,10,s.text,'right','Mono');
  }
  let last=0;
  function cockpitLoop(t){if(current===5&&stageVisible&&!reduced.matches&&!document.hidden&&t-last>33){draw(t);last=t}requestAnimationFrame(cockpitLoop)}
  draw(0);requestAnimationFrame(cockpitLoop);
  // Reveal ordinary sections without blocking readability or keyboard navigation.
  if(!reduced.matches){const observer=new IntersectionObserver(entries=>entries.forEach(e=>{if(e.isIntersecting){e.target.classList.add('revealed');observer.unobserve(e.target)}}),{threshold:.12});$$('.intro-grid,.interlude-grid,.section-head,.install-grid li,.support-card,.faq-grid').forEach(e=>{e.classList.add('reveal');observer.observe(e)})}
})();

// Stable and beta versions, read from GitHub so the page is always current (the HTML has the values at publish time).
(async () => {
  const q = (k) => document.querySelector(`[data-v="${k}"]`);
  const fmt = (d) => new Date(d).toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' });
  const nums = (v) => v.replace(/^v/, '').split('-')[0].split('.').map(Number);
  const betaN = (v) => { const m = v.split('-')[1]; return m ? Number((m.match(/\d+/) || [0])[0]) : null; };
  const newer = (a, b) => { const x = nums(a), y = nums(b); for (let i = 0; i < 3; i++) if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) > (y[i] || 0);
    const p = betaN(a), r = betaN(b); return p === null ? r !== null : r !== null && p > r; };
  const apk = (r) => (r.assets || []).find((a) => /^Layby-.*\.apk$/.test(a.name)) || (r.assets || []).find((a) => a.name.endsWith('.apk'));
  try {
    const res = await fetch('https://api.github.com/repos/macchinina/layby/releases?per_page=30');
    if (!res.ok) return;
    const all = (await res.json()).filter((r) => !r.draft && apk(r));
    const stable = all.filter((r) => !r.prerelease).sort((a, b) => newer(a.tag_name, b.tag_name) ? -1 : 1)[0];
    const beta = all.filter((r) => r.prerelease).sort((a, b) => newer(a.tag_name, b.tag_name) ? -1 : 1)[0];
    if (stable) {
      q('stable').textContent = stable.tag_name.replace(/^v/, '');
      q('stable-date').textContent = 'Released ' + fmt(stable.published_at);
      q('stable-notes').href = stable.html_url;
    }
    if (beta && (!stable || newer(beta.tag_name, stable.tag_name))) {
      q('beta-title').textContent = 'Layby ' + beta.tag_name.replace(/^v/, '');
      q('beta-text').textContent = 'Released ' + fmt(beta.published_at) + '. Test version: it can have rough edges. Report problems from the app.';
      const b = q('beta-apk'); b.href = apk(beta).browser_download_url; b.hidden = false;
      q('beta-notes').href = beta.html_url; q('beta-notes').textContent = "What's new ↗";
    } else if (stable) {
      q('beta-title').textContent = 'No beta right now';
      q('beta-text').textContent = stable.tag_name.replace(/^v/, '') + ' is the newest version. The next beta will appear here and in the app (Settings › Updates and privacy › Beta versions).';
      q('beta-apk').hidden = true; q('beta-notes').href = stable.html_url;
    }
  } catch (_) { /* keep the values written in the page */ }
})();
