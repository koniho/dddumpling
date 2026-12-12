#import "DDAudio.h"
#import "DDEffectMixer.h"

#import <AVFoundation/AVFoundation.h>
#import <UIKit/UIKit.h>
#import <math.h>

#import "com/dddumpling/game/Sfx.h"
#import "com/dddumpling/game/Boss.h"
#import "com/dddumpling/game/Glyph.h"
#import "com/dddumpling/game/Music.h"
#import "com/dddumpling/game/VersusMusic.h"
#import "com/dddumpling/game/CaveSong.h"
#import "com/dddumpling/game/Narration.h"
#import "com/dddumpling/game/Localization.h"
#import "IOSPrimitiveArray.h"

static const double DDBoltPopInterval = 0.165;
static const jint DDStyleSwing = DDMusic_SWING_STYLE;

@interface DDIOSAudio () <AVAudioPlayerDelegate, AVSpeechSynthesizerDelegate>
@property(nonatomic) NSCache<NSNumber *, AVAudioPCMBuffer *> *effectBuffers;
@property(nonatomic) DDEffectMixer *effectMixer;
@property(nonatomic) AVAudioPlayer *music;
@property(nonatomic) DDEffectMixer *bandMixer;
@property(nonatomic) NSArray<AVAudioPCMBuffer *> *bandNotes;
@property(nonatomic) BOOL bandActive;
@property(nonatomic) BOOL bandPaused;
@property(nonatomic) BOOL bandMuted;
@property(nonatomic) BOOL bandFailed;
@property(nonatomic) BOOL bandFinished;
@property(nonatomic) float bandDuration;
@property(nonatomic) AVAudioPlayer *bubble;
@property(nonatomic) AVAudioEngine *rocketEngine;
@property(nonatomic) AVAudioPlayerNode *rocketNode;
@property(nonatomic) AVAudioUnitVarispeed *rocketPitch;
@property(nonatomic) AVSpeechSynthesizer *speech;
@property(nonatomic) AVSpeechUtterance *lastUtterance;
@property(nonatomic) AVSpeechUtterance *versusUtterance;
@property(atomic) jint versusOffset;
@property(nonatomic) dispatch_queue_t renderQueue;
@property(nonatomic) dispatch_queue_t effectsQueue;
@property(nonatomic) dispatch_semaphore_t effectSlots;
@property(atomic) NSUInteger effectGeneration;
#if DEBUG
@property(nonatomic) BOOL profileMuteEffects;
#endif
@property(nonatomic) BOOL active;
@property(nonatomic) BOOL interrupted;
/** A route/privacy interruption can only be cleared by iOS permission or app reactivation. */
@property(nonatomic) BOOL playbackAllowed;
@property(nonatomic) BOOL needsResume;
@property(nonatomic) BOOL boss;
@property(nonatomic) BOOL versus;
@property(nonatomic) BOOL playingVersus;
@property(nonatomic) BOOL frenzy;
@property(nonatomic) BOOL rocketOn;
@property(nonatomic) BOOL bubbleOn;
@property(nonatomic) BOOL narrating;
@property(nonatomic) NSInteger selectedStyle;
@property(nonatomic) NSUInteger musicGeneration;
@property(nonatomic) BOOL musicRequested;
@property(nonatomic) NSInteger playingStyle;
@property(nonatomic) BOOL playingBoss;
@property(nonatomic) BOOL playingFrenzy;
@property(nonatomic) float bubbleVolume;
@property(nonatomic) float bubbleCharge;
@property(nonatomic) float musicVolume;
@property(nonatomic) float effectsVolume;
@property(nonatomic) float rocketGain;
@property(nonatomic) CFTimeInterval boltPopUntil;
@end

@implementation DDIOSAudio

- (instancetype)init {
  if ((self = [super init])) {
    _effectBuffers = [[NSCache alloc] init];
    _effectMixer = [DDEffectMixer new];
    _bandMixer = [DDEffectMixer new];
    _speech = [[AVSpeechSynthesizer alloc] init];
    _speech.delegate = self;
    _renderQueue = dispatch_queue_create("com.dddumpling.audio.render", DISPATCH_QUEUE_SERIAL);
    _effectsQueue = dispatch_queue_create("com.dddumpling.audio.effects", DISPATCH_QUEUE_SERIAL);
    _effectSlots = dispatch_semaphore_create(12);
#if DEBUG
    _profileMuteEffects = [NSProcessInfo.processInfo.environment[@"DDD_PROFILE_MUTE_EFFECTS"] boolValue];
#endif
    _musicVolume = _effectsVolume = 1.f;
    _selectedStyle = DDStyleSwing;
    _playbackAllowed = YES;
    [self observeAudioSession];
    [self warmBuffers];
  }
  return self;
}

- (void)dealloc {
  [[NSNotificationCenter defaultCenter] removeObserver:self];
  [_music stop]; [_rocketNode stop]; [_rocketEngine stop]; [_bubble stop];
  [_speech stopSpeakingAtBoundary:AVSpeechBoundaryImmediate];
}

- (void)observeAudioSession {
  NSNotificationCenter *center = NSNotificationCenter.defaultCenter;
  [center addObserver:self selector:@selector(interruption:)
                name:AVAudioSessionInterruptionNotification object:AVAudioSession.sharedInstance];
  [center addObserver:self selector:@selector(routeChanged:)
                name:AVAudioSessionRouteChangeNotification object:AVAudioSession.sharedInstance];
  [center addObserver:self selector:@selector(enteredBackground:)
                name:UIApplicationDidEnterBackgroundNotification object:nil];
}

- (void)warmBuffers {
  dispatch_async(_renderQueue, ^{
    @autoreleasepool {
      for (jint i = 0; i < [DDSfx count]; ++i) {
        [self bufferForEffect:i];
      }
      [DDSfx rocket]; [DDSfx bubble];
      [DDVersusMusic clip];
      [DDMusic preRenderWithInt:DDStyleSwing];
    }
  });
}

- (void)setActive:(BOOL)active {
  _active = active;
  if (!active) {
    _needsResume = _music.isPlaying || _rocketNode.isPlaying || _bubble.isPlaying;
    [self pausePlayers];
    [AVAudioSession.sharedInstance setActive:NO
                         withOptions:AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation error:nil];
    return;
  }
  // A foreground activation is an explicit player action after an unplugged route.
  _playbackAllowed = YES;
  [self activateSession];
  if (!_interrupted) [self resumePlayersIfNeeded];
}

- (void)activateSession {
  AVAudioSession *session = AVAudioSession.sharedInstance;
  [session setCategory:AVAudioSessionCategoryAmbient
                  mode:AVAudioSessionModeDefault
               options:AVAudioSessionCategoryOptionMixWithOthers error:nil];
  [session setActive:YES error:nil];
}

- (void)enteredBackground:(NSNotification *)note {
  (void)note;
  if (_active) {
    _needsResume = _music.isPlaying || _rocketNode.isPlaying || _bubble.isPlaying;
    [self pausePlayers];
  }
}

- (void)interruption:(NSNotification *)note {
  NSDictionary *info = note.userInfo;
  AVAudioSessionInterruptionType type = [info[AVAudioSessionInterruptionTypeKey] unsignedIntegerValue];
  if (type == AVAudioSessionInterruptionTypeBegan) {
    _interrupted = YES;
    _needsResume = _music.isPlaying || _rocketNode.isPlaying || _bubble.isPlaying;
    [self pausePlayers];
    return;
  }
  _interrupted = NO;
  AVAudioSessionInterruptionOptions options = [info[AVAudioSessionInterruptionOptionKey] unsignedIntegerValue];
  if (_active && (options & AVAudioSessionInterruptionOptionShouldResume)) {
    _playbackAllowed = YES;
    [self activateSession];
    [self resumePlayersIfNeeded];
  } else {
    _playbackAllowed = NO;
  }
}

- (void)routeChanged:(NSNotification *)note {
  AVAudioSessionRouteChangeReason reason = [note.userInfo[AVAudioSessionRouteChangeReasonKey] unsignedIntegerValue];
  // Removing headphones is a deliberate route change; do not unexpectedly resume on speaker.
  if (reason == AVAudioSessionRouteChangeReasonOldDeviceUnavailable) {
    _playbackAllowed = NO;
    _needsResume = NO;
    [self pausePlayers];
  }
}

- (void)pausePlayers {
  [_music pause]; [_rocketNode pause]; [_rocketEngine pause]; [_bubble pause];
  [self rocketWithFloat:0];
  [self bossChargeWithFloat:0];
  self.effectGeneration += 1;
  dispatch_async(_effectsQueue, ^{
    [self.effectMixer pause];
    [self.bandMixer pause];
  });
  [_speech stopSpeakingAtBoundary:AVSpeechBoundaryImmediate];
  _narrating = NO;
  [self applyMusicMix];
}

- (void)resumePlayersIfNeeded {
  if (!_active || _interrupted || !_playbackAllowed) return;
  NSUInteger generation = self.effectGeneration;
  dispatch_async(_effectsQueue, ^{
    if (generation == self.effectGeneration) [self.effectMixer prepare];
  });
  if (_music && !_music.isPlaying && !_bandPaused && !_bandFinished) [_music play];
  if (_rocketOn && _rocketNode && !_rocketNode.isPlaying) {
    NSError *error = nil;
    [_rocketEngine startAndReturnError:&error];
    if (!error) [_rocketNode play];
  }
  if (_bubbleOn && _bubble && !_bubble.isPlaying) [_bubble play];
  _needsResume = NO;
}

- (NSData *)wavData:(IOSShortArray *)pcm sampleRate:(uint32_t)sampleRate {
  if (!pcm || pcm->size_ == 0) return nil;
  uint32_t frames = (uint32_t)pcm->size_;
  uint32_t bytes = frames * sizeof(int16_t);
  uint32_t riffSize = 36 + bytes;
  NSMutableData *out = [NSMutableData dataWithCapacity:44 + bytes];
  const char riff[] = "RIFF", wave[] = "WAVE", fmt[] = "fmt ", data[] = "data";
  uint32_t fmtSize = 16, rate = sampleRate, byteRate = sampleRate * 2, dataSize = bytes;
  uint16_t pcmTag = 1, channels = 1, bits = 16, block = 2;
  [out appendBytes:riff length:4]; [out appendBytes:&riffSize length:4];
  [out appendBytes:wave length:4]; [out appendBytes:fmt length:4]; [out appendBytes:&fmtSize length:4];
  [out appendBytes:&pcmTag length:2]; [out appendBytes:&channels length:2];
  [out appendBytes:&rate length:4]; [out appendBytes:&byteRate length:4];
  [out appendBytes:&block length:2]; [out appendBytes:&bits length:2];
  [out appendBytes:data length:4]; [out appendBytes:&dataSize length:4];
  [out appendBytes:pcm->buffer_ length:bytes];
  return out;
}

- (AVAudioPlayer *)playerForData:(NSData *)data loop:(BOOL)loop {
  if (!data) return nil;
  AVAudioPlayer *player = [[AVAudioPlayer alloc] initWithData:data error:nil];
  player.delegate = self;
  player.enableRate = YES;
  player.numberOfLoops = loop ? -1 : 0;
  [player prepareToPlay];
  return player;
}

- (AVAudioPCMBuffer *)bufferForEffect:(jint)effect {
  AVAudioPCMBuffer *buffer = [_effectBuffers objectForKey:@(effect)];
  if (buffer) return buffer;
  IOSShortArray *pcm = [DDSfx buildWithInt:effect];
  if (!pcm || !pcm->size_) return nil;
  AVAudioFormat *format = [[AVAudioFormat alloc] initStandardFormatWithSampleRate:DDSfx_RATE channels:1];
  buffer = [[AVAudioPCMBuffer alloc] initWithPCMFormat:format frameCapacity:(AVAudioFrameCount)pcm->size_];
  buffer.frameLength = (AVAudioFrameCount)pcm->size_;
  for (jint i = 0; i < pcm->size_; ++i) buffer.floatChannelData[0][i] = pcm->buffer_[i] / 32768.f;
  [_effectBuffers setObject:buffer forKey:@(effect)];
  return buffer;
}

- (AVAudioPlayer *)playerForPCM:(IOSShortArray *)pcm loop:(BOOL)loop {
  return [self playerForData:[self wavData:pcm sampleRate:DDSfx_RATE] loop:loop];
}

- (CFTimeInterval)effectTime { return CACurrentMediaTime(); }

- (void)playEffect:(jint)effect rate:(float)rate gain:(float)gain {
#if DEBUG
  if (_profileMuteEffects) return;
#endif
  if (!_active || _interrupted || !_playbackAllowed) return;
  if (dispatch_semaphore_wait(_effectSlots, DISPATCH_TIME_NOW) != 0) return;
  NSUInteger generation = self.effectGeneration;
  CFTimeInterval requested = [self effectTime];
  dispatch_async(_effectsQueue, ^{
    @try {
      // Drop stale impacts rather than replaying a backlog after a pause or slow audio call.
      if (generation != self.effectGeneration || [self effectTime] - requested > .1) return;
      AVAudioPCMBuffer *buffer = [self bufferForEffect:effect];
      if (!buffer || ![self.effectMixer prepare]) return;
      if (generation != self.effectGeneration || [self effectTime] - requested > .1) return;
      [self.effectMixer playBuffer:buffer rate:rate gain:gain];
    } @catch (NSException *exception) {
      // Audio is optional. A translated synthesis error must not affect gameplay.
    } @finally {
      dispatch_semaphore_signal(self.effectSlots);
    }
  });
}

- (void)applyMusicMix {
  float gain = _boss ? DDMusic_BOSS_GAIN : 1.f;
  if (_rocketOn) gain *= 0.68f;
  if (_narrating) gain *= _versus ? DDVersusMusic_ANNOUNCER_GAIN : 0.22f;
  _music.volume = _bandActive ? (_bandMuted ? 0 : _musicVolume) : gain * _musicVolume;
  float bandGain = _bandMuted ? 0 : _musicVolume;
  dispatch_async(_effectsQueue, ^{ self.bandMixer.volume = bandGain; });
}

- (void)rebuildMusic {
  if (_bandActive) return;
  BOOL versus = _versus, boss = !versus && _boss, frenzy = !versus && !boss && _frenzy;
  jint style = [DDMusic isSynthWithInt:(jint)_selectedStyle] ? (jint)_selectedStyle : DDStyleSwing;
  // Track pending renders too; repeated selections must not cancel the first load.
  if (_musicRequested && _playingStyle == style && _playingBoss == boss && _playingFrenzy == frenzy && _playingVersus == versus) return;
  _musicRequested = YES; _playingStyle = style; _playingBoss = boss; _playingFrenzy = frenzy; _playingVersus = versus;
  NSUInteger generation = ++_musicGeneration;
  [_music stop]; _music = nil;
  dispatch_async(_renderQueue, ^{
    IOSShortArray *pcm = nil;
    @try {
      pcm = versus ? [DDVersusMusic clip] : boss ? [DDMusic bossLoopWithInt:style]
                 : [DDMusic loopWithInt:style withBoolean:frenzy];
    } @catch (NSException *exception) {
      dispatch_async(dispatch_get_main_queue(), ^{
        if (generation == self.musicGeneration) self.musicRequested = NO;
      });
      return;
    }
    dispatch_async(dispatch_get_main_queue(), ^{
      if (generation != self.musicGeneration) return;
      AVAudioPlayer *player = [self playerForPCM:pcm loop:!versus];
      if (!player) { self.musicRequested = NO; return; }
      self.music = player; [self applyMusicMix];
      if (self.active && !self.interrupted && self.playbackAllowed) [player play];
    });
  });
}

- (void)ensureRocket {
  if (_rocketNode) return;
  @try {
    IOSShortArray *pcm = [DDSfx rocket];
    AVAudioFormat *format = [[AVAudioFormat alloc] initWithCommonFormat:AVAudioPCMFormatFloat32
                                                               sampleRate:DDSfx_RATE channels:1 interleaved:NO];
    AVAudioPCMBuffer *buffer = [[AVAudioPCMBuffer alloc] initWithPCMFormat:format
                                                               frameCapacity:(AVAudioFrameCount)pcm->size_];
    buffer.frameLength = (AVAudioFrameCount)pcm->size_;
    float *samples = buffer.floatChannelData[0];
    for (jint i = 0; i < pcm->size_; ++i) samples[i] = pcm->buffer_[i] / 32768.f;
    _rocketEngine = [[AVAudioEngine alloc] init];
    _rocketNode = [[AVAudioPlayerNode alloc] init];
    _rocketPitch = [[AVAudioUnitVarispeed alloc] init];
    [_rocketEngine attachNode:_rocketNode];
    [_rocketEngine attachNode:_rocketPitch];
    [_rocketEngine connect:_rocketNode to:_rocketPitch format:format];
    [_rocketEngine connect:_rocketPitch to:_rocketEngine.mainMixerNode format:format];
    [_rocketNode scheduleBuffer:buffer atTime:nil options:AVAudioPlayerNodeBufferLoops completionHandler:nil];
    [_rocketEngine prepare];
  } @catch (NSException *exception) { _rocketNode = nil; _rocketEngine = nil; _rocketPitch = nil; }
}

- (void)ensureBubble {
  if (_bubble) return;
  @try { _bubble = [self playerForPCM:[DDSfx bubble] loop:NO]; } @catch (NSException *exception) { }
}

// GameCore.Sound -----------------------------------------------------------

- (void)squishWithInt:(jint)glyph withInt:(jint)depth {
  [self playEffect:[DDSfx squishIdWithInt:MAX(0, MIN([DDGlyph count]-1, glyph))]
               rate:powf(.92f, MAX(0, depth - 1)) gain:1.f];
}
- (void)clearWord { [self playEffect:DDSfx_CLEAR rate:1 gain:1]; }
- (void)shuffleBlip { [self playEffect:DDSfx_SHUFFLE_BLIP rate:1 gain:.3f]; }
- (void)accessoryChangeWithInt:(jint)slot withBoolean:(jboolean)removing {
  [self playEffect:[DDSfx accessoryIdWithInt:slot withBoolean:removing] rate:1 gain:DDSfx_ACCESSORY_GAIN];
}
- (void)uiBloop { [self playEffect:DDSfx_UI_BLOOP rate:1 gain:.22f]; }
- (void)scoreResetConfirm { [self playEffect:DDSfx_SCORE_RESET_CONFIRM rate:1 gain:.7f]; }
- (void)scoreResetBrushWithInt:(jint)stroke {
  [self playEffect:DDSfx_SCORE_RESET_BRUSH rate:1 + .035f * MAX(0, MIN(2, stroke)) gain:.62f];
}
- (void)landShuffle { [self playEffect:DDSfx_LAND_SHUFFLE rate:1 gain:.16f]; }
- (void)slimeCoverWithBoolean:(jboolean)release { [self playEffect:release ? DDSfx_SLIME_RELEASE : DDSfx_SLIME_COVER rate:1 gain:.65f]; }
- (void)debuffDown { [self playEffect:DDSfx_DEBUFF_DOWN rate:1 gain:.8f]; }
- (void)caveEventWithInt:(jint)sound { [self playEffect:sound rate:1 gain:.85f]; }
- (void)linkedThud { [self playEffect:DDSfx_LINKED_THUD rate:1 gain:.85f]; }
- (void)wrong { [self playEffect:DDSfx_WRONG rate:1 gain:1]; }
- (void)damage { [self playEffect:DDSfx_DRIP rate:1 gain:1]; }
- (void)achievement { [self playEffect:DDSfx_ACHIEVEMENT rate:1 gain:1]; }
- (void)bossLaugh { [self playEffect:DDSfx_BOSS_LAUGH rate:1 gain:1]; }
- (void)bossDamage { [self playEffect:DDSfx_BOSS_DAMAGE rate:.92f gain:.72f]; }
- (void)slimeDragBoip { [self playEffect:DDSfx_SLIME_DRAG_BOIP rate:1 gain:DDSfx_SLIME_DRAG_BOIP_GAIN]; }
- (void)slimeVulnerable { [self playEffect:DDSfx_SLIME_VULNERABLE rate:1 gain:DDSfx_SLIME_VULNERABLE_GAIN]; }
- (void)slimeSquishWithInt:(jint)variant { [self playEffect:[DDSfx slimeSquishIdWithInt:variant] rate:1 gain:DDSfx_SLIME_SQUISH_GAIN]; }
- (void)bossSplit { [self playEffect:DDSfx_BOSS_SPLIT rate:1.08f gain:.68f]; }
- (void)divideDamage { [self playEffect:DDSfx_DIVIDE_DAMAGE rate:1 gain:.76f]; }
- (void)divideSplit { [self playEffect:DDSfx_DIVIDE_SPLIT rate:1 gain:.78f]; }
- (void)divideDeactivate { [self playEffect:DDSfx_DIVIDE_DEACTIVATE rate:1 gain:.82f]; }
- (void)divideSupernova { [self playEffect:DDSfx_DIVIDE_SUPERNOVA rate:1 gain:.95f]; }
- (void)divideBoingWithFloat:(jfloat)weight {
  float w = MAX(0.f, MIN(1.f, weight));
  jint sound = w >= .67f ? DDSfx_DIVIDE_BOING_HEAVY : w >= .34f ? DDSfx_DIVIDE_BOING_MEDIUM : DDSfx_DIVIDE_BOING_LIGHT;
  [self playEffect:sound rate:1 gain:.58f + .16f * w];
}
- (void)boltPop {
  CFTimeInterval now = CACurrentMediaTime();
  if (now < _boltPopUntil) return;
  _boltPopUntil = now + DDBoltPopInterval;
  [self playEffect:DDSfx_BOLT_POP rate:1 gain:.68f];
}
- (void)boltDeath { [self playEffect:DDSfx_BOLT_DEATH rate:1 gain:.82f]; }
- (void)shieldBounce { [self playEffect:DDSfx_SHIELD_BOUNCE rate:1 gain:.72f]; }
- (void)gatorParry { [self playEffect:DDSfx_GATOR_PARRY rate:1 gain:1]; }
- (void)catLaser { [self playEffect:DDSfx_CAT_LASER rate:1 gain:DDSfx_CAT_LASER_GAIN]; }
- (void)catFlurryWithInt:(jint)note withInt:(jint)count { [self playEffect:[DDSfx catFlurryIdWithInt:note withInt:count] rate:1 gain:DDSfx_CAT_FLURRY_GAIN]; }
- (void)catMeowWithInt:(jint)variant { [self playEffect:[DDSfx catMeowIdWithInt:variant] rate:1 gain:DDSfx_CAT_MEOW_GAIN]; }
- (void)gatorTauntWithInt:(jint)variant { [self playEffect:[DDSfx gatorTauntIdWithInt:variant] rate:1 gain:DDSfx_GATOR_TAUNT_GAIN]; }
- (void)gatorPromptWithInt:(jint)variant { [self playEffect:[DDSfx gatorPromptIdWithInt:variant] rate:1 gain:DDSfx_GATOR_PROMPT_GAIN]; }
- (void)gatorSplashWithBoolean:(jboolean)entry {
  [self playEffect:DDSfx_GATOR_SPLASH rate:entry ? DDSfx_GATOR_ENTRY_RATE : 1 gain:DDSfx_GATOR_SPLASH_GAIN];
}
- (void)octoWave { [self playEffect:DDSfx_OCTO_WAVE rate:1 gain:DDSfx_OCTO_WAVE_GAIN]; }
- (void)octoDamage { [self playEffect:DDSfx_OCTO_DAMAGE rate:1 gain:.82f]; }
- (void)octoCue { [self playEffect:DDSfx_OCTO_CUE rate:1 gain:.74f]; }
- (void)octoLock { [self playEffect:DDSfx_OCTO_LOCK rate:1 gain:.70f]; }
- (void)mushroomShake { [self playEffect:DDSfx_MUSHROOM_SHAKE rate:1 gain:.78f]; }
- (void)mushroomSpore { [self playEffect:DDSfx_MUSHROOM_SPORE rate:1 gain:.72f]; }
- (void)ninjaCombo { [self playEffect:DDSfx_NINJA_COMBO rate:1 gain:DDSfx_NINJA_COMBO_GAIN]; }
- (void)ninjaSwishWithInt:(jint)variant {
  [self playEffect:[DDSfx ninjaSwishIdWithInt:variant] rate:1 gain:1];
}
- (void)zapWithInt:(jint)hop { [self playEffect:DDSfx_ZAP rate:1 + .055f * MAX(0, MIN(8, hop - 1)) gain:1]; }
- (void)landBonusWithInt:(jint)land { [self playEffect:[DDSfx landBonusIdWithInt:land] rate:1 gain:DDSfx_LAND_BONUS_GAIN]; }
- (void)collectWithInt:(jint)nth { [self playEffect:DDSfx_COLLECT rate:1 + .05f * MAX(0, MIN(7, nth)) gain:1]; }
- (void)starWithInt:(jint)nth { [self playEffect:DDSfx_STAR rate:1 + .032f * MAX(0, MIN(16, nth - 1)) gain:1]; }
- (void)courseStart { [self playEffect:DDSfx_COURSE rate:1 gain:1]; }
- (void)courseFinish { [self playEffect:DDSfx_BLAST_OFF rate:1 gain:1]; }
- (void)tallyWithInt:(jint)nth { [self playEffect:DDSfx_TALLY rate:.94f + .018f * MAX(0, MIN(20, nth)) gain:1]; }
- (void)paradeJoin { [self playEffect:DDSfx_JOIN rate:1 gain:1]; }
- (void)rosterJoin { [self playEffect:DDSfx_ROSTER_JOIN rate:1 gain:1]; }
- (void)gameOver { [self playEffect:DDSfx_OVER rate:1 gain:1]; }
- (void)survivalCheer { [self playEffect:DDSfx_SURVIVAL_CHEER rate:1 gain:DDSfx_SURVIVAL_CHEER_GAIN]; }
- (void)survivalGameOver { [self playEffect:DDSfx_SURVIVAL_OVER rate:1 gain:1]; }
- (void)bossTauntWithInt:(jint)kind { if (kind >= 0 && kind < [DDBoss count]) [self playEffect:[DDSfx bossTauntIdWithInt:kind] rate:1 gain:.78f]; }
- (void)gameStart { [self playEffect:DDSfx_START rate:1 gain:.72f]; }
- (void)stageClear { [self playEffect:DDSfx_STAGE_CLEAR rate:1 gain:1]; }
- (void)powerClear { [self playEffect:DDSfx_POWER_CLEAR rate:1 gain:1]; }

- (void)rocketWithFloat:(jfloat)thrust {
  if (thrust <= 0) { _rocketOn = NO; [_rocketNode pause]; [self applyMusicMix]; return; }
  [self ensureRocket];
  float p = MAX(0.f, MIN(1.f, thrust));
  _rocketGain = .16f + .28f * p;
  _rocketNode.volume = _rocketGain * _effectsVolume; _rocketPitch.rate = .82f + .43f * p; _rocketOn = YES;
  [self applyMusicMix];
  if (_active && !_interrupted && _playbackAllowed && !_rocketNode.isPlaying) {
    NSError *error = nil;
    [_rocketEngine startAndReturnError:&error];
    if (!error) [_rocketNode play];
  }
}

- (void)bossChargeWithFloat:(jfloat)charge {
  if (charge <= 0) {
    _bubbleVolume = 0;
    _bubbleCharge = 0;
    _bubble.volume = 0;
    [_bubble stop];
    _bubbleOn = NO;
    return;
  }
  [self ensureBubble];
  BOOL start = !_bubbleOn || charge < _bubbleCharge;
  if (start) { [_bubble stop]; _bubble.currentTime = 0; _bubbleOn = NO; }
  _bubbleCharge = charge;
  float target = MAX(0.f, MIN(1.f, charge)) * .10f;
  _bubbleVolume += (target - _bubbleVolume) * .18f;
  _bubble.volume = _bubbleVolume * _effectsVolume; _bubble.rate = 1;
  if (_active && !_interrupted && _playbackAllowed && !_bubbleOn && _bubble) {
    [_bubble play]; _bubbleOn = YES;
  }
}

- (void)volumesWithFloat:(jfloat)music withFloat:(jfloat)effects {
  _musicVolume = music; _effectsVolume = effects;
  [self applyMusicMix];
  _rocketNode.volume = _rocketGain * effects;
  _bubble.volume = _bubbleVolume * effects;
  dispatch_async(_effectsQueue, ^{ self.effectMixer.volume = effects; });
  if (effects == 0) [self hush];
}

- (void)bandStartWithInt:(jint)song withBoolean:(jboolean)muted {
  [self bandStop];
  _musicRequested = NO;
  _bandActive = YES; _bandPaused = _bandFailed = _bandFinished = NO; _bandMuted = muted;
  _boss = _frenzy = NO;
  _bandDuration = [DDCaveSong durationWithInt:song];
  NSUInteger generation = ++_musicGeneration;
  [_music stop]; _music = nil;
  dispatch_async(_renderQueue, ^{
    @try {
      IOSShortArray *pcm = [DDCaveSong backingWithInt:song];
      NSMutableArray *notes = [NSMutableArray array];
      AVAudioFormat *format = [[AVAudioFormat alloc] initStandardFormatWithSampleRate:DDSfx_RATE channels:1];
      for (int i = 0; i < DDCaveSong_BEATS; ++i) {
        IOSShortArray *lead = [DDCaveSong leadWithInt:song withInt:i];
        AVAudioPCMBuffer *buffer = [[AVAudioPCMBuffer alloc] initWithPCMFormat:format frameCapacity:lead->size_];
        buffer.frameLength = lead->size_;
        for (jint j = 0; j < lead->size_; ++j) buffer.floatChannelData[0][j] = lead->buffer_[j] / 32768.f;
        [notes addObject:buffer];
      }
      dispatch_async(dispatch_get_main_queue(), ^{
        if (generation != self.musicGeneration || !self.bandActive) return;
        self.bandNotes = notes;
        self.music = [self playerForPCM:pcm loop:NO];
        self.bandFailed = self.music == nil;
        [self applyMusicMix];
        if (self.active && !self.interrupted && self.playbackAllowed && !self.bandPaused)
          self.bandFailed = ![self.music play];
        dispatch_async(self.effectsQueue, ^{ [self.bandMixer prepare]; });
      });
    } @catch (NSException *exception) {
      dispatch_async(dispatch_get_main_queue(), ^{ if (generation == self.musicGeneration) self.bandFailed = YES; });
    }
  });
}

- (jfloat)bandTime {
  if (!_bandActive || _bandFailed) return -1.f;
  if (_bandFinished) return _bandDuration;
  if (!_music) return NAN;
  return MAX(0, _music.currentTime - AVAudioSession.sharedInstance.outputLatency);
}

- (void)bandNoteWithInt:(jint)song withInt:(jint)note {
  if (!_bandActive || _bandPaused || _bandMuted || !_active || _interrupted || !_playbackAllowed
      || note < 0 || note >= _bandNotes.count) return;
  AVAudioPCMBuffer *buffer = _bandNotes[note];
  NSUInteger generation = _effectGeneration;
  dispatch_async(_effectsQueue, ^{
    if (generation == self.effectGeneration) [self.bandMixer playBuffer:buffer rate:1 gain:1];
  });
}

- (void)bandPauseWithBoolean:(jboolean)paused {
  _bandPaused = paused;
  if (paused) {
    [_music pause];
    ++_effectGeneration;
    dispatch_async(_effectsQueue, ^{ [self.bandMixer pause]; });
  } else [self resumePlayersIfNeeded];
}

- (void)bandMutedWithBoolean:(jboolean)muted { _bandMuted = muted; [self applyMusicMix]; }

- (void)bandStop {
  if (_bandActive) { ++_musicGeneration; [_music stop]; _music = nil; }
  _bandActive = _bandPaused = _bandFinished = NO; _bandNotes = nil;
  ++_effectGeneration;
  dispatch_async(_effectsQueue, ^{ [self.bandMixer pause]; });
}

- (void)audioPlayerDidFinishPlaying:(AVAudioPlayer *)player successfully:(BOOL)flag {
  if (_bandActive && player == _music) _bandFinished = YES;
}

- (void)versusMusic { _versus = YES; [self rebuildMusic]; }
- (void)selectMusicWithInt:(jint)style { _versus = NO; _selectedStyle = style; if (_bandActive) return; _boss = NO; [self rebuildMusic]; }
- (void)bossMusicWithBoolean:(jboolean)active { if (_boss == active && !_versus) return; _versus = NO; _boss = active; [self rebuildMusic]; }
- (void)frenzyWithBoolean:(jboolean)on { if (_frenzy == on) return; _frenzy = on; [self rebuildMusic]; }

- (void)announceSurvival {
  [self speakText:[DDNarration survival] pitch:DDNarration_VERSUS_PITCH rate:DDNarration_VERSUS_RATE];
}

- (void)announceSquishyWithInt:(jint)entry {
  if (!_active || _interrupted || !_playbackAllowed || _effectsVolume <= 0) return;
  @try {
    NSString *name = [DDNarration nameWithInt:entry];
    [_speech stopSpeakingAtBoundary:AVSpeechBoundaryImmediate];
    AVSpeechUtterance *utterance = [AVSpeechUtterance speechUtteranceWithString:name];
    utterance.voice = [AVSpeechSynthesisVoice voiceWithLanguage:[DDLocalization speechTag]];
    if (utterance.voice == nil) { [self hush]; return; }
    utterance.volume = _effectsVolume;
    utterance.pitchMultiplier = [DDLocalization speechPitchWithFloat:DDNarration_NAME_PITCH];
    utterance.rate = AVSpeechUtteranceDefaultSpeechRate * DDNarration_NAME_RATE;
    _narrating = YES; [self applyMusicMix];
    _lastUtterance = utterance;
    [_speech speakUtterance:utterance];
  } @catch (NSException *exception) { [self hush]; }
}

- (void)announceVersusWithInt:(jint)entry withInt:(jint)boss {
  [self announceVersusWithInt:entry withInt:boss withInt:0];
}

- (void)announceVersusWithInt:(jint)entry withInt:(jint)boss withInt:(jint)skin {
  [self announceDuelWithNSString:[DDNarration versusWithInt:entry withInt:boss withInt:skin]];
}

- (void)announceDuelWithNSString:(NSString *)text {
  if (!_active || _interrupted || !_playbackAllowed || _effectsVolume <= 0) return;
  [self speakText:text pitch:DDNarration_VERSUS_PITCH rate:DDNarration_VERSUS_RATE];
  _versusUtterance = _lastUtterance;
  self.versusOffset = -1;
}

- (jint)versusSpeechOffset { return _versusUtterance ? self.versusOffset : -1; }

- (void)speechSynthesizer:(AVSpeechSynthesizer *)synthesizer
    willSpeakRangeOfSpeechString:(NSRange)range utterance:(AVSpeechUtterance *)utterance {
  (void)synthesizer;
  if (utterance == _versusUtterance) self.versusOffset = (jint)range.location;
}

- (void)explainWithNSString:(NSString *)text {
  [self speakText:text pitch:DDNarration_PITCH rate:.9f];
}

- (void)companionExclaimWithNSString:(NSString *)text {
  [self speakText:text pitch:DDNarration_PITCH rate:.9f gain:DDNarration_COMPANION_GAIN duckMusic:NO];
}

- (void)speakText:(NSString *)text pitch:(float)pitch rate:(float)rate {
  [self speakText:text pitch:pitch rate:rate gain:1 duckMusic:YES];
}

- (void)speakText:(NSString *)text pitch:(float)pitch rate:(float)rate gain:(float)gain duckMusic:(BOOL)duckMusic {
  if (!_active || _interrupted || !_playbackAllowed || _effectsVolume <= 0 || text.length == 0) return;
  @try {
    [self hush];
    AVSpeechUtterance *utterance = [AVSpeechUtterance speechUtteranceWithString:[DDLocalization textWithNSString:text]];
    utterance.voice = [AVSpeechSynthesisVoice voiceWithLanguage:[DDLocalization speechTag]];
    if (utterance.voice == nil) { [self hush]; return; }
    utterance.volume = _effectsVolume * gain;
    utterance.pitchMultiplier = [DDLocalization speechPitchWithFloat:pitch];
    utterance.rate = AVSpeechUtteranceDefaultSpeechRate * rate;
    _narrating = duckMusic; [self applyMusicMix];
    _lastUtterance = utterance;
    [_speech speakUtterance:utterance];
  } @catch (NSException *exception) { [self hush]; }
}

- (void)narrateWithInt:(jint)entry {
  if (!_active || _interrupted || !_playbackAllowed || _effectsVolume <= 0) return;
  @try {
    IOSObjectArray *lines = [DDNarration linesWithInt:entry];
    if (!lines || lines->size_ == 0) return;
    [_speech stopSpeakingAtBoundary:AVSpeechBoundaryImmediate];
    _narrating = YES; [self applyMusicMix];
    for (jint i = 0; i < lines->size_; ++i) {
      NSString *text = [lines objectAtIndex:i];
      AVSpeechUtterance *utterance = [AVSpeechUtterance speechUtteranceWithString:text ?: @""];
      utterance.voice = [AVSpeechSynthesisVoice voiceWithLanguage:[DDLocalization speechTag]];
      if (utterance.voice == nil) { [self hush]; return; }
      utterance.volume = _effectsVolume;
      utterance.pitchMultiplier = [DDLocalization speechPitchWithFloat:1.9f];
      utterance.rate = i == 0 ? AVSpeechUtteranceDefaultSpeechRate * .90f : AVSpeechUtteranceDefaultSpeechRate;
      utterance.postUtteranceDelay = i == 0 ? .28 : i == 1 ? .20 : 0;
      _lastUtterance = utterance;
      [_speech speakUtterance:utterance];
    }
  } @catch (NSException *exception) { [self hush]; }
}

- (void)hush {
  _versusUtterance = nil; self.versusOffset = -1;
  _lastUtterance = nil;
  [_speech stopSpeakingAtBoundary:AVSpeechBoundaryImmediate];
  _narrating = NO; [self applyMusicMix];
}

- (void)speechSynthesizer:(AVSpeechSynthesizer *)synthesizer didFinishSpeechUtterance:(AVSpeechUtterance *)utterance {
  (void)synthesizer;
  if (utterance == _lastUtterance) { _lastUtterance = nil; _narrating = NO; [self applyMusicMix]; }
}
- (void)speechSynthesizer:(AVSpeechSynthesizer *)synthesizer didCancelSpeechUtterance:(AVSpeechUtterance *)utterance {
  (void)synthesizer;
  if (utterance == _lastUtterance) { _lastUtterance = nil; _narrating = NO; [self applyMusicMix]; }
}

@end
