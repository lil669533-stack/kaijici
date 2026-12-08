from pathlib import Path
import shutil
root = Path(__file__).resolve().parent.parent
dest = root / 'android/app/src/main/assets/web'
dest.mkdir(parents=True, exist_ok=True)
for name in ['index.html','styles.css','app.js','core.js','icon-192.png','icon-512.png','manifest.webmanifest']:
    shutil.copy2(root / 'app/web' / name, dest / name)
(dest / 'data').mkdir(exist_ok=True)
shutil.copy2(root / 'data/deck.json', dest / 'data/deck.json')
icons = root / 'android/app/src/main/res/drawable-nodpi'
icons.mkdir(parents=True, exist_ok=True)
shutil.copy2(root / 'app/web/icon-192.png', icons / 'app_icon.png')
p = dest / 'app.js'
s = p.read_text(encoding='utf-8')
def replace_between(start, end, new):
    global s
    i=s.index(start); j=s.index(end,i)
    s=s[:i]+new+'\n\n'+s[j:]
replace_between('  function loadState() {','  function fetchJson(','''  function loadState() {
    APP.online = false;
    try { return Promise.resolve(JSON.parse(AndroidStudy.getState())); }
    catch (e) { return Promise.resolve(null); }
  }''')
replace_between('  function ensureDeck() {','  /* ================= 工具', '''  function ensureDeck() {
    var cur=APP.state.deck;
    if(cur && cur.groups && cur.groups.length) return Promise.resolve();
    return fetchJson('data/deck.json').then(function(d){APP.state.deck=d;});
  }
  function save() { flush(); }
  function flush() {
    if (!AndroidStudy.saveState(JSON.stringify(APP.state))) toast('保存失败，请导出备份');
  }''')
replace_between('  function speak(text) {','  function speakCurrent()', '''  function speak(text) {
    text=String(text || '').trim();
    if(text) AndroidStudy.speak(text);
  }''')
replace_between('  function lookupWord(word) {','  function submitNotebookWord()', '''  function lookupWord(word) {
    var key=String(word).trim().toLowerCase();
    var item=C.allWords(APP.deck).find(function(x){return C.keyOf(x.w)===key;});
    if(!item) return Promise.reject(new Error('离线词库无此词'));
    return Promise.resolve(item.w);
  }''')
replace_between('  function exportDeck() {','  /* ---------- 统计', '''  function exportDeck() { AndroidStudy.exportJson('deck',JSON.stringify(APP.deck,null,2)); }''')
s=s.replace('      startHeartbeat();','')
s=s.replace('本地服务似乎没有启动。请双击项目里的 <b>start.command</b>，然后再刷新这一页。','无法读取手机内置词库。请尝试重新打开应用。')
p.write_text(s,encoding='utf-8')
h=dest/'index.html'
html=h.read_text(encoding='utf-8')
html=html.replace('<script src="app.js"></script>','<script src="app.js"></script>\n<script src="mobile.js"></script>')
h.write_text(html,encoding='utf-8')
(dest/'mobile.js').write_text("""(function(){
var root=document.getElementById('app');
function addBackup(){
 if(!window.__kaijici || window.__kaijici.view!=='import' || document.getElementById('mobileBackup')) return;
 var box=document.createElement('div'); box.className='panel'; box.id='mobileBackup';
 box.innerHTML='<h3>手机学习进度备份</h3><p class="desc">从电脑复制 progress.json 可恢复学习记录。恢复会覆盖手机进度。</p><button class="btn small" id="exportProgress">导出学习进度</button> <button class="btn small" id="restoreProgress">恢复学习进度</button>';
 root.appendChild(box);
 box.querySelector('#exportProgress').onclick=function(){AndroidStudy.exportJson('progress',JSON.stringify(window.__kaijici.state,null,2));};
 box.querySelector('#restoreProgress').onclick=function(){AndroidStudy.restore();};
}
new MutationObserver(addBackup).observe(root,{childList:true,subtree:true}); addBackup();
})();""",encoding='utf-8')
