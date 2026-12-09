#import <UIKit/UIKit.h>
@class UNNotificationResponse;
@interface DDAppDelegate : UIResponder <UIApplicationDelegate>
- (NSDictionary *)takeLeaderboardTap;
- (void)receiveLeaderboardNotification:(UNNotificationResponse *)response;
- (void)notifyLeaderboard:(NSInteger)board rank:(long long)rank title:(NSString *)title owner:(NSString *)owner
                 preview:(BOOL)preview valid:(BOOL (^)(void))valid completion:(void (^)(BOOL))completion;
@end
