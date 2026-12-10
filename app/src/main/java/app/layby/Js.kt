package app.layby

import org.json.JSONObject

/** JavaScript snippets injected into the web pages. */
object Js {

    /** Skips/hides YouTube ads (best effort — YouTube changes often). */


    /**
     * Every 15 s, if a real programme (not an ad, longer than a minute) is playing,
     * reports title, artwork and position to the app for the "Continue watching" row.
     */
    const val WATCH_TRACKER = """
(function(){ if(window.__chW) return; window.__chW=1;
 setInterval(function(){ try{
   if(document.querySelector('.ad-showing')) return;
   var vs=document.querySelectorAll('video'), v=null;
   for(var i=0;i<vs.length;i++){ var x=vs[i]; if(!x.paused && x.currentTime>20 && (x.duration>60 || !isFinite(x.duration))){ v=x; break; } }
   if(!v) return;
   var m=navigator.mediaSession && navigator.mediaSession.metadata;
   var t=(m && m.title) || document.title || '';
   var s=(m && (m.album || m.artist)) || '';
   var art=(m && m.artwork && m.artwork.length) ? m.artwork[m.artwork.length-1].src : '';
   var og=document.querySelector('meta[property="og:image"]');
   var ogt=document.querySelector('meta[property="og:title"]');
   CarHubBridge.watching(location.href, t, s || (ogt ? ogt.content : ''), art || (og ? og.content : ''),
     Math.floor(v.currentTime), isFinite(v.duration) ? Math.floor(v.duration) : 0);
 }catch(e){} },15000);
})();"""

    /** Makes the biggest video fill the screen; run again to undo. */
    /**
     * The fill button: the page's main video fills the whole page area, over everything else.
     * `op` is "toggle" or "move" (keep it on, at the new place). `pos` is where the picture sits when it is
     * narrower than the screen: "center", "left" or "right" (handy to aim it at a child in the back).
     * Works on sites whose player sits inside a transformed box (YouTube): those boxes are flattened while
     * filled, otherwise "fixed" stays stuck inside them and the header and side space stay visible.
     * Keeps following the site if it swaps the video element. Returns "on", "off" or "none".
     */
    fun fillVideo(op: String, pos: String, label: String): String = """
(function(op,pos,label){
 var W=window, D=document, s=D.getElementById('__chFill');
 function off(){ if(W.__chFillT){ clearInterval(W.__chFillT); W.__chFillT=0; }
  D.querySelectorAll('[data-chfill]').forEach(function(e){ e.removeAttribute('data-chfill'); });
  D.querySelectorAll('[data-chfill-up]').forEach(function(e){ e.removeAttribute('data-chfill-up'); });
  var o=D.getElementById('__chFill'); if(o) o.remove(); }
 if(op=='toggle' && s){ off(); return 'off'; }
 function pick(){ var vs=Array.prototype.slice.call(D.querySelectorAll('video')); if(!vs.length) return null;
  vs.sort(function(a,b){ return (b.clientWidth*b.clientHeight+(b.paused?0:1e7)) - (a.clientWidth*a.clientHeight+(a.paused?0:1e7)); }); return vs[0]; }
 function mark(v){ D.querySelectorAll('[data-chfill]').forEach(function(e){ if(e!==v) e.removeAttribute('data-chfill'); });
  D.querySelectorAll('[data-chfill-up]').forEach(function(e){ e.removeAttribute('data-chfill-up'); });
  v.setAttribute('data-chfill','1'); for(var e=v.parentElement; e && e!==D.documentElement; e=e.parentElement) e.setAttribute('data-chfill-up','1'); }
 var v=pick(); if(!v){ off(); return 'none'; }
 mark(v);
 var x = pos=='left' ? 'left center' : pos=='right' ? 'right center' : 'center';
 if(!s){ s=D.createElement('style'); s.id='__chFill'; D.documentElement.appendChild(s); }
 s.textContent='[data-chfill-up]{transform:none!important;filter:none!important;perspective:none!important;contain:none!important;will-change:auto!important;clip-path:none!important;overflow:visible!important;z-index:2147483646!important}'
  +'video[data-chfill]{position:fixed!important;inset:0!important;left:0!important;top:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;margin:0!important;transform:none!important;z-index:2147483647!important;background:#000!important;object-fit:contain!important;object-position:'+x+'!important}'
  +'html,body{overflow:hidden!important;background:#000!important}';
 if(!W.__chFillT) W.__chFillT=setInterval(function(){ if(!D.getElementById('__chFill')){ clearInterval(W.__chFillT); W.__chFillT=0; return; }
  var c=D.querySelector('video[data-chfill]'); if(!c||!c.isConnected){ var n=pick(); if(n) mark(n); } },1500);
 if(label){ var t=D.getElementById('__chFillTip'); if(!t){ t=D.createElement('div'); t.id='__chFillTip'; D.documentElement.appendChild(t); }
  t.textContent=label; t.style.cssText='position:fixed;left:50%;bottom:8%;transform:translateX(-50%);z-index:2147483647;background:rgba(0,0,0,.75);color:#fff;font:600 22px sans-serif;padding:10px 18px;border-radius:24px;pointer-events:none;transition:opacity .4s;opacity:1';
  clearTimeout(W.__chTipT); W.__chTipT=setTimeout(function(){ t.style.opacity='0'; },1800); }
 return 'on';
})(${JSONObject.quote(op)},${JSONObject.quote(pos)},${JSONObject.quote(label)})"""

    /**
     * The song's video on the Spotify screen: the video fills its area, centred, over the rest of the page.
     * Safe to run again and again (it never undoes itself, unlike FILL_VIDEO): it follows YouTube swapping
     * the video element, opens the first result on a search page, and makes a tap on the video play/pause.
     * Returns "playing", "paused", "results" or "none".
     */
    const val VIDEO_MODE = """
(function(){
 if(location.pathname.indexOf('/results')==0){ var a=document.querySelector('a[href*="/watch?v="]'); if(a&&!window.__lbGo){ window.__lbGo=1; location.href=a.href; } return 'results'; }
 var vs=Array.prototype.slice.call(document.querySelectorAll('video')); if(!vs.length) return 'none';
 vs.sort(function(a,b){ return b.clientWidth*b.clientHeight - a.clientWidth*a.clientHeight; });
 var v=document.querySelector('video[data-chfill]')||vs[0];
 if(!v.hasAttribute('data-chfill')) v.setAttribute('data-chfill','1');
 if(!document.getElementById('__chFill')){ var s=document.createElement('style'); s.id='__chFill';
  s.textContent='video[data-chfill]{position:fixed!important;inset:0!important;left:0!important;top:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;margin:0!important;transform:none!important;z-index:2147483647!important;background:#000!important;object-fit:contain!important}html,body{overflow:hidden!important;background:#000!important}';
  document.documentElement.appendChild(s); }
 if(!v.__lbTap){ v.__lbTap=1; v.addEventListener('click',function(e){ e.preventDefault(); e.stopPropagation(); if(v.paused) v.play(); else v.pause(); },true); }
 if(v.paused && !v.__lbAuto){ v.__lbAuto=1; try{ v.play(); }catch(e){} }
 return v.paused?'paused':'playing';
})()"""

    /**
     * Audio delay ("lip sync"): on Android Auto the picture reaches the car screen later than the sound, so
     * the sound of the page's videos is held back by `ms` milliseconds. Only for streamed video (blob: sources,
     * as YouTube and most streaming sites use): for a plain cross-site file, routing it through Web Audio would
     * make it silent. A video is only rerouted once the delay is above 0; setting 0 later just removes the delay.
     * Safe to run on every page and again whenever the setting changes.
     */
    fun audioDelay(ms: Int): String = """
(function(ms){ var W=window; W.__lbADms=ms; if(!ms && !W.__lbADctx) return;
 function hook(v){ if(v.__lbAD || !(v.currentSrc||'').startsWith('blob:')) return;
  if(v.mediaKeys){ v.__lbAD=1; return; } // protected video (Netflix, Disney+, Prime…): rerouting its sound makes it silent
  try{ var C=W.__lbADctx||(W.__lbADctx=new (W.AudioContext||W.webkitAudioContext)());
   var src=C.createMediaElementSource(v), d=C.createDelay(3); d.delayTime.value=W.__lbADms/1000; src.connect(d); d.connect(C.destination);
   v.__lbAD=d; v.addEventListener('play',function(){ if(C.state!='running') C.resume(); });
   if(C.state!='running') C.resume(); }catch(e){ v.__lbAD=1; } }
 function run(){ document.querySelectorAll('video').forEach(function(v){ if(W.__lbADms>0) hook(v);
  if(v.__lbAD && v.__lbAD.delayTime) v.__lbAD.delayTime.value=W.__lbADms/1000; }); }
 run(); if(!W.__lbADt) W.__lbADt=setInterval(run,2000);
})($ms)"""

    /**
     * Tells the app when the page's audible video or sound starts and stops, so it can take audio focus
     * (Spotify and the radio pause). Muted previews (hovering over a title) don't count.
     */
    const val MEDIA_FOCUS = """
(function(){ if(window.__lbMF||!window.CarHubBridge) return; window.__lbMF=1; var on=false;
 function audible(x){ return !x.paused && !x.ended && !x.muted && x.volume>0; }
 function check(){ var any=Array.prototype.some.call(document.querySelectorAll('video,audio'),audible);
  if(any!==on){ on=any; try{ CarHubBridge.media(on); }catch(e){} } }
 ['play','playing','pause','ended','volumechange','emptied'].forEach(function(n){ document.addEventListener(n,function(){ setTimeout(check,0); },true); });
 window.addEventListener('pagehide',function(){ if(on){ on=false; try{ CarHubBridge.media(false); }catch(e){} } });
 check();
})()"""

    /** Netflix: when its "session expired" page (error M7111-…) shows, the app explains it once. */
    const val NETFLIX_NOTE = """
(function(){ if(window.__lbNF||!window.CarHubBridge) return; window.__lbNF=1; var said=false;
 var n=0, t=setInterval(function(){ if(said||++n>200){ clearInterval(t); return; } var b=document.body, m=b && /M7111-\d+|M770\d-\d+|\bE100\b/.exec(b.textContent||''); if(m){ said=true; clearInterval(t); try{ CarHubBridge.netflixRefused(m[0]); }catch(e){} } },3000);
})()"""

    const val PAUSE_ALL = """
(function(){ document.querySelectorAll('video,audio').forEach(function(x){ try{ x.pause(); }catch(e){} }); })()"""

    const val PLAY_PAUSE = """
(function(){ var v=Array.prototype.slice.call(document.querySelectorAll('video,audio'));
 var p=v.filter(function(x){return !x.paused;});
 if(p.length){ p.forEach(function(x){ x.pause(); }); return; }
 v.sort(function(a,b){ return b.clientWidth*b.clientHeight - a.clientWidth*a.clientHeight; });
 if(v[0]) v[0].play();
})()"""

    /**
     * Car screen: tapping a text box (sign-in email, search…) opens the car's keyboard. Only right after a
     * tap, so a page that puts the cursor in a box by itself doesn't pop the keyboard up.
     */
    const val KEYBOARD_HOOK = """
(function(){ if(window.__laybyKeys||!window.LaybyCarKeys) return; window.__laybyKeys=1; var t=0;
 ['touchstart','pointerdown','mousedown'].forEach(function(e){ document.addEventListener(e,function(){ t=Date.now(); },true); });
 document.addEventListener('focusin',function(ev){ var e=ev.target; if(!e||Date.now()-t>1500) return;
  var ok=e.isContentEditable||e.tagName=='TEXTAREA'||(e.tagName=='INPUT'&&/^(text|search|email|url|tel|number|password|)$/i.test(e.type||''));
  if(ok&&!e.readOnly&&!e.disabled){ try{ LaybyCarKeys.focused(); }catch(x){} } },true);
})()"""

    /**
     * Resumes the page's video. Does nothing while any video or sound is already playing: during a pre-roll ad
     * the programme's own (paused) video often sits first in the page, and starting it under the ad made
     * DAZN stop with an error. Picks the biggest paused video otherwise.
     */
    const val PLAY = """
(function(){ var m=Array.prototype.slice.call(document.querySelectorAll('video,audio'));
 if(!m.length || m.some(function(x){ return !x.paused && !x.ended; })) return;
 m.sort(function(a,b){ return b.clientWidth*b.clientHeight - a.clientWidth*a.clientHeight; });
 try{ m[0].play(); }catch(e){} })()"""

    /**
     * Knob navigation inside web pages (cars without a touchscreen): a highlight that moves between the page's
     * links and buttons, like a smart-TV remote. Defines window.__lbNav once; the car side calls
     * move(dir) with next / prev / up / down / left / right / first / last ("edge" when nothing is that way),
     * target() for where to tap the highlighted item, and clear().
     */
    const val FOCUS_NAV = """
(function(){ if(window.__lbNav) return;
 var SEL='a[href],button,input:not([type=hidden]),select,textarea,summary,[role=button],[role=link],[role=tab],[role=menuitem],[role=option],[role=checkbox],[role=switch],[role=radio],[tabindex]:not([tabindex="-1"]),[onclick]';
 var cur=null, box=null, timer=0;
 function vis(e){ if(e.disabled) return null; var r=e.getBoundingClientRect(); if(r.width<6||r.height<6) return null;
  var s=getComputedStyle(e); if(s.visibility=='hidden'||s.display=='none'||parseFloat(s.opacity)==0) return null; return r; }
 function covered(e,r){ var vh=innerHeight, vw=innerWidth, x=r.left+r.width/2, y=r.top+r.height/2;
  if(x<0||y<0||x>vw||y>vh) return false; var t=document.elementFromPoint(x,y); return !!t && t!==e && !e.contains(t) && !t.contains(e); }
 function list(){ var all=document.querySelectorAll(SEL), ok=[], set=new Set();
  for(var i=0;i<all.length;i++){ var r=vis(all[i]); if(r){ ok.push({e:all[i],r:r}); set.add(all[i]); } }
  var out=[];
  for(var j=0;j<ok.length;j++){ var e=ok[j].e, p=e.parentElement, inner=false;
   while(p && (p=p.closest(SEL))){ if(set.has(p)){ inner=true; break; } p=p.parentElement; }
   if(inner || covered(e,ok[j].r)) continue; out.push(ok[j]); }
  // One stop per card: a video's thumbnail, title and channel links count as one item (the biggest).
  // Only links are merged: buttons (a dialog's Accept / Reject, a player's controls) stay separate stops,
  // except small icon buttons inside a picture card (a video's "⋮" menu).
  var VA=innerWidth*innerHeight, seen=new Map(), grouped=[];
  for(var k=0;k<out.length;k++){ var it=out[k], card=null, a=it.e.parentElement;
   var isLink=it.e.tagName=='A', small=it.r.width<=56&&it.r.height<=56;
   if(!isLink && !small){ grouped.push(it); continue; }
   for(var lv=0; a && a!==document.body && lv<8; lv++, a=a.parentElement){ var ar=a.getBoundingClientRect();
    if(ar.width*ar.height > VA*0.25 || ar.width > innerWidth*0.6) break; if(ar.width>=it.r.width && ar.height>=it.r.height) card=a; }
   if(!card || (!isLink && !card.querySelector('img,video'))){ grouped.push(it); continue; }
   var prev=seen.get(card);
   if(!prev){ it.card=card; seen.set(card,it); grouped.push(it); }
   else if(it.r.width*it.r.height > prev.r.width*prev.r.height){ grouped[grouped.indexOf(prev)]=it; seen.set(card,it); } }
  out=grouped;
  out.sort(function(a,b){ var ay=a.r.top+a.r.height/2, by=b.r.top+b.r.height/2;
   if(Math.abs(ay-by) < Math.min(a.r.height,b.r.height)/2) return a.r.left-b.r.left; return ay-by; });
  return out; }
 function place(){ if(!box) return; if(!cur||!document.contains(cur)){ box.style.display='none'; return; }
  var r=cur.getBoundingClientRect(); box.style.display='block';
  box.style.left=(r.left-4)+'px'; box.style.top=(r.top-4)+'px'; box.style.width=(r.width+8)+'px'; box.style.height=(r.height+8)+'px'; }
 function show(e){ cur=e;
  if(!box){ box=document.createElement('div');
   box.style.cssText='position:fixed;pointer-events:none;z-index:2147483647;border:3px solid #4FC3F7;border-radius:10px;box-shadow:0 0 0 3px rgba(0,0,0,.55),0 0 18px rgba(79,195,247,.8);transition:all .12s ease-out;box-sizing:border-box';
   document.documentElement.appendChild(box);
   addEventListener('scroll',place,true); addEventListener('resize',place); }
  if(!timer) timer=setInterval(place,600);
  var r=e.getBoundingClientRect();
  if(r.top<0||r.bottom>innerHeight||r.left<0||r.right>innerWidth){ try{ e.scrollIntoView({block:'center',inline:'nearest'}); }catch(x){ e.scrollIntoView(); } }
  place(); return 'ok'; }
 function inView(it){ return it.r.top>=0 && it.r.bottom<=innerHeight+2; }
 function move(d){ var L=list(); if(!L.length) return 'edge';
  var ci=-1; for(var i=0;i<L.length;i++) if(L[i].e===cur){ ci=i; break; }
  if(d=='first'||d=='last'||(ci<0&&d!='prev')){ var v=L.filter(inView); if(!v.length) v=L; return show((d=='last'?v[v.length-1]:v[0]).e); }
  if(ci<0) { var w=L.filter(inView); if(!w.length) w=L; return show(w[w.length-1].e); }
  if(d=='next') return ci+1<L.length ? show(L[ci+1].e) : 'edge';
  if(d=='prev') return ci>0 ? show(L[ci-1].e) : 'edge';
  var c=L[ci].r, cx=c.left+c.width/2, cy=c.top+c.height/2, best=null, bs=1e12;
  for(var k=0;k<L.length;k++){ if(k==ci) continue; var r=L[k].r, x=r.left+r.width/2, y=r.top+r.height/2, main, side;
   if(d=='down'){ if(r.top<c.bottom-4) continue; main=r.top-c.bottom; side=Math.abs(x-cx); }
   else if(d=='up'){ if(r.bottom>c.top+4) continue; main=c.top-r.bottom; side=Math.abs(x-cx); }
   else if(d=='right'){ if(r.left<c.right-4) continue; main=r.left-c.right; side=Math.abs(y-cy); }
   else { if(r.right>c.left+4) continue; main=c.left-r.right; side=Math.abs(y-cy); }
   var s=Math.max(main,0)+side*2.5; if(s<bs){ bs=s; best=L[k].e; } }
  if(best) return show(best);
  if(d=='down'||d=='up'){ var before=scrollY; scrollBy(0,(d=='down'?1:-1)*innerHeight*0.6); return scrollY!=before?'ok':'edge'; }
  return 'edge'; }
 function target(){ if(!cur||!document.contains(cur)) return null; var r=cur.getBoundingClientRect(), vv=window.visualViewport;
  var x=Math.min(Math.max(r.left+r.width/2,1),innerWidth-1), y=Math.min(Math.max(r.top+r.height/2,1),innerHeight-1);
  return [x-(vv?vv.offsetLeft:0), y-(vv?vv.offsetTop:0), vv?vv.width:innerWidth]; }
 window.__lbNav={ move:move, target:target, clear:function(){ cur=null; place(); if(timer){ clearInterval(timer); timer=0; } } };
})()"""

    /**
     * True when a car tap at this spot (fractions of the page's width and height) lands on a playing video's
     * bare picture, not on one of the player's buttons. Desktop players (Prime Video…) show their buttons only
     * when the mouse moves, and pause on a click: such a tap then only "moves the mouse" (see CarController).
     */
    fun onPlayingVideo(fx: Float, fy: Float): String = String.format(java.util.Locale.US, """
(function(fx,fy){ var vv=window.visualViewport, x=fx*(vv?vv.width:innerWidth)+(vv?vv.offsetLeft:0), y=fy*(vv?vv.height:innerHeight)+(vv?vv.offsetTop:0);
 var e=document.elementFromPoint(x,y); if(!e) return false;
 if(e.closest && e.closest('button,a,input,select,textarea,[role=button],[role=slider],[role=menuitem],[role=menu],[role=option],[role=checkbox],[role=radio]')) return false;
 return Array.prototype.some.call(document.querySelectorAll('video'),function(v){ var r=v.getBoundingClientRect();
  return !v.paused && r.width>200 && x>=r.left && x<=r.right && y>=r.top && y<=r.bottom; }); })(%.4f,%.4f)""", fx, fy)

    /** True while a video or sound on the page is playing (for the car's media buttons). */
    /**
     * What the page is playing, for the car's displays: from the page's own "media session" (what sites give
     * Android's lock screen: title, artist, artwork), else its share picture and title. JSON, or null.
     */
    const val NOW_INFO = """
(function(){ try{
 var v=Array.prototype.slice.call(document.querySelectorAll('video,audio')).filter(function(x){return x.readyState>0;})
   .sort(function(a,b){return (b.duration||0)-(a.duration||0);})[0];
 if(!v) return null;
 var m=(navigator.mediaSession&&navigator.mediaSession.metadata)||null;
 var art=null; if(m&&m.artwork&&m.artwork.length){ var best=m.artwork[m.artwork.length-1]; art=best&&best.src; }
 function meta(n){ var e=document.querySelector('meta[property="'+n+'"],meta[name="'+n+'"]'); return e?e.content:null; }
 if(!art) art=meta('og:image')||meta('twitter:image');
 if(art){ try{ art=new URL(art,location.href).href; }catch(e){ art=null; } }
 var t=(m&&m.title)||meta('og:title')||document.title||'';
 var a=(m&&(m.artist||m.album))||'';
 var d=isFinite(v.duration)?v.duration:0;
 return JSON.stringify({p:!v.paused&&!v.ended&&v.readyState>2,t:t.slice(0,200),a:a.slice(0,200),img:art&&art.length<2048?art:null,c:v.currentTime||0,d:d});
}catch(e){ return null; } })()"""

    const val IS_PLAYING = """
(function(){ return Array.prototype.slice.call(document.querySelectorAll('video,audio')).some(function(x){ return !x.paused && !x.ended && x.readyState>2; }); })()"""

    /** Jumps forward (or back, with a negative number) in the video that's playing. */
    fun seekBy(seconds: Int): String = """
(function(n){ var v=Array.prototype.slice.call(document.querySelectorAll('video,audio')).filter(function(x){return !x.paused;})[0]||document.querySelector('video');
 if(v){ try{ v.currentTime=Math.max(0,v.currentTime+n); }catch(e){} } })($seconds)"""

    /** Puts text into the field you last tapped on the page and presses Enter. Returns true if there was one. */
    fun typeInto(text: String): String = """
(function(t){ var e=document.activeElement;
 if(!e || !(e.tagName=='INPUT' || e.tagName=='TEXTAREA' || e.isContentEditable)) return false;
 if(e.isContentEditable){ e.textContent=t; }
 else { var proto = e.tagName=='TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
        Object.getOwnPropertyDescriptor(proto,'value').set.call(e,t); }
 e.dispatchEvent(new Event('input',{bubbles:true})); e.dispatchEvent(new Event('change',{bubbles:true}));
 ['keydown','keypress','keyup'].forEach(function(k){ e.dispatchEvent(new KeyboardEvent(k,{key:'Enter',code:'Enter',keyCode:13,which:13,bubbles:true})); });
 if(e.form){ try{ if(e.form.requestSubmit) e.form.requestSubmit(); else e.form.submit(); }catch(x){} }
 return true;
})(${JSONObject.quote(text)})"""
}
