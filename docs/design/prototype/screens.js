/* Screen definitions. All titles, artists and file names are invented sample data. */
const P = {
  play:'<path d="M8 5l11 7-11 7z" fill="currentColor"/>', pause:'<path d="M8 5v14M16 5v14" stroke-width="3"/>',
  next:'<path d="M6 5l10 7-10 7zM18 5v14" fill="currentColor"/>', prev:'<path d="M18 5L8 12l10 7zM6 5v14" fill="currentColor"/>',
  back:'<path d="M19 12H5M11 6l-6 6 6 6"/>', close:'<path d="M6 6l12 12M18 6L6 18"/>', search:'<circle cx="11" cy="11" r="6"/><path d="M20 20l-4.5-4.5"/>',
  more:'<path d="M12 5h.01M12 12h.01M12 19h.01" stroke-width="3"/>', sort:'<path d="M4 7h16M7 12h10M10 17h4"/>',
  gear:'<circle cx="12" cy="12" r="3"/><path d="M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M18.4 5.6l-2.1 2.1M7.7 16.3l-2.1 2.1"/>',
  video:'<rect x="3" y="5" width="18" height="14" rx="3"/><path d="M10 9l5 3-5 3z"/>', music:'<path d="M9 18V5l11-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="17" cy="16" r="3"/>',
  list:'<path d="M4 6h12M4 12h12M4 18h8M19 15v6M16 18h6"/>', folder:'<path d="M3 7a2 2 0 012-2h4l2 2h8a2 2 0 012 2v8a2 2 0 01-2 2H5a2 2 0 01-2-2z"/>',
  heart:'<path d="M12 20S4 15 4 9a4 4 0 018-1 4 4 0 018 1c0 6-8 11-8 11z"/>', history:'<path d="M4 12a8 8 0 108-8 8 8 0 00-7 4M4 4v4h4M12 8v4l3 2"/>',
  lock:'<rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V8a4 4 0 018 0v3"/>', unlock:'<rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V8a4 4 0 017.5-2"/>',
  rotate:'<rect x="7" y="7" width="10" height="10" rx="2" transform="rotate(45 12 12)"/><path d="M3 10a9 9 0 017-7M21 14a9 9 0 01-7 7"/>',
  pip:'<rect x="3" y="5" width="18" height="14" rx="2"/><rect x="12" y="11" width="6" height="5" fill="currentColor"/>',
  audio:'<path d="M4 10v4M8 6v12M12 9v6M16 4v16M20 10v4"/>', cc:'<rect x="3" y="5" width="18" height="14" rx="3"/><path d="M7 14h4M13 14h4M7 10h2M11 10h6"/>',
  speed:'<path d="M4 17a9 9 0 1116 0M12 14l4-5"/>', fit:'<path d="M4 9V5h4M20 9V5h-4M4 15v4h4M20 15v4h-4"/>',
  moon:'<path d="M20 14A8 8 0 1110 4a7 7 0 0010 10z"/>', repeat:'<path d="M17 3l3 3-3 3M4 11V9a3 3 0 013-3h13M7 21l-3-3 3-3M20 13v2a3 3 0 01-3 3H4"/>',
  shuffle:'<path d="M4 7h3c5 0 5 10 10 10h3M4 17h3c2 0 3-1.5 4-3M14 9c1-1.3 2-2 3-2h3M18 4l3 3-3 3M18 14l3 3-3 3"/>',
  queue:'<path d="M4 6h16M4 12h10M4 18h10M18 12v7l4-3.5z"/>', sun:'<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.5 1.5M17.5 17.5L19 19M19 5l-1.5 1.5M6.500 17.500L5 19"/>',
  vol:'<path d="M4 9h4l5-4v14l-5-4H4zM17 9a4 4 0 010 6M19.500 6.500a8 8 0 010 11"/>', plus:'<path d="M12 5v14M5 12h14"/>', check:'<path d="M5 13l4 4L19 7"/>',
  share:'<circle cx="6" cy="12" r="3"/><circle cx="18" cy="5" r="3"/><circle cx="18" cy="19" r="3"/><path d="M8.500 10.500l7-4M8.500 13.500l7 4"/>',
  trash:'<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/>', edit:'<path d="M4 20l4-1L19 8l-3-3L5 16z"/>', info:'<circle cx="12" cy="12" r="9"/><path d="M12 11v6M12 7.500h.01"/>',
  alert:'<path d="M12 3l10 18H2zM12 10v5M12 18h.01"/>', shield:'<path d="M12 3l8 3v6c0 5-4 8-8 9-4-1-8-4-8-9V6z"/>', eq:'<path d="M5 4v16M12 4v16M19 4v16M2.500 9h5M9.500 15h5M16.500 8h5"/>',
  drag:'<path d="M5 9h14M5 15h14"/>', chev:'<path d="M9 5l7 7-7 7"/>', link:'<path d="M10 14a4 4 0 006 0l3-3a4 4 0 00-6-6l-1 1M14 10a4 4 0 00-6 0l-3 3a4 4 0 006 6l1-1"/>'
};
const ic = n => `<svg class="i" viewBox="0 0 24 24" aria-hidden="true">${P[n]}</svg>`;
const ib = (n, label, go, cls='') => `<button class="ib ${cls}" aria-label="${label}" ${go?`data-go="${go}"`:''}>${ic(n)}</button>`;

/* building blocks */
const status = () => `<div class="status"><span>9:41</span><span>▮▮▮ 78%</span></div>`;
const topBar = (title, actions='') => `<div class="top"><h1>${title}</h1>${actions}</div>`;
const backTop = (title, go, actions='') => `<div class="top back">${ib('back','Back',go)}<h1>${title}</h1>${actions}</div>`;
const chips = (a, on=0) => `<div class="chips">${a.map((c,i)=>`<span class="chip ${i===on?'on':''}">${c}</span>`).join('')}</div>`;
const sec = (t, more='', go='') => `<div class="sec">${t}${more?`<small data-go="${go}">${more}</small>`:''}</div>`;
const thumb = (t, dur='', prog, extra='') => `<div class="thumb t${t}" ${extra}>${dur?`<span class="dur">${dur}</span>`:''}${prog?`<div class="prog"><i style="width:${prog}%"></i></div>`:''}</div>`;
const VIDS = [
  [1,'The Last Monsoon.mkv','1:52:08','1.4 GB · 1080p',38], [2,'River Notes — Episode 3.mp4','24:10','310 MB · 720p'],
  [3,'Physics lecture 12 — Waves.mp4','58:42','540 MB · 720p',71], [4,'Night Train to Sylhet.mkv','2:04:55','2.1 GB · 1080p'],
  [5,'Family picnic 2026.mp4','06:31','220 MB · 1080p'], [6,'Garden timelapse.webm','01:12','38 MB · 4K']];
const card = v => `<div data-go="player">${thumb(v[0],v[2],v[4])}<div style="display:flex;align-items:flex-start"><div style="flex:1;min-width:0"><div class="name">${v[1]}</div><div class="meta">${v[3]}</div></div><button data-go="details" aria-label="More options" style="padding:8px 0 8px 4px">${ic('more')}</button></div></div>`;
const vrow = (v, o={}) => `<div class="row ${o.cls||''}" data-go="${o.go||'player'}">${thumb(v[0],v[2],v[4])}<div class="grow"><div class="name">${v[1]}</div><div class="meta">${v[3]}</div></div>${o.end ?? ib('more','More options','details')}</div>`;
const row = (lead, name, meta, end='', go='', cls='') => `<div class="row ${cls}" ${go?`data-go="${go}"`:''}>${lead}<div class="grow"><div class="name">${name}</div>${meta?`<div class="meta">${meta}</div>`:''}</div>${end}</div>`;
const art = (t, n='music') => `<div class="art t${t}">${ic(n)}</div>`;
const lead = n => `<div class="art" style="background:var(--surface2);color:var(--accent)">${ic(n)}</div>`;
const sw = on => `<span class="sw ${on?'on':''}" style="margin-right:12px"></span>`;
const chev = `<span class="ib">${ic('chev')}</span>`;
const tick = `<span class="ib act">${ic('check')}</span>`;

/* Release of the screen being drawn: later-release items stay hidden on earlier screens. */
let REL = 1;
const from = (n, html) => REL >= n ? html : '';
const libChips = () => chips(['All','Unwatched', ...(REL >= 2 ? ['Favourites'] : []), 'Long','HD']);
const navTabs = [['videos','video','Videos'],['songs','music','Music'],['playlists','list','Playlists'],['folders','folder','Folders']];
const tabRelease = {videos:1, folders:1, playlists:2, songs:3};
const nav = on => `<nav class="nav">${navTabs.filter(t => REL >= tabRelease[t[0]]).map(t=>`<button class="${on===t[0]?'on':''}" data-go="${t[0]}"><em>${ic(t[1])}</em>${t[2]}</button>`).join('')}</nav>`;
const mini = (name='Paper Boats', meta='Mitali Sen · Rain Season', go='nowplaying') => `<div class="mp" data-go="${go}">${art(3)}<div class="grow"><div class="name">${name}</div><div class="meta">${meta}</div></div>${ib('pause','Pause')}${ib('next','Next')}<div class="prog"><i style="width:44%"></i></div></div>`;
const actionsLib = `${ib('search','Search','search')}${ib('sort','Sort and view','sortsheet')}${ib('gear','Settings','settings')}`;

const app = (body, tab, o={}) => status()+(o.head||'')+`<div class="body">${body}</div>`+(o.mini||'')+(tab?nav(tab):'')+(o.over||'');
const sheet = (title, inner) => `<div class="sheet-wrap"><div class="sheet"><div class="grab"></div><h3>${title}</h3>${inner}</div></div>`;
const dialog = (title, text, actions) => `<div class="dialog-wrap"><div class="dialog"><h3>${title}</h3>${text}<div class="actions">${actions}</div></div></div>`;
const state = (icon, title, text, actions='') => `<div class="state"><div class="big">${ic(icon)}</div><h2>${title}</h2><p>${text}</p>${actions}</div>`;

/* screen bodies reused behind sheets */
const videosBody = () => `${libChips()}
  <div class="hero" data-go="player">${thumb(1,'',38)}<div class="info"><div><b>The Last Monsoon</b><span>1 h 9 min left · Continue</span></div><div class="play">${ic('play')}</div></div></div>
  ${sec('Also in progress', from(2,'History'),'history')}<div class="hrow">${[VIDS[2],VIDS[3]].map((v,i)=>`<div data-go="player">${thumb(v[0],v[2],i?12:71)}<div class="name">${v[1]}</div></div>`).join('')}</div>
  ${sec('Recently added','6 videos','videos')}<div class="grid">${VIDS.map(card).join('')}</div>`;
const videos = (o={}) => app(videosBody(), 'videos', {head: topBar('OmniPlay', actionsLib), ...o});

/* player */
const frame = `<div class="frame"></div>`;
const controls = (o={}) => `<div class="scrim"></div><div class="ctl">
  <div class="r">${ib('back','Back','videos')}<div class="title">The Last Monsoon<small>2 of 14 · Movies</small></div>${from(2, ib('queue','Queue','p_queue'))}${ib('rotate','Rotate','p_portrait')}${ib('pip','Picture in picture','pip')}${ib('lock','Lock controls','p_locked')}</div>
  <div class="center">${ib('prev','Previous')}<button class="main-btn" aria-label="Pause">${ic('pause')}</button>${ib('next','Next')}</div>
  <div class="seek"><u></u><i></i><b></b>${o.ab?'<s style="left:31%"></s><s style="left:52%"></s>':''}</div>
  <div class="r"><div class="time">47:05 / 1:52:08</div>${ib('audio','Audio track','p_audio')}${ib('cc','Subtitles','p_subs')}${ib('repeat','A-B repeat','p_ab',o.ab?'act':'')}${ib('moon','Sleep timer','p_sleep',o.sleep?'act':'')}${ib('speed','Playback speed','p_speed')}${ib('fit','Resize','p_zoom')}</div></div>`;
const playerOnly = over => frame+over;
const panel = (title, inner) => `<div class="panel"><h3>${title}</h3>${inner}</div>`;
const pick = (name, meta, on, go) => row('', name, meta, on?tick:'', go, on?'cur':'');

/* settings */
const setRow = (icon, name, meta, end=chev, go='') => row(lead(icon), name, meta, end, go);
const appHead = (t, go='settings') => backTop(t, go);

/* [id, group, title, status(E exists, P partial/redesign, N new), release, frame(''|land|tab), note(Bangla), html] */
const SCREENS = [
['welcome','প্রথম চালু ও অবস্থা','First launch','P','R1','',`এখনকার permission পর্দার নতুন রূপ। কী চাওয়া হচ্ছে আর কেন, তা এক পর্দায়। নেটওয়ার্ক না থাকার প্রতিশ্রুতিই অ্যাপের পরিচয়।`,
 ()=>app(`<div class="state"><div class="big">${ic('video')}</div><h2>Your videos, ready to play</h2><p>OmniPlay reads the media already on this phone. It has no internet permission, so nothing can leave the device.</p><button class="btn" data-go="loading">Allow access to videos</button><p style="font-size:12px">Music access is asked only when you open the Music tab.</p></div>`)],
['denied','প্রথম চালু ও অবস্থা','Permission denied','P','R1','',`একবার "না" বললে আবার চাওয়া যায়। লাইব্রেরি ছাড়াও ফাইল বেছে চালানোর পথ থাকে (নতুন)।`,
 ()=>app(state('shield','OmniPlay can’t see your videos','Without media access the library stays empty. You can still open a single file.',`<button class="btn" data-go="welcome">Try again</button><button class="btn ghost" data-go="player">Open a file…</button>`))],
['deniedforever','প্রথম চালু ও অবস্থা','Permission blocked','E','R1','',`সিস্টেম আর প্রম্পট দেখাবে না, তাই সরাসরি অ্যাপ-সেটিংসে পাঠানো হয় (এখনও আছে)।`,
 ()=>app(state('lock','Access is turned off','Android won’t ask again. Turn on “Videos” for OmniPlay in system settings.',`<button class="btn">Open settings</button>`))],
['partial','প্রথম চালু ও অবস্থা','Partial access (Android 14+)','N','R1','',`Android 14-এ "Select videos" বাছলে শুধু কিছু ভিডিও মেলে। অ্যাপ এখন এই অবস্থা আলাদা করে ধরে না।`,
 ()=>app(`<div class="banner">You shared 3 videos with OmniPlay.<br><button class="btn text" data-go="videos">Choose more</button> &nbsp; <button class="btn text" data-go="videos">Allow all</button></div><div class="grid">${VIDS.slice(0,3).map(card).join('')}</div>`,'videos',{head:topBar('OmniPlay',actionsLib)})],
['loading','প্রথম চালু ও অবস্থা','Loading','P','R1','',`প্রথম স্ক্যানের সময় ঘূর্ণির বদলে skeleton। পরের বার Room cache থেকে সাথে সাথে দেখা যায় (এখনও আছে)।`,
 ()=>app(`<div class="meta" style="padding:0 16px 10px">Looking for videos…</div><div class="hero"><div class="sk" style="aspect-ratio:16/9"></div></div><div class="grid" style="margin-top:18px">${'<div><div class="sk" style="aspect-ratio:16/9"></div><div class="sk" style="height:12px;margin-top:8px"></div></div>'.repeat(6)}</div>`,'videos',{head:topBar('OmniPlay')})],
['empty','প্রথম চালু ও অবস্থা','Empty library','P','R1','',`কী করলে ভিডিও আসবে তা বলা হয়।`,
 ()=>app(state('video','No videos yet','Copy or download a video to this phone and it will appear here.',`<button class="btn ghost" data-go="loading">Scan again</button>`),'videos',{head:topBar('OmniPlay',ib('gear','Settings','settings'))})],
['allhidden','প্রথম চালু ও অবস্থা','All folders hidden','E','R1','',`এখনকার লেখার সাথে সরাসরি বোতাম।`,
 ()=>app(state('folder','Every video folder is hidden','Show a folder again to fill your library.',`<button class="btn" data-go="set_library">Manage hidden folders</button>`),'videos',{head:topBar('OmniPlay',ib('gear','Settings','settings'))})],

['videos','ভিডিও লাইব্রেরি','Videos — home','P','R1','',`প্রথম নজরে "যেখানে ছিলেন"। বড় কার্ডের পেছনের আভা থাম্বনেইলের রং থেকে আসে (palette লাইব্রেরি আগেই যোগ করা)। ফিল্টার চিপ নতুন; Favourites চিপ R2 থেকে।`,
 ()=>videos()],
['videolist','ভিডিও লাইব্রেরি','Videos — list view','E','R1','',`বড় ফাইল-নাম পড়ার জন্য।`,
 ()=>app(libChips()+VIDS.map(v=>vrow(v)).join(''),'videos',{head:topBar('OmniPlay',actionsLib)})],
['sortsheet','ভিডিও লাইব্রেরি','Sort and view','P','R1','',`তিনটা আলাদা বোতামের বদলে এক শিট। পছন্দ সেভ থাকবে (এখন অ্যাপ বন্ধ করলে হারায়)।`,
 ()=>videos({over:sheet('Sort and view', chips(['Grid','List'])+pick('Date added','Newest first',true,'videos')+pick('Name','A to Z',false,'videos')+pick('Duration','Longest first',false,'videos')+pick('Size','Largest first',false,'videos'))})],
['search','ভিডিও লাইব্রেরি','Search results','P','R1','',`ভিডিও, ফোল্ডার ও পরে গান — একসাথে। এখন শুধু শিরোনাম।`,
 ()=>app(`<div class="search">${ib('back','Close search','videos')}<span>mon</span>${ib('close','Clear','searchempty')}</div>${chips(['All','Videos', ...(REL >= 3 ? ['Music'] : []), 'Folders'])}${sec('Videos')}${vrow(VIDS[0])}${sec('Folders')}${row(lead('folder'),'Monsoon trip','12 videos',chev,'folderdetail')}`)],
['searchempty','ভিডিও লাইব্রেরি','Search — no results','E','R1','',`কী খোঁজা হয়েছে তা দেখিয়ে বের হওয়ার পথ।`,
 ()=>app(`<div class="search">${ib('back','Close search','videos')}<span>zebra</span>${ib('close','Clear','search')}</div>`+state('search','Nothing matches “zebra”','Check the spelling, or search inside hidden folders from Settings.',`<button class="btn ghost" data-go="search">Clear search</button>`))],
['select','ভিডিও লাইব্রেরি','Multi-select','N','R2','',`লম্বা চাপে বাছাই: একসাথে প্লেলিস্টে যোগ, শেয়ার, মোছা।`,
 ()=>app(VIDS.map((v,i)=>vrow(v,{cls:i<2?'sel':'',end:i<2?tick:'<span class="ib"></span>'})).join(''),'',{head:backTop('2 selected','videos',ib('list','Add to playlist','addto')+ib('share','Share')+ib('trash','Delete','deletedlg'))})],
['details','ভিডিও লাইব্রেরি','Video actions and details','P','R1','',`কাজগুলো আগে, তথ্য পরে। Share/Rename/Delete আছে; বাকিগুলো নতুন।`,
 ()=>videos({over:sheet('The Last Monsoon.mkv', row(lead('play'),'Play from start','','','player')+from(2, row(lead('queue'),'Play next','','','videos')+row(lead('heart'),'Add to favourites','','','videos')+row(lead('list'),'Add to playlist','','','addto'))+row(lead('share'),'Share','')+row(lead('edit'),'Rename','','','renamedlg')+row(lead('trash'),'Delete','','','deletedlg')+row(lead('info'),'Details','1920×1080 · H.264 · 1.4 GB · Movies/'))})],
['renamedlg','ভিডিও লাইব্রেরি','Rename','E','R1','',`এক্সটেনশন অপরিবর্তিত থাকে (এখনকার আচরণ)।`,
 ()=>videos({over:dialog('Rename video',`<div class="field">The Last Monsoon <span class="meta">.mkv</span></div>`,`<button class="btn text" data-go="videos">Cancel</button><button class="btn" data-go="videos">Rename</button>`)})],
['deletedlg','ভিডিও লাইব্রেরি','Delete confirmation','E','R1','',`Android 11+-এ সিস্টেম নিজেই এই নিশ্চিতকরণ দেখায়; ছবিটা Android 10-এর অ্যাপ-ডায়ালগ।`,
 ()=>videos({over:dialog('Delete video?','“The Last Monsoon.mkv” will be deleted from this device.',`<button class="btn text" data-go="videos">Cancel</button><button class="btn" data-go="videos">Delete</button>`)})],

['folders','ফোল্ডার','Folders','P','R1','',`ফোল্ডারের নাম, সংখ্যা, আর কভার। উপরের চিপে সমতল / গাছ-আকার (R2)।`,
 ()=>app(from(2, chips(['All folders','Tree']))+[['Movies',14,1],['Lectures',32,3],['Camera',118,5],['Downloads',9,4],['Monsoon trip',12,2]].map(f=>row(`<div style="width:76px">${thumb(f[2])}</div>`,f[0],f[1]+' videos',ib('more','Folder options','folderdetail'),'folderdetail')).join(''),'folders',{head:topBar('Folders',actionsLib)})],
['folderdetail','ফোল্ডার','Folder contents','P','R1','',`"Play all" নতুন। ফোল্ডার লুকানো আছে; pin নতুন।`,
 ()=>app(`<div style="display:flex;gap:8px;padding:0 16px 8px"><button class="btn" data-go="player">${ic('play')}Play all</button><button class="btn ghost" data-go="player">${ic('shuffle')}Shuffle</button></div>`+VIDS.slice(0,4).map(v=>vrow(v)).join(''),'folders',{head:backTop('Movies','folders',ib('search','Search','search')+ib('more',REL >= 2 ? 'Hide or pin folder' : 'Hide folder','set_library'))})],

['songs','মিউজিক','Songs','N','R3','',`অডিও স্ক্যান, আলাদা অনুমতি (READ_MEDIA_AUDIO), Room-এ নতুন টেবিল লাগবে।`,
 ()=>app(chips(['Songs','Albums','Artists','Folders'])+row(lead('shuffle'),'Shuffle all','248 songs','','nowplaying')+[['Paper Boats','Mitali Sen · 3:48',3],['Harbour Lights','The Low Tides · 4:12',4],['Second Rain','Mitali Sen · 5:01',1],['Green Signal','Arko Roy · 2:57',6],['Old Courtyard','Nadia Karim · 4:33',5],['Slow Ferry','The Low Tides · 3:20',2]].map((s,i)=>row(art(s[2]),s[0],s[1],ib('more','Song options','addto'),'nowplaying',i?'':'cur')).join(''),'songs',{head:topBar('Music',actionsLib),mini:mini()})],
['albums','মিউজিক','Albums','N','R3','',`অ্যালবাম আর্ট MediaStore থেকে।`,
 ()=>app(chips(['Songs','Albums','Artists','Folders'],1)+`<div class="grid">${[['Rain Season','Mitali Sen',3],['Tidewater','The Low Tides',4],['City Green','Arko Roy',6],['Courtyard','Nadia Karim',5]].map(a=>`<div data-go="album"><div class="art big t${a[2]}">${ic('music')}</div><div class="name">${a[0]}</div><div class="meta">${a[1]}</div></div>`).join('')}</div>`,'songs',{head:topBar('Music',actionsLib),mini:mini()})],
['album','মিউজিক','Album','N','R3','',`শিল্পীর পাতাও একই কাঠামো।`,
 ()=>app(`<div style="padding:0 76px"><div class="art big t3">${ic('music')}</div></div><div style="text-align:center;padding:12px"><h2>Rain Season</h2><div class="meta">Mitali Sen · 2024 · 3 songs</div><div style="display:flex;gap:8px;justify-content:center;margin-top:10px"><button class="btn" data-go="nowplaying">${ic('play')}Play</button><button class="btn ghost" data-go="nowplaying">${ic('shuffle')}Shuffle</button></div></div>`+['Paper Boats','Second Rain','Tin Roof'].map((s,i)=>row(`<span class="meta" style="width:20px">${i+1}</span>`,s,'3:48',ib('more','Song options','addto'),'nowplaying',i?'':'cur')).join(''),'songs',{head:backTop('Album','albums')})],
['artists','মিউজিক','Artists','N','R3','',``,
 ()=>app(chips(['Songs','Albums','Artists','Folders'],2)+[['Arko Roy',3,6],['Mitali Sen',18,3],['Nadia Karim',7,5],['The Low Tides',11,4]].map(a=>row(`<div class="art t${a[2]}" style="border-radius:50%">${ic('music')}</div>`,a[0],a[1]+' songs',chev,'album')).join(''),'songs',{head:topBar('Music',actionsLib),mini:mini()})],
['nowplaying','মিউজিক','Now playing','N','R3','',`গানের ক্ষেত্রে Back মানে ছোট করে mini player-এ যাওয়া, থামানো নয়। এটা ভিডিওর বর্তমান নিয়ম থেকে আলাদা — আপনার অনুমোদন লাগবে।`,
 ()=>app(`<div style="padding:4px 28px"><div class="art big t3">${ic('music')}</div><div style="display:flex;align-items:center;margin-top:18px"><div style="flex:1"><h2>Paper Boats</h2><div class="meta">Mitali Sen · Rain Season</div></div>${ib('heart','Favourite',null,'act')}</div></div><div class="slider" style="margin:18px 28px 4px"><i style="width:44%"></i><b style="left:44%"></b></div><div class="meta" style="display:flex;justify-content:space-between;padding:0 28px"><span>1:41</span><span>3:48</span></div><div style="display:flex;justify-content:space-around;align-items:center;padding:14px 16px">${ib('shuffle','Shuffle',null,'act')}${ib('prev','Previous')}<button class="play" style="width:68px;height:68px" aria-label="Pause">${ic('pause')}</button>${ib('next','Next')}${ib('repeat','Repeat')}</div><div style="display:flex;justify-content:space-around">${ib('queue','Queue','mqueue')}${ib('cc','Lyrics','lyrics')}${ib('eq','Equaliser','equaliser')}${ib('moon','Sleep timer')}</div>`,'',{head:backTop('Playing from Songs','songs',ib('more','More','addto'))})],
['mqueue','মিউজিক','Queue','N','R2','',`টেনে ক্রম বদল, সোয়াইপে বাদ, প্লেলিস্ট হিসেবে সেভ।`,
 ()=>app(['Paper Boats','Harbour Lights','Second Rain','Green Signal','Old Courtyard'].map((s,i)=>row(`<span class="ib">${ic('drag')}</span>`,s,i?'Up next':'Now playing',ib('close','Remove'),'nowplaying',i?'':'cur')).join(''),'',{head:backTop('Queue · 5','nowplaying',ib('plus','Save as playlist','newlist'))})],
['lyrics','মিউজিক','Lyrics','N','R3','',`ফাইলে থাকা lyrics বা ব্যবহারকারীর বাছা .lrc। অনলাইন থেকে আনা হবে না।`,
 ()=>app(`<div style="padding:16px 24px;font-size:20px;line-height:2;font-weight:600"><p class="meta" style="font-size:18px">Sample line one of the song</p><p style="color:var(--accent)">Sample line two, playing now</p><p class="meta" style="font-size:18px">Sample line three</p><p class="meta" style="font-size:18px">Sample line four</p></div><div style="text-align:center"><button class="btn ghost">Choose .lrc file…</button></div>`,'',{head:backTop('Paper Boats','nowplaying'),mini:mini()})],
['equaliser','মিউজিক','Equaliser hand-off','N','R3','',`নিজের স্লাইডার না বানিয়ে সিস্টেমের equaliser খোলা। ফোনে না থাকলে এই বার্তা।`,
 ()=>app(state('eq','No system equaliser found','This phone doesn’t provide one. Volume boost still works from the player.',`<button class="btn ghost" data-go="nowplaying">Back to player</button>`),'',{head:backTop('Equaliser','nowplaying')})],

['playlists','প্লেলিস্ট ও ইতিহাস','Playlists','N','R2','',`ব্যবহারকারীর ডেটা: আলাদা ডেটাবেস আর আসল migration বাধ্যতামূলক।`,
 ()=>app(row(lead('heart'),'Favourites','18 items',chev,'playlist')+row(lead('history'),'History','Last 30 days',chev,'history')+row(lead('plus'),'New playlist','','','newlist')+sec('Your playlists')+row(art(4,'video'),'Exam revision','9 videos',chev,'playlist')+row(art(3),'Evening songs','24 songs',chev,'playlist'),'playlists',{head:topBar('Playlists',actionsLib),mini:mini()})],
['playlist','প্লেলিস্ট ও ইতিহাস','Playlist detail','N','R2','',`মিশ্র তালিকা নয়: একটা প্লেলিস্টে হয় ভিডিও, নয় গান।`,
 ()=>app(`<div style="display:flex;gap:8px;padding:0 16px 8px"><button class="btn" data-go="player">${ic('play')}Play</button><button class="btn ghost" data-go="player">${ic('shuffle')}Shuffle</button></div>`+[VIDS[2],VIDS[1],VIDS[3]].map(v=>vrow(v,{end:ib('drag','Reorder')})).join(''),'playlists',{head:backTop('Exam revision','playlists',ib('more','Rename or delete playlist'))})],
['addto','প্লেলিস্ট ও ইতিহাস','Add to playlist','N','R2','',``,
 ()=>videos({over:sheet('Add to playlist',row(lead('plus'),'New playlist','','','newlist')+pick('Favourites','18 items',true,'videos')+pick('Exam revision','9 videos',false,'videos'))})],
['newlist','প্লেলিস্ট ও ইতিহাস','New playlist','N','R2','',``,
 ()=>videos({over:dialog('New playlist',`<div class="field">Weekend</div>`,`<button class="btn text" data-go="playlists">Cancel</button><button class="btn" data-go="playlist">Create</button>`)})],
['history','প্লেলিস্ট ও ইতিহাস','History','N','R2','',`বন্ধ রাখা ও মোছা যায়। শেষ করা ভিডিওও থাকে।`,
 ()=>app(sec('Today')+vrow([1,VIDS[0][1],VIDS[0][2],'38% watched',38])+vrow([3,VIDS[2][1],VIDS[2][2],'71% watched',71])+sec('Yesterday')+vrow([2,VIDS[1][1],VIDS[1][2],'Finished']),'playlists',{head:backTop('History','playlists',ib('trash','Clear history'))})],

['player','ভিডিও প্লেয়ার','Controls visible','P','R1','land',`এখনকার সব বোতাম থাকছে, সাথে queue, buffered অংশ আর ফোল্ডারে অবস্থান। সক্রিয় নিয়ন্ত্রণ amber।`,
 ()=>playerOnly(controls())],
['p_seek','ভিডিও প্লেয়ার','Seek gesture','E','R1','land',`আড়াআড়ি টানলে কত সরল আর কোথায় পৌঁছাবে।`,
 ()=>playerOnly(`<div class="hud"><b>+00:42</b>47:47</div>`)],
['p_volume','ভিডিও প্লেয়ার','Volume boost','E','R1','land',`১০০%-এর উপরে meter amber।`,
 ()=>playerOnly(`<div class="hud">${ic('vol')}<div class="meter"><i style="width:70%;background:#F2B35A"></i></div><b>140%</b>boost</div>`)],
['p_bright','ভিডিও প্লেয়ার','Brightness gesture','E','R1','land',``,
 ()=>playerOnly(`<div class="hud">${ic('sun')}<div class="meter"><i style="width:55%"></i></div><b>55%</b></div>`)],
['p_hidden','ভিডিও প্লেয়ার','Watching (controls hidden)','E','R1','land',`ছবির ওপর কিছু নেই; শুধু সাবটাইটেল।`,
 ()=>playerOnly(`<div class="subtitle" style="bottom:26px">The river rose before anyone woke.</div>`)],
['p_resume','ভিডিও প্লেয়ার','Resumed — start over','N','R1','land',`Resume আছে; "Start over" নতুন, কয়েক সেকেন্ড পরে মিলিয়ে যায়।`,
 ()=>playerOnly(`<div style="position:absolute;left:50%;bottom:26px;transform:translateX(-50%);background:#1C202Bee;color:#fff;border-radius:99px;padding:4px 6px 4px 18px;display:flex;align-items:center;gap:10px;white-space:nowrap;z-index:3">Resumed at 42:10 <button class="btn text" data-go="player">Start over</button></div>`)],
['p_locked','ভিডিও প্লেয়ার','Locked','E','R1','land',`শুধু unlock বোতাম।`,
 ()=>playerOnly(`<div style="position:absolute;right:20px;top:50%;transform:translateY(-50%);color:#fff;background:#000A;border-radius:50%">${ib('lock','Unlock','player')}</div>`)],
['p_audio','ভিডিও প্লেয়ার','Audio tracks','P','R1','land',`ছোট dropdown-এর বদলে পাশের প্যানেল, ভিডিও দেখা যায়। অডিও delay libmpv-তে (R4)।`,
 ()=>playerOnly(controls()+panel('Audio',pick('Bangla','AAC · Stereo',true,'player')+pick('English','AC3 · 5.1',false,'player')+from(4, sec('Audio delay')+'<div class="meta" style="padding:0 18px">−　0.0 s　+</div>')))],
['p_subs','ভিডিও প্লেয়ার','Subtitles','P','R1','land',`ট্র্যাক, ফাইল থেকে লোড, delay আছে; স্টাইলের শর্টকাট নতুন।`,
 ()=>playerOnly(panel('Subtitles',pick('Off','',false,'player')+pick('Bangla','SRT',true,'player')+pick('English','ASS',false,'player')+row('','Delay +0.3 s','',`<button class="btn text">−</button><button class="btn text">+</button>`)+row('','Load from file…','',chev)+row('','Appearance','',chev,'set_subs')))],
['p_speed','ভিডিও প্লেয়ার','Playback speed','P','R1','land',`বর্তমান গতি চিহ্নিত (এখন চিহ্ন নেই)।`,
 ()=>playerOnly(controls()+panel('Speed',[0.5,0.75,1,1.25,1.5,1.75,2].map(s=>pick(s===1?'Normal':s+'×','',s===1,'player')).join('')))],
['p_sleep','ভিডিও প্লেয়ার','Sleep timer','E','R1','land',``,
 ()=>playerOnly(controls({sleep:1})+panel('Sleep timer',pick('Off (14:52 left)','',false,'player')+pick('15 minutes','',true,'player')+pick('30 minutes','',false,'player')+pick('60 minutes','',false,'player')+pick('End of this file','',false,'player')))],
['p_ab','ভিডিও প্লেয়ার','A-B repeat active','P','R1','land',`seek bar-এ A আর B দাগ (নতুন)।`,
 ()=>playerOnly(controls({ab:1}))],
['p_zoom','ভিডিও প্লেয়ার','Resize and zoom','E','R1','land',`Fit → Crop → Stretch; দুই আঙুলে zoom।`,
 ()=>playerOnly(`<div class="hud"><b>Crop</b>Pinch to zoom · 1.0×</div>`)],
['p_queue','ভিডিও প্লেয়ার','Up next','N','R2','land',`queue ভেতরে আছে, দেখার পর্দা নেই।`,
 ()=>playerOnly(controls()+panel('Up next · Movies',[VIDS[0],VIDS[3],VIDS[1]].map((v,i)=>row(`<div style="width:84px">${thumb(v[0],v[2])}</div>`,v[1],i?'':'Now playing','','player',i?'':'cur')).join('')))],
['p_buffer','ভিডিও প্লেয়ার','Opening / buffering','N','R1','land',`বড় ফাইল খুলতে দেরি হলে কালো পর্দার বদলে অবস্থা।`,
 ()=>`<div class="ctl"><div class="r">${ib('back','Back','videos')}<div class="title">Night Train to Sylhet</div></div><div class="center"><div class="sk" style="width:72px;height:72px;border-radius:50%"></div></div><div style="text-align:center" class="meta">Opening…</div></div>`],
['p_error','ভিডিও প্লেয়ার','Unsupported media','P','R1','land',`বার্তা ও তিন বোতাম আছে; "Details" নতুন (codec জানানো)।`,
 ()=>`<div class="state">${ic('alert')}<h2>Can’t play this video</h2><p>This file’s format isn’t supported, or the file is damaged.</p><div style="display:flex;gap:8px"><button class="btn" data-go="player">Try again</button><button class="btn ghost" data-go="player">Next file</button><button class="btn ghost" data-go="videos">Go back</button></div><button class="btn text">Show details</button></div>`],
['p_gone','ভিডিও প্লেয়ার','File unavailable','E','R1','land',``,
 ()=>`<div class="state">${ic('folder')}<h2>Can’t open this file</h2><p>It may have been moved or deleted, or OmniPlay no longer has permission to read it.</p><div style="display:flex;gap:8px"><button class="btn" data-go="player">Try again</button><button class="btn ghost" data-go="videos">Go back</button></div></div>`],
['p_portrait','ভিডিও প্লেয়ার','Portrait video','P','R1','',`খাড়া ভিডিওর বিন্যাস।`,
 ()=>frame+`<div class="scrim"></div><div class="ctl"><div class="r">${ib('back','Back','videos')}<div class="title">Family picnic 2026</div>${ib('rotate','Rotate','player')}${ib('lock','Lock','p_locked')}</div><div class="center">${ib('prev','Previous')}<button class="main-btn" aria-label="Pause">${ic('pause')}</button>${ib('next','Next')}</div><div class="seek"><u></u><i></i><b></b></div><div class="r"><div class="time">02:44 / 06:31</div></div><div class="r" style="justify-content:space-between">${ib('audio','Audio')}${ib('cc','Subtitles')}${ib('repeat','Repeat')}${ib('moon','Sleep')}${ib('speed','Speed')}${ib('fit','Resize')}${ib('pip','PiP','pip')}</div></div>`],

['pip','সিস্টেম ও ব্যাকগ্রাউন্ড','Picture in picture','E','—','',`Android আঁকে; আমরা শুধু ভিডিওর অনুপাত দিই।`,
 ()=>status()+`<div class="body"><div class="state"><p>Another app</p></div><div style="position:absolute;right:12px;bottom:40px;width:210px;border-radius:14px;overflow:hidden;box-shadow:0 8px 30px #000a" data-go="player">${thumb(1)}</div></div>`],
['notif','সিস্টেম ও ব্যাকগ্রাউন্ড','Background playback notification','E','—','',`Media3 ও Android আঁকে।`,
 ()=>status()+`<div class="body" style="padding:14px"><div style="background:var(--surface2);border-radius:22px;padding:16px" data-go="player"><div class="meta">OmniPlay</div><div style="display:flex;gap:12px;align-items:center;margin:8px 0"><div style="flex:1"><div class="name">The Last Monsoon</div><div class="meta">Movies</div></div>${art(1,'video')}</div><div class="slider" style="margin:12px 0"><i style="width:42%"></i></div><div style="display:flex;justify-content:center;gap:30px">${ib('prev','Previous')}${ib('pause','Pause')}${ib('next','Next')}</div></div></div>`],
['lockscreen','সিস্টেম ও ব্যাকগ্রাউন্ড','Lock screen','E','—','',``,
 ()=>status()+`<div class="body" style="padding:14px"><div style="text-align:center;font-size:64px;margin:50px 0">9:41</div><div style="background:var(--surface2);border-radius:22px;padding:16px"><div class="name">Paper Boats</div><div class="meta">Mitali Sen</div><div style="display:flex;justify-content:center;gap:30px;margin-top:10px">${ib('prev','Previous')}${ib('pause','Pause')}${ib('next','Next')}</div></div></div>`],
['minibg','সিস্টেম ও ব্যাকগ্রাউন্ড','Mini player (video audio)','N','R1','',`ভিডিওর শব্দ পেছনে চলাকালে অ্যাপে ফিরলে এখন নিয়ন্ত্রণ নেই। mini player সেই ফাঁক ভরে।`,
 ()=>videos({mini:mini('The Last Monsoon','Playing in background','player')})],

['settings','সেটিংস','Settings','P','R1','',`এক পাতার বদলে বিভাগ।`,
 ()=>app(setRow('play','Playback','Resume, seek step, background',chev,'set_play')+setRow('fit','Gestures','Swipes, double tap, long press',chev,'set_gest')+setRow('cc','Subtitles','Size and colour',chev,'set_subs')+setRow('folder','Library',REL >= 2 ? 'Hidden folders, history' : 'Hidden folders, resume',chev,'set_library')+setRow('sun','Appearance','Theme and language',chev,'set_look')+setRow('shield','Privacy','What OmniPlay stores',chev,'set_privacy')+setRow('info','About and licences','Version 0.1.0',chev,'about'),'',{head:appHead('Settings','videos')})],
['set_play','সেটিংস','Playback settings','N','R1','',``,
 ()=>app(setRow('history','Resume where I left off','',sw(1))+setRow('next','Play next automatically','',sw(1))+setRow('speed','Remember speed per video','',sw(0))+setRow('audio','Preferred audio language','Bangla')+setRow('cc','Preferred subtitle language','Off')+setRow('pip','Picture in picture on Home','',sw(1))+setRow('moon','Keep audio playing in background','',sw(1)),'',{head:appHead('Playback')})],
['set_gest','সেটিংস','Gesture settings','N','R1','',`R1: চালু/বন্ধ ও seek ধাপ। R4: বাম-ডান অদলবদল, সংবেদনশীলতা।`,
 ()=>app(setRow('sun','Left swipe','Brightness')+setRow('vol','Right swipe','Volume')+setRow('next','Double tap seek','10 seconds')+setRow('speed','Long press speed','2×')+setRow('drag','Swipe to seek','',sw(1))+setRow('plus','Pinch to zoom','',sw(1)),'',{head:appHead('Gestures')})],
['set_subs','সেটিংস','Subtitle appearance','E','R1','',`আছে; একই নিয়ন্ত্রণ নতুন চেহারায়।`,
 ()=>app(`<div style="margin:4px 16px;height:140px;border-radius:14px;background:#2B3A4A;display:flex;align-items:flex-end;justify-content:center;padding:18px;color:#fff;text-align:center;text-shadow:0 1px 3px #000">This is how subtitles will look.</div>${sec('Size: 100%')}<div class="slider"><i style="width:34%"></i><b style="left:34%"></b></div>${sec('Text colour')}<div class="chips">${['#fff','#FFEB3B','#69F0AE','#40C4FF'].map((c,i)=>`<span style="width:44px;height:44px;border-radius:50%;background:${c};border:${i?'1px solid var(--line)':'4px solid var(--accent)'}"></span>`).join('')}</div>${sec('Background')}${chips(['None','Shade','Black','White'],1)}<div style="padding:0 6px"><button class="btn text">Reset to default</button></div>`,'',{head:appHead('Subtitles')})],
['set_library','সেটিংস','Library and hidden folders','P','R1','',`Hidden folders আছে; বাকিগুলো নতুন।`,
 ()=>app(sec('Hidden folders')+setRow('folder','WhatsApp Video','',`<button class="btn text" data-go="videos">Show</button>`)+sec(REL >= 2 ? 'History' : 'Resume')+from(2, setRow('history','Keep watch history','',sw(1)))+setRow('trash',REL >= 2 ? 'Clear history and resume points' : 'Clear resume points',''),'',{head:appHead('Library')})],
['set_look','সেটিংস','Appearance and language','N','R1','',`ডিফল্ট Cinematic dark। Dynamic colour ঐচ্ছিক। ভাষা: Android-এর per-app language।`,
 ()=>app(sec('Theme')+chips(['Dark','Light','System'])+setRow('sun','Use wallpaper colours','Android 12+',sw(0))+setRow('fit','True black','For OLED screens',sw(0))+setRow('info','Language','System default'),'',{head:appHead('Appearance')})],
['set_privacy','সেটিংস','Privacy','N','R1','',``,
 ()=>app(state('shield','Everything stays on this phone','No internet permission, no accounts, no analytics. OmniPlay stores only your library cache, resume points, subtitle choices and settings.',`<button class="btn ghost">Clear stored data</button>`),'',{head:appHead('Privacy')})],
['about','সেটিংস','About and licences','E','R1','',``,
 ()=>app(setRow('info','Version 0.1.0','')+sec('Open-source components')+['AndroidX Media3 · Apache-2.0','mpv · LGPL','FFmpeg · LGPL','libass · ISC'].map(l=>row('',l,'',chev)).join('')+`<div class="banner">LGPL source is provided on request.</div>`,'',{head:appHead('About')})],

['bangla','প্রবেশযোগ্যতা ও বড় পর্দা','Bangla, large text','P','R1','',`বাংলা অনুবাদ আছে, কোনো ডিভাইসে চোখে দেখা হয়নি। বড় ফন্টে এক কলাম।`,
 ()=>status()+`<div class="top"><h1>ভিডিও</h1>${ib('search','খুঁজুন','search')}${ib('gear','সেটিংস','settings')}</div><div class="body" style="padding:0 14px;zoom:1.2">${sec('দেখা চালিয়ে যান')}${thumb(1,'1:52:08',38)}<div class="name">বর্ষার শেষ দিন.mkv</div><div class="meta">আর ৬৯ মিনিট বাকি</div></div>`+nav('videos')],
['tablet','প্রবেশযোগ্যতা ও বড় পর্দা','Tablet — navigation rail','N','R4','tab',`৬০০dp+ চওড়ায় নিচের বার বাম পাশে যায়। Android 16+ বড় পর্দায় orientation lock উপেক্ষা করে।`,
 ()=>status()+`<div style="display:flex;flex:1;min-height:0"><nav style="width:92px;background:var(--surface);display:flex;flex-direction:column;gap:18px;padding-top:14px">${navTabs.map((t,i)=>`<button data-go="${t[0]}" style="display:flex;flex-direction:column;align-items:center;font-size:11px;color:${i?'var(--muted)':'var(--accent)'}">${ic(t[1])}${t[2]}</button>`).join('')}</nav><div class="body">${topBar('Videos',actionsLib)}<div class="grid g4">${VIDS.concat(VIDS.slice(0,2)).map(card).join('')}</div></div></div>`],

['net','ঐচ্ছিক (আলাদা সিদ্ধান্ত)','Open network stream','N','R5?','',`INTERNET অনুমতি লাগবে, তাই "অফলাইন" প্রতিশ্রুতি ভাঙে। সুপারিশ: করবেন না, অথবা আলাদা build।`,
 ()=>app(`<div style="padding:8px 16px"><div class="field">http://192.168.0.10/movie.mp4</div><p class="meta" style="margin:10px 0">Only open links you trust.</p><button class="btn">Play</button></div>`,'',{head:backTop('Network stream','folders')})],
['vault','ঐচ্ছিক (আলাদা সিদ্ধান্ত)','Private folder','N','R5?','',`অ্যাপ আনইনস্টল করলে ভেতরের ফাইল হারায়। এই ঝুঁকি মেনে নিলে তবেই।`,
 ()=>app(state('lock','Private folder','Files moved here are hidden from other apps. Uninstalling OmniPlay deletes them permanently.',`<button class="btn">Set up with screen lock</button>`),'',{head:backTop('Private','folders')})],
];
