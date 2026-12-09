#!/usr/bin/env python3
"""Reject obsolete Apple SDKs before CI builds and local release archives."""
import os
import re
import subprocess
import sys


def validate(xcode, device_sdk, simulator_sdk):
    versions = [('Xcode', xcode, r'^Xcode (\d+)(?:\.\d+)*\s'),
                ('iPhoneOS SDK', device_sdk, r'^(\d+)(?:\.\d+)*$'),
                ('iPhoneSimulator SDK', simulator_sdk, r'^(\d+)(?:\.\d+)*$')]
    for name, value, pattern in versions:
        match = re.search(pattern, value.strip())
        if not match or int(match.group(1)) < 27:
            raise ValueError(f'{name} 27 or later required; received {value!r}. '
                             'Select a supported Xcode 27+ installation with DEVELOPER_DIR.')


def main():
    def read(*args):
        return subprocess.check_output(args, text=True).strip()

    try:
        print('Developer directory:', os.environ.get('DEVELOPER_DIR') or read('xcode-select', '-p'), flush=True)
        xcode = read('xcodebuild', '-version')
        device = read('xcrun', '--sdk', 'iphoneos', '--show-sdk-version')
        simulator = read('xcrun', '--sdk', 'iphonesimulator', '--show-sdk-version')
        print(f'{xcode}\niPhoneOS SDK: {device}\niPhoneSimulator SDK: {simulator}', flush=True)
        validate(xcode, device, simulator)
    except (OSError, subprocess.CalledProcessError, ValueError) as error:
        print(f'Apple toolchain check failed: {error}', file=sys.stderr)
        return 1
    return 0


if __name__ == '__main__':
    sys.exit(main())
