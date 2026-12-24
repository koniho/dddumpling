'use strict';
(() => {
  window.ddd=window.ddd||{};
  const catalogues=ddd.copies, originals=new WeakMap();
  const simplified=tag=>/^zh(?:[-_]|$)/i.test(tag)&&(!/[-_]Hant(?:[-_]|$)/i.test(tag))&&(/[-_]Hans(?:[-_]|$)/i.test(tag)||!/^zh[-_](?:TW|HK|MO)(?:[-_]|$)/i.test(tag));
  function resolve(tags){
    for(const tag of tags.split(',')){
      const value=tag.trim().replaceAll('_','-'),base=value.split('-')[0].toLowerCase();
      if(simplified(value))return 'zh-Hans';
      if(base==='zh')return 'zh-Hant';
      if(base==='ja')return 'ja';
      if(base==='id'||base==='in')return 'id';
      if(base==='en')return 'en';
    }
    return 'en';
  }
  let locale=resolve((navigator.languages||[navigator.language||'en']).join(','));
  try {const choice=Number(localStorage.getItem('dddumpling.web.v1.Language'));if(Number.isInteger(choice)&&choice>0&&choice<6)locale=['','en','zh-Hans','ja','id','zh-Hant'][choice];}catch{}
  const text=value=>catalogues[locale]?.[value]??value;
  function refresh(root=document.body) {
    const walk=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);
    while(walk.nextNode()) {
      const node=walk.currentNode;if(node.parentElement.closest('script,style,canvas,output'))continue;
      const source=originals.get(node)??node.nodeValue;
      if(catalogues['zh-Hans'][source]!==undefined){originals.set(node,source);node.nodeValue=text(source);}
    }
    const canvas=document.getElementById('game');
    if(canvas){const source=originals.get(canvas)??canvas.getAttribute('aria-label');originals.set(canvas,source);canvas.setAttribute('aria-label',text(source));}
    document.documentElement.lang=locale;
    document.title=text('DDDumpling — Browser preview');
  }
  ddd.l10n={text,refresh,language(tag){const next=resolve(tag);if(next!==locale){locale=next;refresh();}}};
  refresh();
})();
