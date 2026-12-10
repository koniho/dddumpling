'use strict';
(() => {
  window.ddd=window.ddd||{};
  const copies=ddd.chineseCopy, originals=new WeakMap();
  const simplified=tag=>/^zh(?:[-_]|$)/i.test(tag)&&(!/[-_]Hant(?:[-_]|$)/i.test(tag))&&(/[-_]Hans(?:[-_]|$)/i.test(tag)||!/^zh[-_](?:TW|HK|MO)(?:[-_]|$)/i.test(tag));
  let chinese=simplified(navigator.language||'en');
  try {const choice=localStorage.getItem('dddumpling.web.v1.Language');if(choice==='1')chinese=false;if(choice==='2')chinese=true;}catch{}
  const text=value=>chinese?(copies[value]??value):value;
  function refresh(root=document.body) {
    const walk=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);
    while(walk.nextNode()) {
      const node=walk.currentNode;if(node.parentElement.closest('script,style,canvas,output'))continue;
      const source=originals.get(node)??node.nodeValue;
      if(copies[source]!==undefined){originals.set(node,source);node.nodeValue=text(source);}
    }
    const canvas=document.getElementById('game');
    if(canvas){const source=originals.get(canvas)??canvas.getAttribute('aria-label');originals.set(canvas,source);canvas.setAttribute('aria-label',text(source));}
    document.documentElement.lang=chinese?'zh-Hans':'en';
    document.title=text('DDDumpling — Browser preview');
  }
  ddd.l10n={text,refresh,language(tag){const next=simplified(tag);if(next!==chinese){chinese=next;refresh();}}};
  refresh();
})();
