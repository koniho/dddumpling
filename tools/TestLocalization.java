package com.dddumpling.game;

/** Language is presentation state: switching must preserve progress, input and random streams. */
final class TestLocalization extends Check {
    private static boolean chinese(String value) {
        return Localization.hasChinese(value) && !value.matches(".*[A-Za-z].*");
    }
    static void all(Layout L) {
        try {
            for(String tag:new String[]{"zh","zh-CN","zh_SG","zh-Hans","zh-Hans-HK"})
                check("Simplified Chinese locale "+tag,Localization.simplified(tag));
            for(String tag:new String[]{"en-CN","zh-TW","zh-Hant-CN","ja","zh-HK","zh-MO","zh-TW-u-nu-hanidec"})
                check("Traditional or other locale is not Simplified "+tag,!Localization.simplified(tag));
            for(String tag:new String[]{"zh-TW","zh_HK","zh-MO","zh-Hant","zh-Hant-CN","zh-TW-u-nu-hanidec"})
                check("Traditional Chinese locale "+tag,Localization.resolve(tag)==Localization.TRADITIONAL);
            check("non-Chinese tag in China retains English",Localization.resolve("en-CN")==Localization.ENGLISH);
            Localization.systemLanguage("zh-TW");Localization.select(Localization.SYSTEM);
            check("system language selects Traditional Chinese",Localization.text("SETTINGS").equals("設定")
                    && Localization.text("Time Attack").equals("計時挑戰") && Localization.speechTag().equals("zh-TW"));
            Localization.systemLanguage("zh-CN");Localization.select(Localization.SYSTEM);
            check("system language selects Chinese",Localization.text("SETTINGS").equals("设置"));
            Localization.select(Localization.ENGLISH);
            check("English override preserves copy",Localization.text("SETTINGS").equals("SETTINGS"));
            Localization.select(Localization.CHINESE);
            check("dynamic counter preserves quantity",Localization.text("COLLECTED 12 TIMES").equals("已收集 12 次"));
            check("unrecognized copy falls back",Localization.text("UntranslatedExample").equals("UntranslatedExample"));
            check("Chinese copy is idempotent",Localization.text("设置").equals("设置"));
            check("whole-message templates reorder values",Localization.format("{0} OF {1} COLLECTED",3,62).equals("已收集 3 / 62"));
            check("placeholder values are not interpreted",Localization.format("COLLECTED {0} TIMES","{1}").equals("已收集 {1} 次"));
            check("input symbols remain unchanged",Localization.text("S D F / J K L").equals("S D F / J K L"));
            check("countdown is distinct from release-note time",Localization.text("TIME!").equals("时间到！") && Localization.text("survival time!").equals("你的生存时长！"));
            check("Chinese speech uses Mandarin with natural pitch",Localization.speechTag().equals("zh-CN") && Localization.speechPitch(1.9f)==1f);
            final java.util.ArrayList<String> drawn=new java.util.ArrayList<String>();
            Painter recording=(Painter)java.lang.reflect.Proxy.newProxyInstance(Painter.class.getClassLoader(),
                    new Class<?>[]{Painter.class},(proxy,method,args)-> {
                        if(method.getName().equals("text") || method.getName().equals("literalText"))
                            drawn.add(method.getName()+":"+args[0]);
                        return null;
                    });
            boolean subtitles=true;
            for(int who=0;who<Collect.COUNT;who++) {
                drawn.clear();Collect.name(new OpacityPainter(recording,.5f),who,100,100,20,0xffffffff,Painter.CENTER,true);
                subtitles &= drawn.size()==2 && drawn.get(0).equals("literalText:"+Collect.NAME[who])
                        && drawn.get(1).equals("literalText:"+Localization.text(Collect.NAME[who]));
            }
            check("all squishy names preserve English above localized subtitles through painter wrappers",subtitles);
            Localization.select(Localization.ENGLISH);drawn.clear();
            Collect.name(recording,0,100,100,20,0xffffffff,Painter.CENTER,true);
            check("English squishy names have no duplicate subtitle",drawn.size()==1 && drawn.get(0).equals("literalText:"+Collect.NAME[0]));
            Localization.select(Localization.CHINESE);
            boolean stories=true,names=true;
            for(int i=0;i<Collect.COUNT;i++) {
                names &= chinese(Narration.name(i));
                for(String line:Narration.lines(i))stories &= chinese(line);
            }
            check("every collectible name is spoken in Chinese",names);
            check("every collectible place and story is spoken in Chinese",stories);
            boolean tutorials=true,linesFit=true;
            for(int skin=0;skin<Skins.COUNT;skin++)for(int message=TutorialSpeech.MATCH;message<=TutorialSpeech.DIVIDE_TAPS;message++) {
                for(int page=0;page<TutorialSpeech.pageCount(message,skin);page++) {
                    String spoken=TutorialSpeech.spokenPage(message,page,skin);
                    tutorials &= chinese(spoken);
                    if(!chinese(spoken))check("untranslated tutorial "+message+"/"+skin+"/"+page+": "+spoken,false);
                    String[] lines=TutorialSpeech.pageLines(message,page,skin);
                    linesFit &= lines.length<=3;
                    for(String line:lines)linesFit &= line.length()<=18;
                }
            }
            check("every tutorial and skin has complete Chinese narration",tutorials);
            check("Chinese tutorial pages fit three short lines",linesFit);
            boolean releases=true;
            for(String title:ReleaseContent.TITLES)releases &= Localization.hasChinese(Localization.text(title));
            for(String[] entry:ReleaseContent.TEXT)for(String line:entry)releases &= !Localization.text(line).equals(line);
            check("all release-history copy translates",releases);
            boolean accessories=true;
            for(String name:Accessories.NAME)accessories &= chinese(Localization.text(name));
            for(String goal:Accessories.GOAL)accessories &= chinese(Localization.text(goal));
            check("all accessories and earning goals translate",accessories);
            for(int i=0;i<Collect.COUNT;i++) {
                String prefix=Localization.text(Collect.NAME[i]+"... versus ");
                check("boss word timing uses translated prefix "+i,Narration.versusOpponentOffset(i)==prefix.length());
            }
            check("Japanese and Indonesian locale aliases resolve",Localization.resolve("ja_JP")==Localization.JAPANESE
                    && Localization.resolve("id-ID")==Localization.INDONESIAN && Localization.resolve("in_ID")==Localization.INDONESIAN);
            check("preferred supported language wins",Localization.resolve("fr-FR,ja-JP,en-US")==Localization.JAPANESE
                    && Localization.resolve("en-US,ja-JP")==Localization.ENGLISH);
            check("invalid saved languages return to system",Localization.validChoice(99)==Localization.SYSTEM);
            check("kana uses the CJK font path",Localization.hasCjk("ひらがな カタカナ") && !Localization.hasCjk("Pengaturan"));
            String previousPages="";
            for(int locale:new int[]{Localization.JAPANESE,Localization.INDONESIAN,Localization.CHINESE,Localization.TRADITIONAL,Localization.JAPANESE}) {
                Localization.select(locale);
                String settings=Localization.text("SETTINGS");
                check("selected locale translates settings "+locale,!settings.equals("SETTINGS"));
                check("translated copy survives a fresh presentation pass "+locale,settings.equals(Localization.text(settings)));
                String spoken=TutorialSpeech.spokenPage(TutorialSpeech.COMPANION,0);
                check("switching invalidates tutorial pages "+locale,!spoken.equals(previousPages));previousPages=spoken;
                boolean fits=true;
                for(int skin=0;skin<Skins.COUNT;skin++)for(int message=TutorialSpeech.MATCH;message<=TutorialSpeech.DIVIDE_TAPS;message++)
                    for(int page=0;page<TutorialSpeech.pageCount(message,skin);page++) {
                        String[] lines=TutorialSpeech.pageLines(message,page,skin);
                        fits &= lines.length<=3;
                        for(String line:lines)fits &= line.length()<=(Localization.cjk()?18:22);
                    }
                check("localized tutorial pages remain bounded "+locale,fits);
                String tag=locale==Localization.JAPANESE?"ja-JP":locale==Localization.INDONESIAN?"id-ID":locale==Localization.TRADITIONAL?"zh-TW":"zh-CN";
                check("narration selects matching natural voice "+locale,Localization.speechTag().equals(tag) && Localization.speechPitch(2)==1);
                boolean titles=true;
                for(int who=0;who<Collect.COUNT;who++) {
                    drawn.clear();Collect.name(recording,who,100,100,20,0xffffffff,Painter.CENTER,true);
                    titles &= drawn.get(0).equals("literalText:"+Collect.NAME[who]);
                    String translated=Localization.text(Collect.NAME[who]);
                    titles &= translated.equals(Collect.NAME[who])?drawn.size()==1:
                            drawn.size()==2 && drawn.get(1).equals("literalText:"+translated);
                }
                check("English identities retain selected-language subtitles "+locale,titles);
            }
            Localization.select(Localization.INDONESIAN);
            check("Indonesian wrapping preserves word boundaries",java.util.Arrays.equals(Localization.wrap("satu dua tiga empat",8),new String[]{"satu dua","tiga","empat"}));
            Mem mem=new Mem();mem.language=Localization.TRADITIONAL;
            GameCore c=new GameCore(mem,739L);
            c.startGame();long collected=c.collected;int state=c.state,stage=c.stage;
            float clock=c.clock;
            c.preferences.cycleLanguage(c);
            check("language change persists without changing the run",mem.language==Localization.SYSTEM && c.state==state && c.stage==stage && c.clock==clock && c.collected==collected);
            c.preferences.cycleLanguage(c);
            check("reopening restores override",new GameCore(mem,739L).preferences.language==Localization.ENGLISH && !Localization.chinese());
            PlayerSettings.open(c);c.preferences.panelEntrance=1;
            check("language selector has its own header target",PlayerSettings.hit(c,L,L.w*.67f,PlayerSettings.top(L)+PlayerSettings.unit(L)*1.9f)==PlayerSettings.LANGUAGE);
            check("close remains reachable",PlayerSettings.hit(c,L,PlayerSettings.right(L)-PlayerSettings.unit(L)*.4f,PlayerSettings.top(L)+PlayerSettings.unit(L)*1.5f)==PlayerSettings.CLOSE);
            Localization.select(Localization.CHINESE);
            GameCore first=new GameCore(null,739L);first.startGame();
            Localization.select(Localization.ENGLISH);Localization.select(Localization.CHINESE);
            GameCore same=new GameCore(null,739L);same.startGame();
            check("language switches do not consume game randomness",first.rnd.nextLong()==same.rnd.nextLong());
        } finally {Localization.systemLanguage("en");Localization.select(Localization.SYSTEM);}
    }
}
