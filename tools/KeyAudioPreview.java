package com.dddumpling.game;

import java.io.File;

/** Audition short key textures alone and under the game's synthesized music. */
final class KeyAudioPreview {
    public static void main(String[] args) throws Exception {
        File dir=new File(args.length>0?args[0]:"out/key-sfx");dir.mkdirs();
        int rate=Sfx.RATE;
        short[][] keys=new short[Glyph.COUNT][];
        int[] isolated=new int[rate*12],rapid=new int[rate*30];
        for(int key=0;key<keys.length;key++) {
            keys[key]=Sfx.build(Sfx.squishId(key));
            Wav.write(new File(dir,Glyph.NAME[key]+".wav"),keys[key],rate);
            add(isolated,keys[key],(int)((key*2+.25)*rate));
            add(isolated,keys[key],(int)((key*2+.8)*rate));
        }
        // Four, eight, then twelve presses/sec; repeated keys and alternating hands.
        int[] pattern={0,4,1,5,2,3,0,0,4,4,1,5,2,2,3,3};
        for(int section=0;section<3;section++) {
            int taps=4+section*4;
            for(int tap=0;tap<taps*10;tap++)add(rapid,keys[pattern[tap%pattern.length]],
                    section*10*rate+tap*rate/taps);
        }
        write(new File(dir,"six-characters.wav"),isolated);
        write(new File(dir,"rapid-tapping.wav"),rapid);
        short[] music=Music.loop(Music.SWING_STYLE,false);
        int[] mixed=rapid.clone();
        for(int i=0;i<mixed.length;i++)mixed[i]+=music[i%music.length];
        write(new File(dir,"rapid-tapping-with-music.wav"),mixed);
    }
    private static void add(int[] out,short[] pcm,int start) {
        for(int i=0;i<pcm.length && start+i<out.length;i++)out[start+i]+=pcm[i];
    }
    private static void write(File path,int[] mix) throws Exception {
        short[] pcm=new short[mix.length];
        for(int i=0;i<pcm.length;i++) {
            if(Math.abs(mix[i])>32767)throw new IllegalStateException("Audition clips: "+path);
            pcm[i]=(short)mix[i];
        }
        Wav.write(path,pcm,Sfx.RATE);
    }
}
