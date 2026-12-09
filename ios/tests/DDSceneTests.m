#import <XCTest/XCTest.h>
#import "DDSceneDelegate.h"
#import "DDGameView.h"

@interface DDSceneTests : XCTestCase
@end
@implementation DDSceneTests
- (void)testSceneActivationAndDisconnectStopsTheGameLoop {
    DDSceneDelegate *delegate = [DDSceneDelegate new];
    DDGameView *view = [[DDGameView alloc] initWithFrame:CGRectMake(0, 0, 393, 852)];
    UIViewController *controller = [UIViewController new];
    controller.view = view;
    delegate.window = [[UIWindow alloc] initWithFrame:view.bounds];
    delegate.window.rootViewController = controller;
    [delegate sceneDidBecomeActive:nil];
    XCTAssertTrue([[view valueForKey:@"active"] boolValue]);
    [delegate sceneWillResignActive:nil];
    XCTAssertFalse([[view valueForKey:@"active"] boolValue]);
    XCTAssertTrue([[view valueForKey:@"displayLink"] isPaused]);
    [delegate sceneDidBecomeActive:nil];
    [delegate sceneDidDisconnect:nil];
    XCTAssertFalse([[view valueForKey:@"active"] boolValue]);
    XCTAssertNil([view valueForKey:@"displayLink"]);
    XCTAssertNil(delegate.window);
}
@end
