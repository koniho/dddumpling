#import "DDSceneDelegate.h"
#import "DDGameView.h"
#import "DDAppDelegate.h"

@interface DDViewController : UIViewController
@end
@implementation DDViewController
- (void)loadView { self.view = [[DDGameView alloc] initWithFrame:CGRectZero]; }
- (BOOL)prefersStatusBarHidden { return YES; }
- (UIInterfaceOrientationMask)supportedInterfaceOrientations { return UIInterfaceOrientationMaskPortrait; }
@end

@implementation DDSceneDelegate
- (void)scene:(UIScene *)scene willConnectToSession:(UISceneSession *)session
        options:(UISceneConnectionOptions *)connectionOptions {
    if (![scene isKindOfClass:UIWindowScene.class]) return;
    self.window = [[UIWindow alloc] initWithWindowScene:(UIWindowScene *)scene];
    self.window.rootViewController = [DDViewController new];
    [self.window makeKeyAndVisible];
    if (connectionOptions.notificationResponse) {
        [(DDAppDelegate *)UIApplication.sharedApplication.delegate
            receiveLeaderboardNotification:connectionOptions.notificationResponse];
    }
}
- (void)sceneWillResignActive:(UIScene *)scene {
    [(DDGameView *)self.window.rootViewController.view setActive:NO];
}
- (void)sceneDidBecomeActive:(UIScene *)scene {
    [(DDGameView *)self.window.rootViewController.view setActive:YES];
}
- (void)sceneDidDisconnect:(UIScene *)scene {
    [(DDGameView *)self.window.rootViewController.view disconnect];
    self.window = nil;
}
@end
