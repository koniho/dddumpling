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
                check("unsupported locale retains English "+tag,!Localization.simplified(tag));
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
            Mem mem=new Mem();mem.language=Localization.CHINESE;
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
