package com.dddumpling.game;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Presentation-only localization. Never use translated text as a save key or game identifier. */
public final class Localization {
    public static final int SYSTEM=0, ENGLISH=1, CHINESE=2;
    private static String systemTag="en";
    private static int preference;
    private static volatile boolean chinese;
    private static final Map<String,String> cache=new HashMap<String,String>();
    private static final Node root=new Node();
    private static final class Node {
        final Map<Character,Node> children=new HashMap<Character,Node>();
        String value;
    }
    static { ChineseCatalog.load(); }
    private Localization() {}

    static void add(String source,String translation) {
        Node node=root;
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
        preference=value>=SYSTEM && value<=CHINESE?value:SYSTEM;
        chinese=preference==CHINESE || (preference==SYSTEM && simplified(systemTag));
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
    public static boolean chinese() {return chinese;}
    public static String speechTag() {return chinese?"zh-CN":"en-US";}
    public static float speechPitch(float english) {return chinese?1f:english;}
    static String choice(int value) {return value==ENGLISH?"English":value==CHINESE?"简体中文":"SYSTEM LANGUAGE";}

    /** Longest catalogue phrase wins; boundaries prevent matches inside English words.
     * Fragment entries cover existing concatenated labels and typographic story lines. */
    public static synchronized String text(String source) {
        if(!chinese || source==null || source.isEmpty())return source;
        String saved=cache.get(source);if(saved!=null)return saved;
        StringBuilder out=new StringBuilder();
        for(int i=0;i<source.length();) {
            Node node=root;String value=null;int end=i;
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
        cache.put(source,result);return result;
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

    /** Wrap Chinese before drawing, including punctuation, rather than splitting English first. */
    static String[] wrap(String source,int latinColumns) {
        String value=text(source);
        java.util.ArrayList<String> lines=new java.util.ArrayList<String>();
        if(!hasChinese(value))return new String[]{value};
        float width=0,limit=Math.max(1,latinColumns*.73f);StringBuilder line=new StringBuilder();
        for(int i=0;i<value.length();i++) {
            char ch=value.charAt(i);float advance=ch>=0x3000?1f:.73f;
            boolean closing="，。！？；：、）》】”’".indexOf(ch)>=0;
            if(width+advance>limit && line.length()>0 && !closing) {
                lines.add(line.toString().trim());line.setLength(0);width=0;
            }
            if(line.length()==0 && ch==' ')continue;
            line.append(ch);width+=advance;
        }
        if(line.length()>0)lines.add(line.toString().trim());
        return lines.toArray(new String[0]);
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
    private static float advance(String text) {
        float n=0;for(int i=0;i<text.length();i++)n+=text.charAt(i)>=0x3000?1f:.73f;return n;
    }
}
