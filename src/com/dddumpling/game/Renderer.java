package com.dddumpling.game;

/**
 * Frame orchestration and the play field itself: the danger line, the words, shots,
 * particles and the key deck.
 *
 * Everything behind or over the field is in {@link Sky}, the readouts are in {@link Hud},
 * and the full-screen states are in {@link Screens}.
 */
final class Renderer extends Draw {

    private Renderer() {}

    static void deckShade(Painter p,GameCore c,Layout L,float hurt,float gone) {
        int tint=Glyph.mix(Lands.background(c),BG_HI,.35f);
        tint=Glyph.mix(tint,Underwater.WATER,Underwater.presence(c));
        tint=Glyph.mix(Glyph.mix(tint,BG_HURT,hurt*.35f),c.survival.active?BG_HI:BG_DEATH,gone*.85f);
        int[] colors=new int[Gradients.SAMPLES];
        for(int i=0;i<colors.length;i++) {
            float t=Gradients.STOPS[i];colors[i]=Glyph.withAlpha(tint,Math.round(180*t*t*(3-2*t)));
        }
        float margin=shakeMargin(c,L);
        p.verticalGradient(-margin,L.deckTop-L.h*.045f,L.w+margin,L.h+margin,colors,Gradients.STOPS);
    }

    static float shakeMargin(GameCore c, Layout L) { return Math.max(0f, c.shake) * .016f * L.w; }

    static void draw(Painter p, GameCore c, Layout L) {
        p=Skins.painter(p,c.preferences.skin);
        p=new OpacityPainter(p,1f) {
            public int accessory(int who,int slot) {return c.wardrobe.equipped(who,slot);}
            public float accessorySize(float radius) {return radius/L.w;}
            public DuckBodies ducks() {return c.ducks;}
            public GatorCompanion gator() {return c.gator;}
        };
        if(c.duel!=null) {DuelScreen.draw(p,c,L);return;}
        if(c.onboarding.practice!=null) {
            Onboarding.draw(p,c,L);
            if(c.settingsOpen)PlayerSettings.draw(p,c,L);
            Pause.draw(p,c,L);return;
        }
        if (c.townOpen) {
            TownScreen.draw(p,c,L);
            Pause.draw(p,c,L);
            return;
        }
        if (c.state == GameCore.BONUS && CaveInterlude.active(c)) {
            if(c.mining.active) CaveMiningScreen.draw(p,c,L);
            else if(c.cart.active) CaveCartScreen.draw(p,c,L);
            else CaveBandScreen.draw(p,c,L);
            Onboarding.draw(p,c,L);
            if(c.settingsOpen) PlayerSettings.draw(p,c,L);
            Pause.draw(p,c,L);
            return;
        }
        if (c.state == GameCore.PLAY && c.monochromeFade > 0f) p = new MonochromePainter(p,c.monochromeFade);
        float harm = c.harm();
        // Low health drags the whole palette toward red, and the pulse quickens with it.
        float hurtPulse = 0.5f + 0.5f * (float) Math.sin(c.clock * (2.6f + 5.5f * harm));
        float hurt = harm * (0.55f + 0.45f * hurtPulse);

        // Adventure drains to green; Survival's departing stripes reveal the purple title palette.
        float gone = BossVictory.backdropDrain(c);

        // Kept moderate: the red reads as a pulse at the edges, not a wash over the
        // characters, which have to stay legible at exactly the moment you are panicking.
        if (Cave.active(c)) {
            CaveScreen.draw(p, c, L);
        } else {
        float shakeMargin = shakeMargin(c, L);
        p.save();
        if (c.shake > 0) {
            float m = shakeMargin;
            p.translate(m * (float) Math.sin(c.clock * 57f),
                    m * 0.6f * (float) Math.cos(c.clock * 71f));
        }
        // Overscan the flat backing so camera motion cannot expose an unpainted edge.
        p.fillRect(-shakeMargin, -shakeMargin, L.w + shakeMargin, L.h + shakeMargin,
                Glyph.mix(Glyph.mix(Lands.background(c), BG_HURT, hurt * 0.45f), c.survival.active?BG:BG_DEATH, gone));

        Lands.backdrop(p,c,L);

        // Two cloud layers behind the words...
        Sky.cloudBand(p, c, L, 0, Sky.CLOUD_FRONT_LAYER, hurt);

        Lands.scenery(p, c, L);
        LandBonusArt.draw(p,c,L);
        c.survival.cheer.pulse(p,c,L);
        c.survival.cheer.draw(p,c,L);

        p.save();p.translate(0,c.starter.keyOffset(L));
        dangerLine(p, c, L);
        pushHint(p, c, L);
        p.restore();
        // The boss, behind the words: it is the backdrop of its stage and they are what is about to
        // hurt you, so they win every overlap.
        for(GameCore.Particle q:c.particles)if(q.slime!=null)SlimeSpray.draw(p,q);
        RainbowCatTaunt.background(p,c,L);
        BossScreen.body(p, c, L);
        // Dying, the words are the swirl instead of standing where they were.
        if (c.dying()) {
            RoundEnd.swirl(p, c, L);
            BossVictory.draw(p, c, L);
        } else {
            LinkedPairArt.draw(p, c, L);
            for (int i = 0; i < c.enemies.size(); i++) enemy(p, c, L, c.enemies.get(i));
        }
        pushWave(p, c, L);
        pushImpacts(p, c, L);
        // Over the words: the burst is the payoff and nothing should be in front of it.
        BossScreen.burst(p, c, L);
        if(c.buddy.entryLeft<=0f) buddy(p, c, L);
        flurryBurst(p,c,L);
        flurryClears(p,c,L);
        powerup(p, c, L);
        chain(p, c, L);
        shots(p, c, L);
        particles(p, c);
        // In front: a bolt is the one thing on a boss stage that costs a life.
        BossScreen.bolts(p, c, L);
        ninjaHint(p, c, L);
        blade(p, c, L);

        // ...and the nearest one in front of them, so words pass behind it. Kept the most
        // translucent of the three: it drifts over the play area and must never hide a letter.
        Sky.cloudBand(p, c, L, Sky.CLOUD_FRONT_LAYER, GameCore.CLOUD_LAYERS, hurt);

        if(c.state==GameCore.PLAY && c.ninja())c.ninjaSlashes.draw(p,L);
        if(c.state!=GameCore.TITLE)deckShade(p,c,L,hurt,gone);
        p.save();p.translate(0,c.starter.keyOffset(L));
        if (c.state != GameCore.BONUS) keys(p, c, L);
        p.restore();
        p.restore();

        }

        c.boss.alligator.guard.draw(p,c,L);
        if(!SurvivalEnd.ownsCompanion(c) && (!Cave.active(c) || c.cave.phase!=Cave.CHOOSE)) RunCompanion.draw(p,c,L);
        c.boss.alligator.guard.drawCompanion(p,c,L);
        c.boss.cat.rocket.drawCompanion(p,c,L);
        c.survival.drawRescue(p,c,L);
        // The grown TEAM form flies in front of the home while it leaves the key deck.
        if(c.buddy.entryLeft>0f) buddy(p,c,L);

        // Water light crosses the boss, enemies, effects, companion and keys; HUD stays readable.
        Underwater.veil(p,c,L);

        // Red closing-in glow: from low health, and from a word about to land.
        Sky.vignette(p, L, ROSE, Math.max(hurt, c.warnLevel * (0.45f + 0.55f * hurtPulse)));
        // Gold rim while the slow-motion beat runs, so the drop in speed reads as deliberate
        // rather than as the game stuttering.
        if (c.slowdown > 0f) {
            Sky.vignette(p, L, GOLD, 0.22f * (c.slowdown / Blade.SLOW_TIME));
        }

        // Foreground leaves veil the world; the HUD stays above the canopy.
        MushroomForest.canopy(p,c,L);
        SlimeArrival.draw(p,c,L);

        // The title and game-over screens carry their own numbers; a second copy is clutter.
        if (c.state == GameCore.PLAY) {
            if(c.onboarding.teacher==null) {
                Sky.hudBacking(p, L, Glyph.mix(Lands.background(c), BG_HURT, hurt * 0.45f));
                Hud.hud(p, c, L);
            }
            Hud.modeBar(p, c, L);
            // Shares the mode bar's slot, and cannot collide with it: powerups are suppressed for
            // the whole of a boss stage, so exactly one of the two is ever up.
            BossScreen.bar(p, c, L);
            Hud.sliceCall(p, c, L);
            Hud.chainCall(p, c, L);
            Hud.pushCall(p, c, L);
            c.survival.drawPowers(p,c,L);
        }

        if (c.flash > 0) {
            p.fillRect(0, 0, L.w, L.h, Glyph.withAlpha(c.flashColor, (int) (c.flash * 52)));
        }

        if (c.state == GameCore.TITLE) Screens.title(p, c, L);
        else if (c.state == GameCore.OVER) {
            if(c.survival.active && c.deathProgress()>=SurvivalEnd.REVEAL)p.fillRect(0,0,L.w,L.h,BG);
            Screens.gameOver(p, c, L);
            c.survival.reward.draw(p,c,L);
            SurvivalEnd.draw(p,c,L);
        }
        else if (c.state == GameCore.BONUS) Screens.bonus(p, c, L);
        else if (c.stageBanner > 0 && !(Cave.active(c) && c.cave.phase == Cave.CHOOSE)
                && !(c.onboarding.briefing && c.onboarding.speech==TutorialSpeech.COMPANION)) Hud.stageBanner(p, c, L);
        // The boss's arrival card, over whatever the stage banner is doing: both are up at once,
        // since a boss starts as its stage begins, and the card sits lower than the banner.
        BossScreen.intro(p, c, L);

        // The run's haul: dancing on the summary once it has settled, then carrying itself to the
        // display case over the first moment of the title screen. Both over their screen rather
        // than inside it — the flight starts on one and lands on the other.
        RoundEnd.dance(p, c, L);
        RoundEnd.homeward(p, c, L);

        // The send-off, over the dissolving title screen and the field it is uncovering. Last
        // thing before play: it is the only part of the title screen that outlives the fade.
        Launch.draw(p, c, L);
        SurvivalEntrance.draw(p,c,L);

        if (c.state == GameCore.PLAY && c.perfectBanner > 0) Hud.perfectStage(p, c, L);
        // Over the title screen and its display case, under nothing: the story is modal.
        c.timeAttack.versus.draw(p,c,L);
        if (c.storyOpen()) Storybook.draw(p, c, L);
        if (c.settingsOpen) PlayerSettings.draw(p, c, L);
        if(!c.timeAttack.versus.active(c))Onboarding.draw(p, c, L);
        c.wardrobe.drawNotice(p,c,L);
        Pause.draw(p, c, L);
        p.save();p.translate(-L.w*Starter.controlsOut(c),0);
        ReleaseNotes.entry(p,c,L);
        p.restore();
        c.releaseNotes.draw(p,c,L);
        c.updatePrompt.draw(p,c,L);
        c.wardrobe.screen.draw(p,c,L);
        if(c.townReturnFade>0f) p.fillRect(0,0,L.w,L.h,
                Glyph.withAlpha(0xFFCEF0D1,(int)(255*c.townReturnFade/GameCore.TOWN_FADE)));
        c.highScoreScreen.draw(p,c,L);
        c.leaderboardNotice.draw(p,c,L);
        TitleTour.draw(p,c,L);
        Starter.draw(p,c,L);
        if (c.returnFade > 0f) {
            float cover = 1f - Math.abs(c.returnFade / GameCore.RETURN_FADE * 2f - 1f);
            cover = cover * cover * (3f - 2f * cover);
            p.fillRect(0, 0, L.w, L.h, Glyph.withAlpha(BG, (int)(255 * cover)));
        }
    }

    static void dangerLine(Painter p, GameCore c, Layout L) {
        boolean spent=c.state==GameCore.PLAY && c.pushUsed;
        float alarm = spent?0:c.warnLevel;
        int tint=spent?0xFF9693A6:ROSE;
        int bands = 5;
        for (int i = 0; i < bands; i++) {
            float t0 = L.dangerY + i * 0.010f * L.h;
            int a = (int) ((16 + 54 * alarm) * (1f - (float) i / bands));
            p.fillRect(0, t0, L.w, t0 + 0.010f * L.h, Glyph.withAlpha(tint, a));
        }
        float pulse = 0.65f + 0.35f * (float) Math.sin(c.clock * (2.2f + 6f * alarm));
        int col = Glyph.withAlpha(tint, spent?115:(int) ((110 + 145 * alarm) * pulse));
        float dash = 0.030f * L.w, gap = 0.022f * L.w;
        for (float x = L.playLeft; x < L.playRight; x += dash + gap) {
            float x2 = Math.min(x + dash, L.playRight);
            // Leave room for the title controls sitting on the line.
            if (ReleaseNotes.available(c) && !c.releaseNotes.open && x < 4f * L.unit) continue;
            if (PrivacyUi.visible(c) && x2 > L.w - 7f * L.unit) continue;
            p.line(x, L.dangerY, x2, L.dangerY, col, Math.max(1.5f, 0.004f * L.w) * (1 + alarm));
        }
    }

    // ---- enemies ------------------------------------------------------------

    static void enemy(Painter p, GameCore c, Layout L, GameCore.Enemy e) {
        if (e.spinMate != null) return; // Drawn as one connected spinning pair.
        float destroy = e.destroyed
                ? Math.min(1f, e.destroyT / GameCore.DESTROY_TIME) : 0f;
        if (e.dying) {
            // The finishing shot is still in the air: flash a ring, but keep the tiles on
            // screen so there is something for the fly-apart to act on. Timed to the flight,
            // because that is what the ring is waiting for.
            float t = Math.min(1f, e.deathT / GameCore.SHOT_TIME);
            p.strokePoly(Glyph.hex(c.enemyCentreX(e), e.y, L.enemyR * (1.1f + t * 1.6f)),
                    Glyph.withAlpha(INK, (int) (200 * (1f - t))), L.enemyR * 0.16f);
        }

        float attack = e.attacking ? Math.min(1f, e.attackT / GameCore.ATTACK_TIME) : 0f;

        // Agitation as it closes on the line, becoming a full-body lunge on attack.
        float jx = 0, jy = 0;
        float agitate = Math.max(Math.max(e.warn, attack), e.failPulse * 0.85f);
        if (agitate > 0) {
            float m = agitate * L.enemyR * (0.14f + 0.30f * attack);
            jx = m * (float) Math.sin(c.clock * 47f + e.phase);
            jy = m * 0.55f * (float) Math.cos(c.clock * 61f + e.phase);
        }

        if (attack > 0) {
            // Radiating rings telegraph the strike.
            for (int k = 0; k < 3; k++) {
                float rr = L.enemyR * (1.4f + attack * (2.2f + k * 0.9f));
                p.strokePoly(Glyph.hex(c.enemyCentreX(e) + jx, e.y + jy, rr),
                        Glyph.withAlpha(ROSE, (int) (215 * (1f - attack) / (k + 1))),
                        L.enemyR * 0.09f);
            }
        }

        boolean locked = c.target == e && destroy == 0f;
        // Entrance: eases in as the word clears the top edge.
        float enter = 0.62f + 0.38f * e.enterT;
        float swell = (1f + 0.26f * attack + 0.08f * e.warn) * enter
                * (1f - 0.30f * destroy);
        int fade = (int) ((90 + 165 * e.enterT) * (1f - destroy));
        FastEnemies.clearBurst(p,c,e,L);
        SwampEnemies.fog(p,c,e,L,0);

        boolean fogWord=e.swampKind==SwampEnemies.FOG;
        for(int depth=0;depth<(fogWord?2:1);depth++) {
            if(depth==1)SwampEnemies.fog(p,c,e,L,1);
        for (int i = 0; i < e.word.length; i++) {
            if(fogWord && (SwampEnemies.hidden(e,i)?0:1)!=depth)continue;
            int g = e.word[i];
            boolean starTile=FastEnemies.starTile(e,i);
            boolean head = (i == e.pos || e.linkWaiting) && destroy == 0f;
            boolean cleared = i < e.pos && !e.linkWaiting && destroy == 0f;
            float x = c.tileX(e, i, L) + jx;
            float y = e.y + jy;
            x+=Underwater.enemyShift(c,x,y,L);

            // Tiles removed out of order fly off along the direction they were sent.
            if (e.gone[i] && destroy == 0f) {
                float t = Math.min(1f, e.goneT[i]);
                if (t >= 1f) continue;
                float ease = t * t;
                x += e.goneDx[i] * ease * L.w * 0.55f;
                y += e.goneDy[i] * ease * L.h * 0.30f;
                float r = L.enemyR * Layout.TILE_SCALE * (1f - 0.5f * t);
                int col = Glyph.withAlpha(Skins.keyColor(p,g), (int) (200 * (1f - t)));
                p.strokePoly(starTile?FastEnemies.outline(x,y,r):Glyph.hex(x, y, r), col, r * 0.09f);
                if (c.incognito()) Kawaii.incognito(p,g,x,y,r*0.60f,col,c.incognitoMorph);
                else Kawaii.draw(p, g, x, y, r * 0.60f, col, 1f, 0.6f);
                continue;
            }

            if (destroy > 0f) {
                float ease = destroy * destroy;
                if (e.linkReleaseDir != 0f) {
                    x += LinkedPairArt.releaseTravel(e,L);
                    y += LinkedPairArt.releaseLift(e,L);
                } else if (e.radialFly) {
                    // TEAM SQUISH radiates from the actual collision, including vertically.
                    float travel = (0.10f + 1.15f * ease) * L.w * 0.60f;
                    x += e.flyDir[i] * travel;
                    y += e.flyY[i] * travel;
                } else {
                    // Ordinary clears retain their broad side split and slight decorative fan.
                    x += e.flyDir[i] * (0.10f + 1.15f * ease) * L.w * 0.60f;
                    y += e.flyY[i] * ease * L.h * 0.30f;
                }
            }

            float wobble = c.clock * 3.1f + e.phase + i * 0.7f;
            float scale = head ? Layout.HEAD_SCALE : cleared ? Layout.TILE_SCALE * 0.84f
                    : Layout.TILE_SCALE;
            float cellR = L.enemyR * scale * swell;
            if(SwampEnemies.hidden(e,i)) {
                SwampEnemies.silhouette(p,g,x,y,cellR,fade);
                continue;
            }
            float fogTint=SwampEnemies.tintAmount(e,i);
            Painter characterPainter=fogTint>0?new ColorFadePainter(p,SwampEnemies.FOG_INK,fogTint,1):p;

            // FLURRY recolours every letter on one upward-travelling rainbow wave.
            int col = c.flurry() ? rainbowAt(y, L, c.clock) : Skins.keyColor(p,g);
            // Only the tile actually struck takes the full colour strobe and pop.
            float pop = (e.link == null && e.hitIndex == i) ? e.hitPulse : 0f;
            if (pop > 0) {
                col = Glyph.mix(col, Glyph.cycle(c.clock * 7f + i * 0.17f), pop * 0.62f);
            }
            if (e.failPulse > 0) col = Glyph.mix(col, ROSE, e.failPulse * 0.75f);
            if (attack > 0) col = Glyph.mix(col, ROSE, attack * 0.35f);
            col=Glyph.mix(col,SwampEnemies.FOG_INK,fogTint);
            col=Underwater.enemyColor(c,col,y,L);

            // Cleared letters stay put — the word only leaves once it is fully typed — but
            // recede so the remaining letters are what the eye lands on.
            int fillA = cleared ? 26 : head ? 52 : 30;
            int edgeA = cleared ? 58 : head ? 165 : 88;
            float bondFlex = e.link == null ? 0f : e.linkFlex;
            edgeA += (int)(65f*bondFlex);

            FastEnemies.trail(p,c,e,L,x,y,cellR,col,fade);

            // Stacked tiles sit on a pile of offset copies, one per press still owed, so the
            // depth is legible before you even count the pips.
            int left = c.pressesLeft(e, i);
            for (int k = left - 1; k >= 1; k--) {
                float off = cellR * 0.15f * k;
                p.fillPoly(Glyph.hex(x + off, y - off, cellR),
                        Glyph.withAlpha(col, (26 - k * 4) * fade / 255));
                p.strokePoly(Glyph.hex(x + off, y - off, cellR),
                        Glyph.withAlpha(col, (95 - k * 18) * fade / 255), cellR * 0.055f);
            }

            if(starTile && !e.fastSingle && !e.destroyed && !e.dying)
                FastEnemies.glow(p,x,y,cellR,col,fade,.85f+.15f*(float)Math.sin(c.clock*5+e.phase));
            if(starTile)FastEnemies.body(p,x,y,cellR,col,fade,cleared);
            else {
                p.fillPoly(Glyph.hex(x, y, cellR), Glyph.withAlpha(col, fillA * fade / 255));
                p.strokePoly(Glyph.hex(x, y, cellR), Glyph.withAlpha(col, edgeA * fade / 255),
                        cellR * (0.075f+0.045f*bondFlex));
            }

            if(!starTile)Underwater.tileLight(p,c,L,x,y,cellR,fade);

            float charR = cellR * 0.60f * (1f + 0.045f * (float) Math.sin(wobble))
                    * (1f + 0.34f * pop);
            float squash = 1f + 0.16f * pop - 0.05f * (float) Math.sin(wobble);
            int charCol = cleared ? Glyph.withAlpha(Glyph.mix(col, INK_DIM, 0.42f), 180) : col;
            if (c.incognito()) {
                Kawaii.incognito(characterPainter,g,x,y,charR,charCol,c.incognitoMorph);
            } else if (e.link != null && (e.linkWaiting || e.link.linkWaiting || e.linkStrain > 0f)) {
                Kawaii.determined(characterPainter, g, x, y, charR, charCol, squash);
            } else {
                Kawaii.draw(characterPainter, g, x, y, charR, charCol, squash,
                        cleared ? 1f : head ? 0.4f : 0.1f);
            }

            // Exact count of presses still owed, so a 3-stack is never mistaken for a 4.
            if (left > 1) {
                float pr = cellR * 0.085f, gap = cellR * 0.255f;
                float py = y + cellR * 0.60f;
                float px = x - gap * (left - 1) / 2f;
                for (int k = 0; k < left; k++) {
                    p.fillCircle(px + k * gap, py, pr * 1.7f, Glyph.withAlpha(0xFF000000, 90));
                    p.fillCircle(px + k * gap, py, pr, Glyph.withAlpha(INK, 240));
                }
            }

            if(head)SwampEnemies.burst(p,e,cellR,fade);
            if (head && locked) {
                // Thicker white outline plus a caret, drawn at the smoothed position so the
                // indicator slides between letters instead of teleporting.
                float ix = c.caretXFor(e, L) + jx;
                ix+=Underwater.enemyShift(c,ix,y,L);
                float pulse = 0.6f + 0.4f * (float) Math.sin(c.clock * 7f);
                p.strokePoly(starTile?FastEnemies.outline(ix,y,cellR):Glyph.hex(ix, y, cellR), Glyph.withAlpha(INK, (int) (215 * pulse)),
                        cellR * 0.13f);
                caret(p, ix, y, cellR, Glyph.withAlpha(INK, 225));
            }
        }
        }
        SwampEnemies.fog(p,c,e,L,2);
    }

    /**
     * The push-back affordance: an upward chevron band in the strip between the danger line and
     * the key deck. Gold arrows pulse when ready and threatened; the spent band is grey with no arrows.
     */
    static void pushHint(Painter p, GameCore c, Layout L) {
        // Lit for the panic swipe, and for a boss shove, because they are the same gesture in the
        // same place — GameCore.swipeUp decides which one it is, so the affordance must not claim
        // there is nothing to swipe at just because the reason has changed.
        boolean spent=c.state==GameCore.PLAY && c.pushUsed;
        if (!spent && !c.pushReady()) return;
        float pulse = spent?.5f:0.5f + 0.5f * (float) Math.sin(c.clock * 6.5f);
        float top = L.dangerY, bot = L.deckTop, h = bot - top;
        int a = spent?80:(int) (80 + 100 * pulse),tint=spent?0xFF9693A6:GOLD;
        p.fillRect(L.playLeft, top, L.playRight, bot, Glyph.withAlpha(tint, a / 5));
        if (spent) return;

        // Chevrons marching up with the pulse. Three a side and larger than they were, spread
        // across the middle the SWIPE UP label used to own: with the words gone these are the whole
        // affordance, and two small ones per corner were not enough to be one.
        float rise = h * (0.26f + 0.30f * pulse);
        for (int side = -1; side <= 1; side += 2) {
            for (int k = 0; k < 3; k++) {
                float cx = L.w / 2f + side * (L.playRight - L.playLeft) * (0.09f + 0.13f * k);
                float y = bot - rise;
                p.polyline(new float[] {cx - h * 0.38f, y + h * 0.32f, cx, y,
                        cx + h * 0.38f, y + h * 0.32f}, Glyph.withAlpha(tint, a), h * 0.13f);
            }
        }

    }

    /** The push-back landing: bands sweeping up off the line, fading as they climb. */
    static void pushWave(Painter p, GameCore c, Layout L) {
        if (c.pushT <= 0f) return;
        float t = 1f - c.pushT / GameCore.PUSH_TIME;
        float half = (L.playRight - L.playLeft) / 2f;
        for (int k = 0; k < 3; k++) {
            // Staggered, so it reads as a wave rather than one thick bar.
            float own = t - k * 0.13f;
            if (own <= 0f) continue;
            float y = L.dangerY - own * (L.dangerY - L.playTop) * 1.05f;
            int a = (int) (200 * (1f - own) * (1f - own));
            p.fillPoly(pill(L.w / 2f, y, half * (0.72f + 0.28f * own), L.unit * 0.15f, 8),
                    Glyph.withAlpha(GOLD, a));
        }
    }

    /** Expanding rings and rays mark a word-on-word desperation collision. */
    static void pushImpacts(Painter p, GameCore c, Layout L) {
        for (int i = 0; i < c.pushImpacts.size(); i++) {
            GameCore.PushImpact hit = c.pushImpacts.get(i);
            float t = 1f - hit.life / 0.62f;
            float fade = (1f - t) * (1f - t);
            for (int k = 0; k < 3; k++) {
                float own = Math.max(0f, t - k * 0.09f);
                float r = L.enemyR * (0.7f + own * (3.6f + k * 0.7f));
                int col = Glyph.withAlpha(k == 0 ? 0xFFFFFFFF : hit.color,
                        (int) (230f * fade / (k + 1)));
                p.strokePoly(Glyph.hex(hit.x, hit.y, r), col,
                        L.enemyR * (0.18f - k * 0.025f));
            }
            float ray = L.enemyR * (1.1f + t * 4.2f);
            int rayColor = Glyph.withAlpha(0xFFFFFFFF, (int) (210f * fade));
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4.0;
                float x0 = hit.x + (float) Math.cos(a) * ray * 0.45f;
                float y0 = hit.y + (float) Math.sin(a) * ray * 0.45f;
                float x1 = hit.x + (float) Math.cos(a) * ray;
                float y1 = hit.y + (float) Math.sin(a) * ray;
                p.line(x0, y0, x1, y1, rayColor, L.enemyR * 0.12f);
            }
        }
    }

    /**
     * The TEAM SQUISH squishy: one of the collection in a glowing bubble, drawn with exactly the
     * graphic the display case and the interlude use, so it is recognisably the one you won.
     *
     * The bubble brightens and the whole thing grows with every word taken, which is the only
     * running score the mode shows.
     */
    static void buddy(Painter p, GameCore c, Layout L) {
        if (c.buddy.out()) return;
        Buddy b = c.buddy;
        float r = b.radius(L);
        float glow = b.glow();
        int tint = Collect.BODY[b.who];

        if(b.burstLeft>0f) {
            float u=1f-b.burstLeft/Buddy.BURST_TIME;
            for(int i=0;i<12;i++) {
                float angle=i*6.283185f/12f+b.who*.37f;
                float reach=L.enemyR*(1.5f+4f*u);
                p.fillPoly(star(b.burstX+reach*(float)Math.cos(angle),
                        b.burstY+reach*(float)Math.sin(angle),L.enemyR*.42f*(1f-u),
                        L.enemyR*.18f*(1f-u),4,angle),Glyph.withAlpha(tint,(int)(230*(1f-u))));
            }
        }

        // A charge leaves a streak behind it, so a fast one is legible as a direction.
        if (b.chase != null && b.entryLeft == 0f) {
            float sp = (float) Math.sqrt(b.vx * b.vx + b.vy * b.vy);
            if (sp > 1f) {
                float back = r * 2.4f;
                p.line(b.x - b.vx / sp * back, b.y - b.vy / sp * back, b.x, b.y,
                        Glyph.withAlpha(tint, 90), r * 0.5f);
            }
        }

        // The bubble: layered halos, brightest at the skin, plus a rotating ring of spikes that
        // spins up as it grows. Mixed toward white rather than left as the body colour, or it
        // reads as a purple object against the frenzy sky instead of as something lit.
        int lit = Glyph.mix(tint, 0xFFFFFFFF, 0.30f + 0.45f * glow);
        int spikes = 6 + b.squishes / 2;
        p.fillPoly(star(b.x, b.y, r * (1.34f + 0.26f * glow), r * 0.94f,
                Math.min(14, spikes), c.clock * (1.1f + 2.2f * glow)),
                Glyph.withAlpha(lit, (int) (55 + 110 * glow)));
        for (int k = 4; k >= 1; k--) {
            p.fillCircle(b.x, b.y, r * (1f + 0.17f * k),
                    Glyph.withAlpha(lit, (int) ((26 + 52 * glow) / k)));
        }
        p.fillCircle(b.x, b.y, r, Glyph.withAlpha(lit, (int) (60 + 90 * glow)));
        p.strokeCircle(b.x, b.y, r, Glyph.withAlpha(INK, (int) (170 + 85 * glow)), r * 0.075f);
        // A darker core behind the squishy. Without it a pale collectible sits on a pale
        // bubble and vanishes into it, whichever one of the thirty turns up.
        p.fillCircle(b.x, b.y, r * 0.82f, Glyph.withAlpha(BG, 130));
        // A highlight on the skin, so it reads as a bubble rather than as a flat disc.
        p.fillEllipse(b.x - r * 0.36f, b.y - r * 0.40f, r * 0.26f, r * 0.16f,
                Glyph.withAlpha(0xFFFFFFFF, (int) (90 + 90 * glow)));

        if(!c.onboarding.companionAway(c))Trinket.draw(p, b.who, b.x, b.y, r * 0.74f, c.clock, true, 1f);
    }

    /**
     * The drifting powerup: a single letter with a rotating rainbow halo, labelled with the
     * mode it carries so you know what you are chasing before you commit a press to it.
     */
    static void powerup(Painter p, GameCore c, Layout L) {
        powerup(p, c, L, c.power, 1f);
    }

    private static void flurryBurst(Painter p,GameCore c,Layout L) {
        float t=c.flurryBurstProgress();
        if(t<0f) return;
        float width=L.enemyR*0.24f;
        float dx=Math.max(c.powerBurstX,L.w-c.powerBurstX);
        float dy=Math.max(c.powerBurstY,L.h-c.powerBurstY);
        float reach=(float)Math.hypot(dx,dy)+width*7f;
        float radius=width*7f+reach*t;
        float fade=Math.min(1f,t/0.06f)*(1f-t)*(1f-t);
        rainbowRing(p,c.powerBurstX,c.powerBurstY,radius,width,fade);
    }

    private static final int[] FLURRY_RAINBOW={0xFFFF707C,0xFFFFA75E,0xFFFFE477,0xFF8FE39A,
            0xFF79DDEB,0xFF8D9FF3,0xFFC58DEA};

    static void rainbowRing(Painter p,float x,float y,float radius,float width,float fade) {
        for(int band=0;band<FLURRY_RAINBOW.length;band++)
            p.strokeCircle(x,y,radius-band*width,
                    Glyph.withAlpha(FLURRY_RAINBOW[band],(int)(135*fade)),width);
    }

    static void flurryClears(Painter p,GameCore c,Layout L) {
        if(c.state!=GameCore.PLAY || c.dying())return;
        float width=Math.min(L.enemyR*.10f,L.w/120f)*Fx.CLEAR_INTENSITY;
        // Include the outer stroke edge in the full-screen diameter limit.
        float limit=L.w*.5f-width*.5f;
        for(GameCore.Enemy e:c.enemies) {
            if(!e.destroyed || !e.flurryClear)continue;
            float t=e.destroyT/GameCore.DESTROY_TIME;
            if(t<0f || t>=1f)continue;
            float radius=width*7f+(limit-width*7f)*t;
            float fade=Math.min(1f,t/.08f)*(1f-t)*(1f-t);
            rainbowRing(p,e.clearX,e.clearY,radius,width,fade);
        }
    }

    static void powerup(Painter p, GameCore c, Layout L, Power w, float fade) {
        if (w == null) return;
        float r = L.enemyR * 1.25f;
        float bob = (float) Math.sin(w.t * 3.2f) * L.enemyR * 0.22f;
        float y = w.y + bob;
        int hue = Glyph.cycle(c.clock * 0.7f);

        if (w.mystery && w.hit && w.hitT >= Power.SELECT_TIME) {
            float t = Math.min(1f, (w.hitT-Power.SELECT_TIME)/Power.REVEAL_TIME);
            boolean debuff = w.effect >= Power.COUNT;
            int glow = debuff ? 0xFF7761B8 : 0xFFFFE7A0;
            float endFade = fade * Math.min(1f, (1f-t)/0.15f);
            // Warm light opens outward; a debuff draws violet wisps back into the icon.
            for (int k=0;k<3;k++) {
                float travel = Math.max(0f, Math.min(1f, (t-k*0.12f)/0.64f));
                float radius = r*(0.95f+2.2f*(debuff ? 1f-travel : travel));
                float alpha = (float)Math.sin(Math.PI*travel);
                p.strokeCircle(w.x,y,radius,fadeBy(Glyph.withAlpha(glow,(int)(150*alpha)),endFade),r*0.09f);
                for(int ray=0;ray<8;ray++) {
                    float angle=ray*(float)Math.PI/4f+k*0.16f;
                    float x=w.x+(float)Math.cos(angle)*radius;
                    float yy=y+(float)Math.sin(angle)*radius;
                    p.fillCircle(x,yy,r*0.07f,fadeBy(Glyph.withAlpha(glow,(int)(220*alpha)),endFade));
                }
            }
            float settle = (float)Math.sin(Math.PI*Math.min(1f,t/0.45f));
            float iconR = r*(1.12f+(debuff ? -0.08f : 0.16f)*settle);
            for(int k=5;k>=1;k--) p.fillCircle(w.x,y,iconR*(1f+k*0.12f),
                    fadeBy(Glyph.withAlpha(glow,18),endFade));
            p.fillPoly(Glyph.hex(w.x,y,iconR),fadeBy(debuff ? 0xFFE0D8F0 : 0xFFFFF2CE,endFade));
            p.strokePoly(Glyph.hex(w.x,y,iconR),fadeBy(glow,endFade),r*0.08f);
            powerIcon(p,w.effect,w.x,y,iconR*0.72f,glow,endFade,iconR);
            return;
        }

        if (w.hit && !w.mystery) {
            // Caught: the halo blows outward and fades.
            float t = Math.min(1f, w.hitT / Power.POP_TIME);
            for (int k = 3; k >= 1; k--) {
                p.strokePoly(star(w.x, y, r * (1f + t * (2f + k)), r * 0.45f, 8, c.clock),
                        fadeBy(Glyph.withAlpha(hue, (int) (200 * (1f - t) / k)), fade), r * 0.10f);
            }
            return;
        }

        // Halo: layered stars turning slowly, brightest at the core.
        powerHalo(p,w.x,y,r,c.clock,hue,fade);
        float pulse = 0.85f + 0.15f * (float) Math.sin(w.t * 6f);
        p.fillPoly(Glyph.hex(w.x, y, r * pulse), fadeBy(Glyph.withAlpha(hue, 90), fade));
        p.strokePoly(Glyph.hex(w.x, y, r * pulse), fadeBy(Glyph.withAlpha(INK, 235), fade), r * 0.10f);
        float iconPulse = w.mystery && w.hit ? 0.85f+0.15f*(float)Math.cos(w.hitT*24f) : 1f;
        powerIcon(p, w.shownEffect(), w.x, y, r * 0.72f*iconPulse, hue, fade,r*pulse);

        // The name is far wider than the letter it labels, and the letter drifts on from beyond one
        // edge and off past the other — so it is faded in only once the whole name is inside the
        // play area. A name sliced in half by the screen edge reads as a fault, and it is what the
        // harness reports as DOES NOT FIT. The half-width is estimated from the harness font, which
        // is wider than Quicksand, so on the device it appears a shade later than it needs to.
        if (w.mystery) return;
        float size = type(L.unit * 0.56f);
        float half = size * 0.36f * w.name().length();
        float inside = Math.min(w.x - half - L.playLeft, L.playRight - half - w.x);
        if (inside > 0f) {
            int a = (int) (240 * Math.min(1f, inside / (L.unit * 1.5f)));
            p.text(w.name(), w.x, y - r * 1.7f, size, fadeBy(Glyph.withAlpha(INK, a), fade),
                    Painter.CENTER, true);
        }
    }

    /** The in-game pickup treatment, compacted for places that list the available powers. */
    static void summaryPowerIcon(Painter p,int effect,float x,float y,float r,float clock) {
        summaryPowerIcon(p,effect,x,y,r,clock,.85f+.15f*(float)Math.sin(clock*6f+effect*1.8f));
    }

    static void summaryPowerIcon(Painter p,int effect,float x,float y,float r,float clock,float pulse) {
        int hue=Glyph.cycle(clock*.7f+effect*.16f);
        powerHalo(p,x,y,r,clock+effect*.7f,hue,1f);
        p.fillPoly(Glyph.hex(x,y,r*pulse),Glyph.withAlpha(hue,90));
        p.strokePoly(Glyph.hex(x,y,r*pulse),Glyph.withAlpha(INK,235),r*.10f);
        powerIcon(p,effect,x,y,r*.72f*pulse,hue,1f,r*pulse);
    }

    /** Distinct, letter-free marks for the three player-facing powerups. */
    private static void powerIcon(Painter p, int effect, float x, float y, float r, int hue, float fade,float hexR) {
        int ink = fadeBy(Glyph.withAlpha(INK, 245), fade);
        if (effect == Power.FLURRY) {
            p.fillPoly(star(x, y, r * 0.78f, r * 0.30f, 6, 0f), ink);
            p.fillPoly(star(x - r * 0.62f, y + r * 0.45f, r * 0.28f, r * 0.11f, 5, 0.3f),
                    fadeBy(Glyph.withAlpha(0xFFFFFFFF, 230), fade));
            p.fillPoly(star(x + r * 0.66f, y - r * 0.42f, r * 0.24f, r * 0.09f, 5, -0.2f),
                    fadeBy(Glyph.withAlpha(0xFFFFFFFF, 230), fade));
        } else if (effect == Power.INCOGNITO) {
            // A little spy hat and eye mask: identity hidden, color still visible.
            p.fillPoly(new float[]{x-r*0.55f,y-r*0.16f,x-r*0.32f,y-r*0.75f,
                    x+r*0.32f,y-r*0.75f,x+r*0.55f,y-r*0.16f},ink);
            p.line(x-r*0.78f,y-r*0.13f,x+r*0.78f,y-r*0.13f,ink,r*0.16f);
            p.fillEllipse(x-r*0.32f,y+r*0.28f,r*0.37f,r*0.24f,ink);
            p.fillEllipse(x+r*0.32f,y+r*0.28f,r*0.37f,r*0.24f,ink);
            p.line(x-r*0.2f,y+r*0.2f,x+r*0.2f,y+r*0.2f,ink,r*0.12f);
            for (int side=-1;side<=1;side+=2) p.fillEllipse(x+side*r*0.32f,y+r*0.27f,r*0.15f,r*0.09f,fadeBy(hue,fade));
        } else if (effect == Power.MONOCHROME) {
            // A split light/dark hexagon with three grayscale swatches.
            float[] hex = Glyph.hex(x,y,r*0.75f);
            p.fillPoly(hex,fadeBy(0xFFE5E5E5,fade));
            p.fillPoly(new float[]{x,y-r*0.65f,x+r*0.375f,y-r*0.65f,
                    x+r*0.75f,y,x+r*0.375f,y+r*0.65f,x,y+r*0.65f},fadeBy(0xFF555555,fade));
            p.strokePoly(hex,ink,r*0.07f);
            for(int i=0;i<3;i++) p.fillCircle(x+(i-1)*r*0.38f,y+r*0.90f,r*0.11f,
                    fadeBy(i==0?0xFFF1F1F1:i==1?0xFFAAAAAA:0xFF555555,fade));
        } else if (effect == Power.NINJA) {
            ninjaPowerIcon(p,x,y,Math.min(r*1.08f,hexR*.78f),hexR,fade);
        } else {
            p.fillCircle(x - r * 0.34f, y, r * 0.48f, ink);
            p.fillCircle(x + r * 0.34f, y, r * 0.48f, fadeBy(Glyph.withAlpha(0xFFFFFFFF, 235), fade));
            p.fillCircle(x - r * 0.45f, y - r * 0.06f, r * 0.07f, fadeBy(hue, fade));
            p.fillCircle(x + r * 0.23f, y - r * 0.06f, r * 0.07f, fadeBy(hue, fade));
            p.strokePoly(star(x, y + r * 0.62f, r * 0.22f, r * 0.10f, 5, 0f), ink, r * 0.08f);
        }
    }

    /** Center the round hood; only the loose ties may extend into the hexagon edge. */
    static void ninjaPowerIcon(Painter p,float x,float y,float r,float hexR,float fade) {
        int ink=fadeBy(Glyph.withAlpha(INK,245),fade);
        ninjaTie(p,pill(x+r*.91f,y-r*.42f,r*.14f,r*.14f,12),x,y,hexR,ink);
        ninjaTie(p,new float[]{x+r*.93f,y-r*.48f,x+r*1.38f,y-r*.76f,
                x+r*1.20f,y-r*.38f},x,y,hexR,ink);
        ninjaTie(p,new float[]{x+r*.94f,y-r*.39f,x+r*1.39f,y-r*.12f,
                x+r*1.12f,y-r*.10f},x,y,hexR,ink);
        p.fillContours(new float[][]{pill(x,y,r,r,24),
                pill(x,y-r*.12f,r*.65f,r*.24f,16)},ink);
        for(int side=-1;side<=1;side+=2)
            p.fillEllipse(x+side*r*.28f,y-r*.12f,r*.07f,r*.13f,ink);
    }

    /** Clip the tie geometry so every Painter shares the same hexagonal crop. */
    private static void ninjaTie(Painter p,float[] pts,float x,float y,float r,int ink) {
        float[] hex=Glyph.hex(x,y,r);
        for(int edge=0;edge<6 && pts.length>=6;edge++) {
            int next=(edge+1)%6;
            float ax=hex[edge*2],ay=hex[edge*2+1];
            float dx=hex[next*2]-ax,dy=hex[next*2+1]-ay;
            float[] out=new float[pts.length+4];int count=0;
            int prev=pts.length-2;
            for(int i=0;i<pts.length;i+=2) {
                float from=dx*(pts[prev+1]-ay)-dy*(pts[prev]-ax);
                float to=dx*(pts[i+1]-ay)-dy*(pts[i]-ax);
                if((from>=0)!=(to>=0)) {
                    float t=from/(from-to);
                    out[count++]=pts[prev]+(pts[i]-pts[prev])*t;
                    out[count++]=pts[prev+1]+(pts[i+1]-pts[prev+1])*t;
                }
                if(to>=0) {out[count++]=pts[i];out[count++]=pts[i+1];}
                prev=i;
            }
            pts=java.util.Arrays.copyOf(out,count);
        }
        if(pts.length>=6)p.fillPoly(pts,ink);
    }

    /**
     * Instructional finger for NINJA, shown until the player first touches. A hand outline
     * tracing the same arc the sparkle trail follows, so the hint demonstrates the gesture
     * rather than describing it — and the gesture is a swipe through the letters, not a grab
     * of one, which is why the trail matters more than the hand.
     */
    static void ninjaHint(Painter p, GameCore c, Layout L) {
        if (c.onboarding.briefing || !c.showNinjaHint()) return;
        touchHint(p, c.demoX, c.demoY, L.enemyR * 1.05f, 1.10f, 1f, c.clock);
    }

    /** Reference hand with a raised index finger; x/y is always the contact point. */
    static void touchHint(Painter p, float x, float y, float r, float angle, float fade,
            float clock) {
        if (fade <= 0f || r <= 0f) return;
        int outline = fadeBy(0xFF171451, fade);
        int skin = fadeBy(0xFFFFCCB4, fade);
        float pulse = 1f + 0.06f * (float) Math.sin(clock * 5f);
        // Open rings leave the palm clear; the bright outer edge keeps navy visible on the sky.
        for (int i = 0; i < 2; i++) {
            float radius = r * (0.46f + i * 0.30f) * pulse;
            float start = angle * 180f / (float) Math.PI + 60f;
            p.arc(x, y, radius, radius, start, 240f, fadeBy(INK, fade), r * 0.15f);
            p.arc(x, y, radius, radius, start, 240f, outline, r * 0.09f);
        }
        float[] hand = touchTransform(TOUCH_HAND, x, y, r, angle);
        p.fillPoly(hand, skin);
        p.strokePoly(hand, fadeBy(INK, fade), r * 0.19f);
        p.strokePoly(hand, outline, r * 0.12f);
        // Short creases distinguish the three folded fingers at small phone sizes.
        for (int i = 0; i < 3; i++) {
            float xx = 0.18f + i * 0.35f;
            p.polyline(touchTransform(new float[] {xx, 0.87f + i * 0.03f,
                    xx, 1.17f}, x, y, r, angle), outline, r * 0.09f);
        }
        p.polyline(touchTransform(new float[] {-0.07f, 0.19f, -0.07f, 0.70f},
                x, y, r, angle), fadeBy(0xFFFFE9DC, fade), r * 0.065f);
    }

    private static float[] touchTransform(float[] points, float x, float y, float r, float angle) {
        float co = (float) Math.cos(angle), si = (float) Math.sin(angle);
        float[] out = new float[points.length];
        for (int i = 0; i < points.length; i += 2) {
            out[i] = x + r * (points[i] * si + points[i + 1] * co);
            out[i + 1] = y + r * (-points[i] * co + points[i + 1] * si);
        }
        return out;
    }

    private static final float[] TOUCH_HAND = touchHand();

    /** Sample cubic edges once; the same silhouette serves the phone and preview renderer. */
    private static float[] touchHand() {
        float[] curves = {
            -0.18f,-0.08f, 0.18f,-0.08f, 0.18f,0.16f,
            0.18f,0.4f, 0.18f,0.6f, 0.18f,0.85f,
            0.18f,0.64f, 0.53f,0.64f, 0.53f,0.86f,
            0.53f,0.69f, 0.88f,0.70f, 0.88f,0.91f,
            0.88f,0.78f, 1.23f,0.79f, 1.23f,1.0f,
            1.23f,1.16f, 1.23f,1.32f, 1.23f,1.48f,
            1.23f,1.90f, 0.95f,2.0f, 0.95f,2.23f,
            0.95f,2.29f, 0.95f,2.34f, 0.95f,2.40f,
            0.95f,2.50f, 0.85f,2.52f, 0.78f,2.52f,
            0.57f,2.52f, 0.36f,2.52f, 0.15f,2.52f,
            0.04f,2.52f, 0f,2.46f, 0f,2.36f,
            0f,2.29f, 0f,2.22f, 0f,2.16f,
            0f,2.01f, -0.50f,1.91f, -0.68f,1.62f,
            -0.79f,1.48f, -0.90f,1.34f, -1.0f,1.20f,
            -1.18f,0.96f, -0.90f,0.82f, -0.74f,1.0f,
            -0.55f,1.19f, -0.37f,1.37f, -0.18f,1.56f,
            -0.18f,1.1f, -0.18f,0.6f, -0.18f,0.16f
        };
        int steps = 6;
        float[] out = new float[(curves.length / 6 * steps + 1) * 2];
        float x = -0.18f, y = 0.16f;
        out[0] = x; out[1] = y;
        int at = 2;
        for (int i = 0; i < curves.length; i += 6) {
            for (int k = 1; k <= steps; k++) {
                float t = k / (float) steps, u = 1f - t;
                out[at++] = u*u*u*x + 3f*u*u*t*curves[i] + 3f*u*t*t*curves[i+2] + t*t*t*curves[i+4];
                out[at++] = u*u*u*y + 3f*u*u*t*curves[i+1] + 3f*u*t*t*curves[i+3] + t*t*t*curves[i+5];
            }
            x = curves[i + 4]; y = curves[i + 5];
        }
        return out;
    }

    /**
     * The blade, while a stroke is in progress: a bright streak along the last stretch of the
     * stroke and a hot tip at the finger. The sparkle ribbon behind it does the length of the
     * trail; this is the edge, and it is what makes the swipe read as a cut rather than as a
     * finger with glitter on it.
     *
     * A stroke that has ended — lifted, or stopped moving for the dwell — leaves the edge behind
     * for a moment, dying away where it stopped. That is the whole visible answer to "why did my
     * combo reset": the blade goes out under the finger, so the next move plainly starts a new
     * swipe rather than the readout mysteriously counting from one again.
     */
    static void blade(Painter p, GameCore c, Layout L) {
        if (!c.ninja()) return;
        float fade = c.fingerDown ? 1f : c.strokeFade / Blade.STROKE_FADE;
        if (fade <= 0f) return;
        blade(p,c.bladeFromX,c.bladeFromY,c.fingerX,c.fingerY,L.enemyR,c.strokeKills,c.clock,fade);
    }

    static void blade(Painter p,float fromX,float fromY,float x,float y,float size,int cuts,float clock,float fade) {
        float r = size * Blade.BLADE*(1f+.65f*NinjaSlashes.strength(cuts));
        int hue = Glyph.cycle(clock * 1.6f);

        // Three passes, widest and faintest first, so the edge has a glow around it.
        for (int k = 3; k >= 1; k--) {
            p.line(fromX, fromY, x, y,
                    fadeBy(Glyph.withAlpha(k == 1 ? INK : hue, k == 1 ? 235 : 70 / k), fade),
                    r * (k == 1 ? 0.20f : 0.34f * k));
        }
        p.fillCircle(x, y, r * 0.60f, fadeBy(Glyph.withAlpha(hue, 110), fade));
        p.fillCircle(x, y, r * 0.26f, fadeBy(Glyph.withAlpha(INK, 250), fade));
    }

    /**
     * The MULTI chain: a jagged bolt from each hop to the next, revealed in order, with a flare
     * at every point it struck.
     *
     * Jagged rather than straight, and drawn from stored positions rather than from the tiles —
     * the tiles are already gone by the time this runs, which is the whole reason the positions
     * are kept. The kinks are hashed off the hop index so they hold still instead of crawling.
     */
    static void chain(Painter p, GameCore c, Layout L) {
        if (c.chainT <= 0f || c.chainLen < 1) return;
        // Full strength while it is being revealed, then out over the tail.
        float fade = Math.min(1f, c.chainT / (GameCore.CHAIN_TIME * (1f - GameCore.CHAIN_REVEAL)));
        int col = Skins.keyColor(p,c.chainGlyph);
        float w = L.enemyR * 0.16f;

        for (int i = 1; i < c.chainShown; i++) {
            float ax = c.chainX[i - 1], ay = c.chainY[i - 1];
            float bx = c.chainX[i], by = c.chainY[i];
            // Three kinks, offset perpendicular to the link by a fixed fraction of its length.
            float dx = bx - ax, dy = by - ay;
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            if (len < 1f) continue;
            float nx = -dy / len, ny = dx / len;
            float[] bolt = new float[5 * 2];
            for (int k = 0; k < 5; k++) {
                float t = k / 4f;
                float off = (k == 0 || k == 4) ? 0f
                        : (hash(i * 71 + k) - 0.5f) * len * 0.22f;
                bolt[k * 2] = ax + dx * t + nx * off;
                bolt[k * 2 + 1] = ay + dy * t + ny * off;
            }
            p.polyline(bolt, fadeBy(Glyph.withAlpha(col, 90), fade), w * 2.2f);
            p.polyline(bolt, fadeBy(Glyph.withAlpha(INK, 235), fade), w);
        }

        for (int i = 0; i < c.chainShown; i++) {
            // Newest hop flares brightest, so the eye follows the head of the chain.
            float age = c.chainShown <= 1 ? 1f : (float) i / (c.chainShown - 1);
            float r = L.enemyR * (0.34f + 0.30f * age);
            p.fillPoly(star(c.chainX[i], c.chainY[i], r, r * 0.42f, 6, c.clock * 1.4f + i),
                    fadeBy(Glyph.withAlpha(col, 150), fade));
            p.fillCircle(c.chainX[i], c.chainY[i], r * 0.36f,
                    fadeBy(Glyph.withAlpha(INK, 240), fade));
        }
    }

    static void shots(Painter p, GameCore c, Layout L) {
        for (int i = 0; i < c.shots.size(); i++) {
            GameCore.Shot s = c.shots.get(i);
            if (s.shieldBounce) {
                float hit = 0.46f;
                if (s.t <= hit) bullet(p, c, L, s.sx, s.sy, s.tx, s.ty, s.t / hit, s.glyph, 1f);
                else bullet(p, c, L, s.tx, s.ty, s.sx, s.sy,
                        (s.t - hit) / (1f - hit), s.glyph, 1f - (s.t - hit) * 0.55f);
            } else {
                bullet(p, c, L, s.sx, s.sy, s.tx, s.ty, s.t, s.glyph, 1f);
            }
        }
    }

    /**
     * One bullet in flight, from the key it was fired from to the tile it is going to hit.
     *
     * Its own method because the title screen's demo fires the same bullet at the word it is
     * pretending to type, and a second shot-drawer would be the thing that eventually disagreed
     * with this one — the same reason the demo hands its word to {@link #enemy}.
     *
     * @param t    0..1 along the flight
     * @param fade multiplies every alpha, so the demo's shots leave with the title screen
     */
    static void bullet(Painter p, GameCore c, Layout L, float sx, float sy, float tx, float ty,
            float t, int glyph, float fade) {
        if (t > 1f) t = 1f;
        float x = sx + (tx - sx) * t;
        float y = sy + (ty - sy) * t;
        float t0 = Math.max(0f, t - 0.30f);
        float x0 = sx + (tx - sx) * t0;
        float y0 = sy + (ty - sy) * t0;
        int col = Glyph.cycle(c.clock * 8f + glyph * 0.15f);
        p.line(x0, y0, x, y, Glyph.withAlpha(col, (int) (130 * fade)), L.enemyR * 0.26f);
        p.fillCircle(x, y, L.enemyR * 0.46f, Glyph.withAlpha(col, (int) (80 * fade)));
        p.fillCircle(x, y, L.enemyR * 0.21f, Glyph.withAlpha(INK, (int) (245 * fade)));
    }

    static void particles(Painter p, GameCore c) {
        particles(p,c.particles);
    }

    static void particles(Painter p,java.util.List<GameCore.Particle> particles) {
        for (int i = 0; i < particles.size(); i++) {
            GameCore.Particle q = particles.get(i);
            if(q.slime!=null || q.slimeRipple)continue;
            float k = q.life / q.max;
            if(q.rainbowStar) {
                FastEnemies.rainbowBurst(p,q.x,q.y,q.size,q.x+q.y,1-k);
                continue;
            }
            p.fillCircle(q.x, q.y, q.size * (0.4f + k * 0.6f),
                    Glyph.withAlpha(q.color, (int) (235 * k)));
        }
    }

    // ---- key deck -----------------------------------------------------------

    static void keyPlate(Painter p,float cx,float cy,float r,int col,float press,float appear,boolean disabled) {
        if (press > 0.02f) {
            // Ripple outward as the press decays.
            p.strokePoly(Glyph.hex(cx, cy, r * (1.05f + 0.42f * (1f - press))),
                    Glyph.withAlpha(col, (int) (210 * press)), r * 0.07f);
        }
        float[] shape=Glyph.hex(cx,cy,r);
        p.fillPoly(shape, Glyph.withAlpha(col, (int) ((disabled ? 18 : 36 + 150 * press) * appear)));
        p.strokePoly(shape, Glyph.withAlpha(col, (int) ((190 + 65 * press) * appear)), r * 0.085f);
    }

    static void keyFriend(Painter p,int g,float cx,float cy,float r,int col,float press) {
        Kawaii.draw(p, g, cx, cy, r * 0.60f * (1f + 0.12f * press), col,
                1f + 0.20f * press, 0.25f + 0.6f * press);
    }

    static void keys(Painter p, GameCore c, Layout L) {
        if(c.state==GameCore.TITLE)return;
        int hint = c.hintGlyph();
        // The whole cast mourns over the death hold, each character crying on its own key.
        float gone = Math.min(1f, c.drained() * 1.6f);

        float titleHint = c.titleKeyHighlight();

        for (int g = 0; g < Glyph.COUNT; g++) {
            float rosterMix = c.rosterMix();
            boolean newcomer = g == 2 || g == 3;
            if (newcomer && rosterMix <= 0.004f) continue;
            float press = Math.max(c.keyPress[g], titleHint), bad = c.keyBad[g];
            float appear = newcomer ? rosterMix : 1f;
            float r = L.keyR * c.keyScale() * (1f - 0.05f * press)
                    * (newcomer ? 0.72f + 0.28f * appear : 1f);
            float cx = c.keyX(L, g);
            float cy = c.keyY(L, g);
            if (newcomer && c.rosterScene != 0) {
                float arc = (float) Math.sin(appear * Math.PI);
                cy += (1f - appear) * L.keyR * (c.rosterScene == GameCore.ROSTER_JOIN ? 3.2f : -3.2f)
                        - arc * L.keyR * 0.75f;
                cx += (g == 2 ? -1f : 1f) * (1f - appear) * L.keyR * 0.9f;
            }

            // Activated keys strobe through the palette rather than merely brightening.
            boolean stolen = c.boss.keyDisabled(g);
            boolean bossDisabled = stolen || c.boss.playerLocked();
            float disabledAmount = 0f;
            int col = c.flurry() ? rainbowAt(cy, L, c.clock) : Skins.keyColor(p,g);
            if (bossDisabled) {
                float gray = 1f;
                if (c.boss.kind == Boss.SLIME && c.boss.slimeKeyLock > 0f) {
                    float elapsed = 1f - c.boss.slimeKeyLock;
                    gray = Math.min(1f, elapsed / 0.12f)
                            * Math.min(1f, c.boss.slimeKeyLock / 0.16f);
                }
                disabledAmount = gray;
                col = Glyph.mix(col, 0xFF898992, 0.90f * gray);
            }
            if (press > 0.02f) {
                col = Glyph.mix(col, Glyph.cycle(c.clock * 9f + g * 0.13f), press * 0.9f);
            }
            if (bad > 0) col = Glyph.mix(col, ROSE, bad);

            // The deck highlights the playable pair only after selection settles.
            if (c.bonusMashing() && (g == c.bonusLeftKey() || g == c.bonusRightKey())) {
                boolean wanted = g == c.steamer.wanted();
                float pulse = 0.5f + 0.5f * (float) Math.sin(c.clock * 8f);
                p.strokePoly(Glyph.hex(cx, cy, r * 1.16f),
                        Glyph.withAlpha(wanted ? INK : col,
                                wanted ? (int) (110 + 145 * pulse) : 90), r * 0.075f);
            }

            if (hint == g) {
                float pulse = 0.5f + 0.5f * (float) Math.sin(c.clock * 6f);
                p.strokePoly(Glyph.hex(cx, cy, r * 1.12f),
                        Glyph.withAlpha(col, (int) (60 + 145 * pulse)), r * 0.06f);
            }
            keyPlate(p,cx,cy,r,col,press,appear,bossDisabled);

            // Apply availability after skin artwork chooses its colors, including costume details.
            Painter keyArt = disabledAmount > 0f
                    ? new OpacityPainter(new MonochromePainter(p, disabledAmount), 1f - .72f * disabledAmount) : p;
            if (c.incognito()) {
                Kawaii.incognito(keyArt,g,cx,cy,r*0.60f,col,c.incognitoMorph);
            } else if (newcomer && c.rosterScene == GameCore.ROSTER_LEAVE) {
                Kawaii.crying(keyArt, g, cx, cy, r * 0.60f, col, 1f, c.clock * 5f + g, 1f);
            } else if (gone > 0.02f) {
                // Stagger the sobs so the deck feels alive rather than moving as one stamp.
                float sob = c.clock * 4.8f + g * 1.37f;
                float tremble = (float) Math.sin(sob * 2.3f) * r * 0.025f * gone;
                float sag = r * (0.05f + 0.025f * (float) Math.sin(sob)) * gone;
                Kawaii.crying(keyArt, g, cx + tremble, cy + sag, r * 0.60f, col,
                        1f + 0.10f * gone, sob, gone);
            } else if (c.state == GameCore.BONUS && c.starBonus) {
                starArrow(keyArt, cx, cy, r, g < Glyph.COUNT / 2 ? -1f : 1f, col, press);
            } else {
                keyFriend(keyArt,g,cx,cy,r,col,press);
            }
            if (stolen) stolenKeyBadge(p, cx + r * .54f, cy + r * .54f, r * .28f);
            if (c.boss.kind == Boss.SLIME && c.boss.slimeKeyLock > 0f)
                slimeKeyCover(p, c, L, cx, cy, r, g);
        }
    }

    /** A non-color cue remains readable even for naturally pale or gray skins. */
    private static void stolenKeyBadge(Painter p, float x, float y, float r) {
        p.fillCircle(x, y, r, 0xFF292739);
        p.arc(x, y - r * .15f, r * .34f, r * .45f, 180, 180, 0xFFE8E6F1, r * .15f);
        p.fillRect(x - r * .53f, y - r * .12f, x + r * .53f, y + r * .55f, 0xFFE8E6F1);
        p.line(x, y + r * .12f, x, y + r * .30f, 0xFF292739, r * .15f);
    }

    /** A launched punishment blob that coats one key, then sags and drips clear. */
    private static void slimeKeyCover(Painter p, GameCore c, Layout L, float keyX, float keyY,
            float keyR, int g) {
        float elapsed = 1f - c.boss.slimeKeyLock;
        float fly = Math.min(1f, elapsed / 0.18f);
        fly = 1f - (1f - fly) * (1f - fly) * (1f - fly);
        float drip = Math.max(0f, Math.min(1f, (elapsed - 0.18f) / 0.82f));
        float sourceX = c.boss.body == null ? L.w * 0.5f : c.boss.body.centreX();
        float sourceY = c.boss.body == null ? L.playTop : c.boss.body.centreY();
        float bx = sourceX + (keyX - sourceX) * fly;
        float by = sourceY + (keyY - sourceY) * fly + keyR * 1.45f * drip * drip;
        slimeCoat(p,bx,by,keyR,g,drip,c.clock,Math.min(1f,c.boss.slimeBlobPulse[g]/.15f));
    }

    static void slimeCoat(Painter p,float bx,float by,float keyR,int g,float drip,float clock,float tapped) {
        float fade = 1f - drip * drip * drip;
        float wobble = (float) Math.sin(clock * 7f + g * 1.3f);
        int blobColor = Glyph.mix(0xFF83E51C, 0xFFFFE338, tapped);
        int goo = Glyph.withAlpha(blobColor, (int) (230 * fade));
        float blobRX = keyR * (1.13f + 0.07f * wobble);
        float blobRY = keyR * (0.96f - 0.16f * drip);
        int rim = Glyph.withAlpha(Glyph.mix(0xFF286F25, 0xFFFFC928, tapped * 0.65f),
                (int) (235 * fade));
        // The reference is a glossy splat rather than a round drop: broad liquid centre,
        // alternating reaching lobes, and bulbous tips. The inset repeats the silhouette to
        // produce the same dark, translucent depth used by the redesigned Slime body.
        fillKeySlimeForm(p, bx, by, blobRX, blobRY, drip, g, rim, 1f);
        fillKeySlimeForm(p, bx, by - keyR * 0.02f, blobRX, blobRY, drip, g, goo, 0.89f);
        if (drip > 0.08f) {
            float dropY = by + keyR * (0.72f + drip * 0.92f);
            p.fillEllipse(bx - keyR * 0.40f, dropY, keyR * 0.14f, keyR * 0.25f, goo);
            p.fillEllipse(bx + keyR * 0.47f, dropY - keyR * 0.24f,
                    keyR * 0.10f, keyR * 0.19f, goo);
        }
        p.fillEllipse(bx - keyR * 0.34f, by - keyR * 0.36f, keyR * 0.25f, keyR * 0.12f,
                Glyph.withAlpha(0xFFFFFFFF, (int) (145 * fade)));
    }

    /** Draw the irregular glossy splat silhouette used by a Slime key coating. */
    private static void fillKeySlimeForm(Painter p, float cx, float cy, float rx, float ry,
            float drip, int seed, int color, float inset) {
        final int n = 48;
        float[] pts = new float[n * 2];
        float phase = seed * 0.71f;
        for (int i = 0; i < n; i++) {
            float a = (float) (Math.PI * 2.0 * i / n);
            // Six large rounded arms with smaller asymmetry keep it organic instead of star-like.
            float lobe = 1f + 0.22f * (float) Math.cos(a * 6f + phase)
                    + 0.07f * (float) Math.sin(a * 3f - phase * 0.6f);
            float downward = Math.max(0f, (float) Math.sin(a));
            float x = (float) Math.cos(a) * rx * lobe * inset;
            float y = (float) Math.sin(a) * ry * lobe * inset
                    + downward * downward * drip * ry * 0.42f * inset;
            pts[i * 2] = cx + x;
            pts[i * 2 + 1] = cy + y;
        }
        p.fillPoly(pts, color);
    }

    /** Bold directional face used by every key while the Starpath steering lesson is active. */
    private static void starArrow(Painter p, float cx, float cy, float r, float dir, int color,
            float press) {
        float size = r * (0.48f + 0.05f * press);
        float tip = cx + dir * size;
        float back = cx - dir * size * 0.82f;
        float neck = cx - dir * size * 0.12f;
        float half = size * 0.55f;
        p.fillPoly(new float[] {
                tip, cy,
                neck, cy - half,
                neck, cy - half * 0.34f,
                back, cy - half * 0.34f,
                back, cy + half * 0.34f,
                neck, cy + half * 0.34f,
                neck, cy + half
        }, Glyph.withAlpha(color, (int) (205 + 50 * press)));
    }
}
