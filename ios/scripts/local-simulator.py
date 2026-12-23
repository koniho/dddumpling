#!/usr/bin/env python3
"""Run the iOS release simulator tests on this Mac and record the result for one commit.

The commit is tested in its own checkout, so uncommitted files cannot affect the result.
The outcome is a GitHub commit status, which the release workflow checks with --verify.
"""

import argparse
import fcntl
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time

CONTEXT = "ios-simulator/local"
DEVICE_NAME = "dddumpling-local-check"
DEVICE_TYPE = "com.apple.CoreSimulator.SimDeviceType.iPhone-17"
APP_ID = "com.dddumpling.game.ios.dev"
TEST_TIMEOUT = 15 * 60
SMOKE = "DDDumplingUITests/SmokeTests/"
# Every release: native tests, then launch and pause, main screens, and boss gestures.
RELEASE_TESTS = [
    "DDDumplingTests",
    SMOKE + "testTitleStartsGameAndBackgroundPauses",
    SMOKE + "testProductionScenesRender",
    SMOKE + "testBossAcceptsPinchAndSwipeWithoutCrashing",
]
# Only when a matching file changed since the previous release tag.
CHANGED_TESTS = {
    r"/KeyboardInput\.java$": [
        SMOKE + "testPhysicalKeyboardFourKeys",
        SMOKE + "testPhysicalKeyboardSixKeys",
    ],
    r"/(CloudSaveUi\.java|IOSCloud\.java|DDGameC(loud|enter)\.[hm])$": [
        SMOKE + "testCloudOnboardingAndStatusPanels",
        SMOKE + "testCloudFailureNoticeOpensStatus",
    ],
    r"/(Duel\w*|ModeSelector)\.java$": [SMOKE + "testHeadToHead"],
}


def output(*command, cwd=None):
    """Return a command's trimmed output, failing if the command fails."""
    return subprocess.check_output(command, cwd=cwd, text=True).strip()


def select(paths):
    """Choose the release tests plus those covering changed features."""
    if any(path.startswith("ios/UITests/") for path in paths):
        return ["DDDumplingTests", "DDDumplingUITests"]
    tests = list(RELEASE_TESTS)
    for pattern, extra in CHANGED_TESTS.items():
        if any(re.search(pattern, path) for path in paths):
            tests += extra
    return tests


def release_tests(sha):
    """Select tests from the changes since the previous release tag."""
    tag = output("git", "describe", "--tags", "--abbrev=0", "--match", "v*", sha + "^")
    changed = output("git", "diff", "--no-renames", "--name-only", tag, sha)
    return select(changed.splitlines())


def shared_passed(sha):
    """Return whether Check iOS port already passed its shared checks on this commit."""
    runs = output(
        *("gh", "run", "list", "--workflow", "ios.yml", "--commit", sha),
        *("--json", "databaseId", "--jq", ".[].databaseId"),
    )
    for run_id in runs.split():
        jobs = json.loads(output("gh", "run", "view", run_id, "--json", "jobs"))["jobs"]
        if any(j["name"] == "shared" and j["conclusion"] == "success" for j in jobs):
            return True
    return False


def verdict(statuses):
    """Explain whether a commit has a passing local simulator status."""
    found = [status for status in statuses if status["context"] == CONTEXT]
    if not found:
        return False, "No local simulator run is recorded for this commit"
    status = found[0]
    return status["state"] == "success", f"{status['state']}: {status['description']}"


def verify(sha):
    """Fail unless this exact commit has a recorded local pass."""
    raw = output("gh", "api", f"repos/{{owner}}/{{repo}}/commits/{sha}/status")
    passed, reason = verdict(json.loads(raw)["statuses"])
    print(f"{sha}: {reason}")
    if not passed:
        raise SystemExit(
            "Run ios/scripts/local-simulator.py on this commit before skipping simulators."
        )


def record(sha, passed, description):
    """Attach the result to the commit on GitHub, replacing any earlier result."""
    output(
        "gh",
        "api",
        "--method",
        "POST",
        f"repos/{{owner}}/{{repo}}/statuses/{sha}",
        "-f",
        "state=" + ("success" if passed else "failure"),
        "-f",
        "context=" + CONTEXT,
        "-f",
        "description=" + description[:140],
    )
    print(f"Recorded on GitHub for {sha}")


def prepare(root, sha):
    """Check out the commit in a reusable worktree that shares the built Java runtime."""
    tree = root / "build/local-simulator"
    if not tree.exists():
        output("git", "worktree", "prune", cwd=root)
        output("git", "worktree", "add", "--detach", str(tree), sha, cwd=root)
    output("git", "checkout", "--force", "--detach", sha, cwd=tree)
    output("git", "clean", "-fd", cwd=tree)
    vendor = tree / "ios/vendor"
    if not vendor.is_symlink():
        vendor.symlink_to(root / "ios/vendor", target_is_directory=True)
    return tree


def build(tree):
    """Compile the app and tests once in the release's Game Center configuration."""
    products = tree / "ios/build/DerivedData/Build/Products"
    for stale in products.glob("*.xctestrun"):
        stale.unlink()
    log = tree / "ios/build/local-build.log"
    log.parent.mkdir(parents=True, exist_ok=True)
    with log.open("w") as out:
        result = subprocess.run(
            [
                "env",
                "DDDUMPLING_GAME_CENTER=1",
                "bash",
                str(tree / "ios/scripts/test-simulator.sh"),
                "--build-tests",
            ],
            stdout=out,
            stderr=subprocess.STDOUT,
        )
    if result.returncode:
        print("\n".join(log.read_text().splitlines()[-40:]))
        raise SystemExit(f"Build failed; see {log}")
    (plan,) = products.glob("*.xctestrun")
    return plan


def simulator():
    """Return this script's own simulator, creating it once and reusing it afterwards."""
    listed = json.loads(output("xcrun", "simctl", "list", "devices", "available", "-j"))
    for devices in listed["devices"].values():
        for device in devices:
            if device["name"] == DEVICE_NAME:
                return device["udid"]
    return output("xcrun", "simctl", "create", DEVICE_NAME, DEVICE_TYPE)


def summarize(bundle):
    """Read pass, fail and skip counts from an Xcode result bundle."""
    raw = output(
        *("xcrun", "xcresulttool", "get", "test-results", "summary"),
        *("--path", str(bundle)),
    )
    return json.loads(raw)


def run_tests(tree, plan, tests):
    """Run the selected tests on one simulator and return whether they passed."""
    device = simulator()
    bundle = tree / "ios/build/local-tests.xcresult"
    if bundle.exists():
        shutil.rmtree(bundle)
    log = tree / "ios/build/local-tests.log"
    try:
        output("xcrun", "simctl", "bootstatus", device, "-b")
        # Start without saved progress, as on a new simulator.
        subprocess.run(["xcrun", "simctl", "uninstall", device, APP_ID])
        with log.open("w") as out:
            code = subprocess.run(
                [
                    *("xcodebuild", "test-without-building", "-xctestrun", str(plan)),
                    *("-destination", f"platform=iOS Simulator,id={device}"),
                    *("-parallel-testing-enabled", "NO"),
                    *("-resultBundlePath", str(bundle)),
                    *("-only-testing:" + name for name in tests),
                ],
                stdout=out,
                stderr=subprocess.STDOUT,
                timeout=TEST_TIMEOUT,
            ).returncode
    finally:
        subprocess.run(["xcrun", "simctl", "shutdown", device])
    if not bundle.exists():
        raise RuntimeError(f"No test results; see {log}")
    summary = summarize(bundle)
    for failure in summary["testFailures"]:
        print(f"  {failure['testName']}: {failure['failureText']}")
    passed = tests_passed(code, summary)
    if not passed:
        print(f"See {log}")
    return passed, summary


def tests_passed(code, summary):
    """Pass only if Xcode succeeded and tests really ran."""
    return code == 0 and summary["failedTests"] == 0 and summary["passedTests"] > 0


def run(sha, publish):
    """Test one commit, then record the outcome unless asked not to."""
    root = Path(
        output("git", "rev-parse", "--path-format=absolute", "--git-common-dir")
    )
    root = root.parent
    sha = output("git", "rev-parse", "--verify", sha + "^{commit}")
    if output("git", "status", "--porcelain", "--untracked-files=no"):
        print("Note: uncommitted changes in this checkout are not being tested.")
    tests = release_tests(sha)
    print("Testing", *tests, sep="\n  ")
    if publish:
        # Fail before a long run if the commit is not on GitHub.
        output("gh", "api", f"repos/{{owner}}/{{repo}}/commits/{sha}", "--jq", ".sha")
    (root / "build").mkdir(exist_ok=True)
    with (root / "build/local-simulator.lock").open("w") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        started = time.monotonic()
        tree = prepare(root, sha)
        plan = build(tree)
        print(f"Built {sha[:8]} in {time.monotonic() - started:.0f}s", flush=True)
        passed, summary = run_tests(tree, plan, tests)
    xcode = output("xcodebuild", "-version").splitlines()[0]
    description = (
        f"{summary['passedTests']} passed, {summary['failedTests']} failed, "
        f"{summary['skippedTests']} skipped on {xcode}"
    )
    print(f"{description} in {time.monotonic() - started:.0f}s total")
    if publish:
        record(sha, passed, description)
    if not passed:
        raise SystemExit(1)


def main():
    """Parse the command line."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("commit", nargs="?", default="HEAD")
    parser.add_argument(
        "--no-record", action="store_true", help="test an unpushed commit"
    )
    parser.add_argument("--verify", action="store_true", help="only check for a pass")
    parser.add_argument("--list", action="store_true", help="print the tests as JSON")
    parser.add_argument(
        "--shared-passed", action="store_true", help="print if shared checks passed"
    )
    args = parser.parse_args()
    if args.verify:
        return verify(args.commit)
    if args.list:
        return print(json.dumps(release_tests(args.commit)))
    if args.shared_passed:
        return print(str(shared_passed(args.commit)).lower())
    return run(args.commit, not args.no_record)


if __name__ == "__main__":
    sys.exit(main())
