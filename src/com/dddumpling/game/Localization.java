package com.dddumpling.game;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Presentation-only localization. Never use translated text as a save key or game identifier. */
public final class Localization {
    public static final int SYSTEM=0, ENGLISH=1, CHINESE=2, JAPANESE=3, INDONESIAN=4, TRADITIONAL=5, COUNT=6;
    private static final String[] TAGS={"", "en-US", "zh-CN", "ja-JP", "id-ID", "zh-TW"};
    private static final String[] LABELS={"SYSTEM LANGUAGE", "English", "简体中文", "日本語", "Bahasa Indonesia", "繁體中文"};
    private static String systemTag="en";
    private static int preference;
    private static volatile int language=ENGLISH;
    private static final Map<String,String> cache=new HashMap<String,String>();
    private static final class Catalogue {
        final Node root=new Node();
        final java.util.Set<String> translations=new java.util.HashSet<String>();
    }
    private static final Catalogue[] catalogues=new Catalogue[COUNT];
    private static final class Node {
        final Map<Character,Node> children=new HashMap<Character,Node>();
        String value;
    }
    static {
        for(int i=0;i<COUNT;i++)catalogues[i]=new Catalogue();
        ChineseCatalog.load();JapaneseCatalog.load();IndonesianCatalog.load();TraditionalChineseCatalog.load();
    }
    private Localization() {}

    static void add(int locale,String source,String translation) {
        catalogues[locale].translations.add(translation);
        Node node=catalogues[locale].root;
        for(int i=0;i<source.length();i++) {
            char ch=fold(source.charAt(i));
            Node next=node.children.get(ch);
            if(next==null) {next=new Node();node.children.put(ch,next);}
            node=next;
        }
        node.value=translation;
    }
    private static char fold(char c) {return c>='A' && c<='Z'?(char)(c+32):c;}
    private static boolean letter(char c) {c=fold(c);return c>='a' && c<='z';}
    public static synchronized void systemLanguage(String tag) {
        systemTag=tag==null?"en":tag;select(preference);
    }
    public static synchronized void select(int value) {
        preference=validChoice(value);
        language=preference==SYSTEM?resolve(systemTag):preference;
        cache.clear();
    }
    static boolean simplified(String tag) {
        String s=tag.replace('_','-').toLowerCase(Locale.US);
        if(!s.equals("zh") && !s.startsWith("zh-"))return false;
        if(s.contains("-hant"))return false;
        if(s.contains("-hans"))return true;
        for(String part:s.split("-"))if(part.equals("tw") || part.equals("hk") || part.equals("mo"))return false;
        return true;
    }
    public static int validChoice(int value) {return value>=SYSTEM && value<COUNT?value:SYSTEM;}
    static int resolve(String tags) {
        for(String tag:tags.split(",")) {
            String s=tag.trim().replace('_','-').toLowerCase(Locale.US);
            if(simplified(s))return CHINESE;
            if(s.equals("zh") || s.startsWith("zh-"))return TRADITIONAL;
            int dash=s.indexOf('-');String base=dash<0?s:s.substring(0,dash);
            if(base.equals("en"))return ENGLISH;
            if(base.equals("ja"))return JAPANESE;
            if(base.equals("id") || base.equals("in"))return INDONESIAN;
        }
        return ENGLISH;
    }
    public static int language() {return language;}
    public static boolean chinese() {return language==CHINESE;}
    public static boolean localized() {return language!=ENGLISH;}
    static boolean cjk() {return language==CHINESE || language==JAPANESE || language==TRADITIONAL;}
    public static String speechTag() {return TAGS[language];}
    public static float speechPitch(float english) {return localized()?1f:english;}
    static String choice(int value) {return LABELS[validChoice(value)];}


    /** Longest catalogue phrase wins; boundaries prevent matches inside English words.
     * Fragment entries cover existing concatenated labels and typographic story lines. */
    public static synchronized String text(String source) {
        if(!localized() || source==null || source.isEmpty())return source;
        String saved=cache.get(source);if(saved!=null)return saved;
        Catalogue catalogue=catalogues[language];
        if(catalogue.translations.contains(source))return source;
        StringBuilder out=new StringBuilder();
        for(int i=0;i<source.length();) {
            Node node=catalogue.root;String value=null;int end=i;
            if(i==0 || !letter(source.charAt(i-1)) || !letter(source.charAt(i))) {
                for(int j=i;j<source.length();j++) {
                    node=node.children.get(fold(source.charAt(j)));if(node==null)break;
                    if(node.value!=null && (j+1==source.length() || !letter(source.charAt(j)) || !letter(source.charAt(j+1)))) {
                        value=node.value;end=j+1;
                    }
                }
            }
            if(value==null)out.append(source.charAt(i++));
            else {out.append(value);i=end;}
        }
        String result=out.toString();
        if(cache.size()>=512)cache.clear();
        cache.put(source,result);cache.put(result,result);return result;
    }
    /** Whole-message templates let translators reorder values without translating identifiers. */
    static String format(String source,Object... values) {
        String template=text(source);StringBuilder result=new StringBuilder();
        for(int i=0;i<template.length();) {
            if(template.charAt(i)=='{') {
                int end=template.indexOf('}',i+1);
                if(end>i+1)try {
                    int index=Integer.parseInt(template.substring(i+1,end));
                    if(index>=0 && index<values.length) {result.append(values[index]);i=end+1;continue;}
                }catch(NumberFormatException ignored) {}
            }
            result.append(template.charAt(i++));
        }
        return result.toString();
    }

    /** Translate complete messages, then wrap for the selected writing system. */
    static String[] wrap(String source,int latinColumns) {
        String value=text(source);
        java.util.ArrayList<String> lines=new java.util.ArrayList<String>();
        if(!hasCjk(value)) {
            StringBuilder line=new StringBuilder();
            for(String word:value.split(" +")) {
                if(line.length()>0 && line.length()+1+word.length()>latinColumns) {
                    lines.add(line.toString());line.setLength(0);
                }
                while(word.length()>latinColumns) {
                    if(line.length()>0) {lines.add(line.toString());line.setLength(0);}
                    lines.add(word.substring(0,latinColumns));word=word.substring(latinColumns);
                }
                if(line.length()>0)line.append(' ');
                line.append(word);
            }
            if(line.length()>0)lines.add(line.toString());
            return lines.toArray(new String[0]);
        }
        float width=0,limit=Math.max(1,latinColumns*.73f);StringBuilder line=new StringBuilder();
        for(int i=0;i<value.length();i++) {
            char ch=value.charAt(i);float advance=ch>=0x3000?1f:.73f;
            boolean closing="，。！？；：、）》】”’」』〕〉…ーぁぃぅぇぉっゃゅょァィゥェォッャュョ".indexOf(ch)>=0;
            if(width+advance>limit && line.length()>0 && !closing) {
                lines.add(line.toString().trim());line.setLength(0);width=0;
            }
            if(line.length()==0 && ch==' ')continue;
            line.append(ch);width+=advance;
        }
        if(line.length()>0)lines.add(line.toString().trim());
        return lines.toArray(new String[0]);
    }

    public static boolean hasCjk(String text) {
        for(int i=0;i<text.length();i++) {
            char c=text.charAt(i);
            if((c>=0x3040 && c<=0x30ff) || (c>=0x3400 && c<=0x9fff) || (c>=0xff66 && c<=0xff9f))return true;
        }
        return false;
    }
    public static boolean hasChinese(String text) {
        for(int i=0;i<text.length();i++)if(text.charAt(i)>=0x3400 && text.charAt(i)<=0x9fff)return true;
        return false;
    }
    /** Keep translated labels inside the space reserved by the original layout. */
    public static float size(String source,String translated,float size) {
        if(source.equals(translated))return size;
        float before=advance(source),after=advance(translated);
        return after>before?size*before/after:size;
    }
    /** Fit a translated label to its actual control, not the English word's width. */
    static float fit(String text,float size,float width) {return Math.min(size,width/Math.max(1,advance(text)));}
    private static float advance(String text) {
        float n=0;for(int i=0;i<text.length();i++)n+=text.charAt(i)>=0x3000?1f:.73f;return n;
    }
}
