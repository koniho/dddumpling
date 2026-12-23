#!/usr/bin/env python3
"""Run the full iOS simulator suite on this Mac and record the result for one commit.

The commit is tested in its own checkout, so uncommitted files cannot affect the result.
The outcome is a GitHub commit status, which the release workflow checks with --verify.
"""

import argparse
from concurrent.futures import ThreadPoolExecutor
import fcntl
import json
from pathlib import Path
import shutil
import subprocess
import sys
import time

CONTEXT = "ios-simulator/local"
DEVICE_PREFIX = "dddumpling-local-check"
DEVICE_TYPE = "com.apple.CoreSimulator.SimDeviceType.iPhone-17"
SHARD_TIMEOUT = 15 * 60
SMOKE = "DDDumplingUITests/SmokeTests/"
# The slowest UI tests get their own simulator. The last shard takes every UI test
# not named here, so a new test always runs without editing this list.
SLOW_UI = [
    SMOKE + "testHeadToHead",
    SMOKE + "testPhysicalKeyboardFourKeys",
    SMOKE + "testPhysicalKeyboardSixKeys",
]
SHARDS = {
    "native": ["-only-testing:DDDumplingTests"],
    "ui-slow": ["-only-testing:" + name for name in SLOW_UI],
    "ui-rest": ["-only-testing:DDDumplingUITests"]
    + ["-skip-testing:" + name for name in SLOW_UI],
}


def output(*command, cwd=None):
    """Return a command's trimmed output, failing if the command fails."""
    return subprocess.check_output(command, cwd=cwd, text=True).strip()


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


def delete_devices():
    """Delete only the temporary simulators created by this script."""
    listed = json.loads(output("xcrun", "simctl", "list", "devices", "-j"))
    for devices in listed["devices"].values():
        for device in devices:
            if device["name"].startswith(DEVICE_PREFIX):
                subprocess.run(["xcrun", "simctl", "shutdown", device["udid"]])
                output("xcrun", "simctl", "delete", device["udid"])


def summarize(bundle):
    """Read pass, fail and skip counts from an Xcode result bundle."""
    raw = output(
        *("xcrun", "xcresulttool", "get", "test-results", "summary"),
        *("--path", str(bundle)),
    )
    return json.loads(raw)


def run_shard(tree, plan, name):
    """Boot a fresh simulator, run one part of the suite, and return its summary."""
    started = time.monotonic()
    device = output("xcrun", "simctl", "create", f"{DEVICE_PREFIX}-{name}", DEVICE_TYPE)
    output("xcrun", "simctl", "bootstatus", device, "-b")
    bundle = tree / f"ios/build/local-{name}.xcresult"
    if bundle.exists():
        shutil.rmtree(bundle)
    log = tree / f"ios/build/local-{name}.log"
    with log.open("w") as out:
        code = subprocess.run(
            [
                *("xcodebuild", "test-without-building", "-xctestrun", str(plan)),
                *("-destination", f"platform=iOS Simulator,id={device}"),
                *("-parallel-testing-enabled", "NO"),
                *("-resultBundlePath", str(bundle)),
                *SHARDS[name],
            ],
            stdout=out,
            stderr=subprocess.STDOUT,
            timeout=SHARD_TIMEOUT,
        ).returncode
    if not bundle.exists():
        raise RuntimeError(f"{name} produced no results; see {log}")
    summary = summarize(bundle)
    passed = shard_passed(code, summary)
    print(
        f"{name}: {summary['passedTests']} passed, {summary['failedTests']} failed, "
        f"{summary['skippedTests']} skipped in {time.monotonic() - started:.0f}s"
        + ("" if passed else f"; see {log}"),
        flush=True,
    )
    for failure in summary["testFailures"]:
        print(f"  {failure['testName']}: {failure['failureText']}")
    return passed, summary


def shard_passed(code, summary):
    """A shard passes only if Xcode succeeded and it really ran tests."""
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
        delete_devices()
        try:
            with ThreadPoolExecutor(len(SHARDS)) as pool:
                jobs = [pool.submit(run_shard, tree, plan, name) for name in SHARDS]
                results = [job.result() for job in jobs]
        finally:
            delete_devices()
    passed = all(result for result, _ in results)
    counts = {
        key: sum(summary[key] for _, summary in results)
        for key in ("passedTests", "failedTests", "skippedTests")
    }
    xcode = output("xcodebuild", "-version").splitlines()[0]
    description = (
        f"{counts['passedTests']} passed, {counts['failedTests']} failed, "
        f"{counts['skippedTests']} skipped on {xcode}"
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
    args = parser.parse_args()
    if args.verify:
        return verify(args.commit)
    return run(args.commit, not args.no_record)


if __name__ == "__main__":
    sys.exit(main())
