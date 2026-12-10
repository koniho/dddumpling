const test=require('node:test'),assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs');
function env(language,choice){
 const nodes=['Warming up the squishies…','Your keyboard crew','S D F / J K L'].map(value=>({nodeValue:value,parentElement:{closest:()=>false}}));
 const canvas={value:'DDDumpling game. Tap or swipe the playfield. Keyboard keys S D F J K L match the character deck. Escape pauses.',getAttribute(){return this.value;},setAttribute(k,v){this.value=v;}};
 const document={body:{},documentElement:{},getElementById:()=>canvas,createTreeWalker(){let i=-1;return {nextNode(){return ++i<nodes.length;},get currentNode(){return nodes[i];}};}};
 const win={document,NodeFilter:{SHOW_TEXT:4},navigator:{language},localStorage:{getItem:()=>choice},WeakMap};win.window=win;
 vm.createContext(win);for(const file of ['chinese-copy.js','localization.js'])vm.runInContext(fs.readFileSync('web/public/'+file,'utf8'),win);
 return {api:win.ddd.l10n,nodes,canvas,document};
}
test('Chinese browser shell translates loading, keyboard instructions and accessibility text',()=>{
 const e=env('zh-CN',null);assert.equal(e.nodes[0].nodeValue,'软萌伙伴正在热身……');assert.equal(e.nodes[1].nodeValue,'你的键盘伙伴');
 assert.equal(e.nodes[2].nodeValue,'S D F / J K L');assert.match(e.canvas.value,/按 Esc 暂停/);assert.equal(e.document.documentElement.lang,'zh-Hans');
});
test('saved language wins and runtime switching restores original copy',()=>{
 const e=env('zh-CN','1');assert.equal(e.nodes[0].nodeValue,'Warming up the squishies…');e.api.language('zh-CN');assert.equal(e.nodes[0].nodeValue,'软萌伙伴正在热身……');
 e.api.language('en-US');assert.equal(e.nodes[0].nodeValue,'Warming up the squishies…');assert.equal(e.api.text('Unknown copy'),'Unknown copy');
 assert.equal(env('en-US','2').document.documentElement.lang,'zh-Hans');
});
test('Chinese script takes precedence over region',()=>{
 assert.equal(env('zh-TW-u-nu-hanidec',null).document.documentElement.lang,'en');
 assert.equal(env('zh-Hant-CN',null).document.documentElement.lang,'en');assert.equal(env('zh-Hans-HK',null).document.documentElement.lang,'zh-Hans');
});
