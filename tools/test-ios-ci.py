#!/usr/bin/env python3
"""Regression contracts for selective CI and safe translation reuse; no Xcode required."""
import importlib.util
import json
import os
from pathlib import Path
import re
import subprocess
import shutil
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]


def module(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / 'ios/scripts' / (name + '.py'))
    result = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(result)
    return result


ci = module('ci-plan')
cache = module('translate-cache')
runtime = module('runtime-cache')
toolchain = module('check-toolchain')
local = module('local-simulator')


class Toolchain(unittest.TestCase):
    def test_current_and_newer_sdks(self):
        toolchain.validate('Xcode 27.2\nBuild version 27B52', '27.2', '27.2')
        toolchain.validate('Xcode 28.0\nBuild version 28A1', '28.0', '28.0')

    def test_old_or_unknown_toolchain_is_rejected(self):
        for versions in [('Xcode 26.6\nBuild version 17F113', '27.2', '27.2'),
                         ('Xcode 27.2\nBuild version 27B52', '26.5', '27.2'),
                         ('Xcode 27.2\nBuild version 27B52', '27.2', '26.5'),
                         ('unavailable', '27.2', '27.2'),
                         ('Xcode 27.2\nBuild version 27B52', '', '27.2')]:
            with self.subTest(versions=versions), self.assertRaises(ValueError):
                toolchain.validate(*versions)


class Selection(unittest.TestCase):
    def test_docs_need_no_mac(self):
        for path in ['README.md', 'docs/releasing.md', 'ios/docs/ci.md', 'app-store/notes.txt']:
            result = ci.plan([path])
            self.assertFalse(result['simulator'], path)
            self.assertFalse(result['shared'], path)

    def test_gameplay_compiles_without_booting(self):
        result = ci.plan(['src/com/dddumpling/game/Pacing.java'])
        self.assertTrue(result['shared'])
        self.assertTrue(result['simulator'])
        self.assertEqual(result['tests'], [])
        self.assertFalse(result['archive'])

    def test_native_dependencies(self):
        for path, suite in [('src/com/dddumpling/game/Sfx.java', 'audio'),
                            ('src/com/dddumpling/game/ReleaseNotes.java', 'input'),
                            ('src/com/dddumpling/game/ProgressData.java', 'storage'),
                            ('src/com/dddumpling/game/Layout.java', 'render'),
                            ('assets/fonts/Bungee-Regular.ttf', 'render'),
                            ('ios/tests/DDAudioTests.m', 'audio')]:
            self.assertEqual(ci.plan([path])['tests'], sorted(ci.SUITES[suite]), path)

    def test_union_and_unknown_fallback(self):
        result = ci.plan(['ios/DDDumpling/DDAudio.m', 'ios/DDDumpling/DDStore.m'])
        self.assertEqual(result['tests'], sorted(ci.SUITES['audio'] + ci.SUITES['storage']))
        for path in ['ios/DDDumpling/DDGameView.m', 'new-code/new.swift', 'ios/scripts/ci-plan.py',
                     '.github/workflows/ios.yml', 'src/com/dddumpling/game/GameCore.java']:
            result = ci.plan([path])
            self.assertEqual(result['tests'], ['DDDumplingTests', 'DDDumplingUITests'])
            self.assertFalse(result['archive'])

    def test_input_selection_includes_head_to_head_and_keyboard_coverage(self):
        targets = {'DDDumplingUITests/SmokeTests/testHeadToHead',
                   'DDDumplingUITests/SmokeTests/testPhysicalKeyboardFourKeys',
                   'DDDumplingUITests/SmokeTests/testPhysicalKeyboardSixKeys',
                   'DDDumplingTests/DDKeyboardTests'}
        for path in ['ios/java/com/dddumpling/game/IOSGame.java', 'ios/tests/IOSInputTest.java',
                     'src/com/dddumpling/game/KeyboardInput.java', 'ios/tests/DDKeyboardTests.m']:
            self.assertTrue(targets.issubset(ci.plan([path])['tests']), path)
        self.assertTrue(targets.issubset(ci.plan([], requested='input')['tests']))

    def test_full_main_and_focused_manual(self):
        result = ci.plan(['README.md'], full=True)
        self.assertTrue(result['archive'])
        self.assertEqual(result['tests'], ['DDDumplingTests', 'DDDumplingUITests'])
        self.assertEqual(ci.plan([], requested='audio')['tests'], sorted(ci.SUITES['audio']))
        self.assertEqual(ci.plan([], requested='native')['tests'], ['DDDumplingTests'])
        self.assertEqual(ci.plan([], requested='build')['tests'], [])
        self.assertTrue(ci.plan([], requested='full')['archive'])
        with self.assertRaises(ValueError):
            ci.plan([], requested='typo')

    def test_gate_rejects_missing_or_skipped_required_jobs(self):
        needs = {'changes': {'result': 'success', 'outputs': {'shared': 'true', 'simulator': 'false', 'archive': 'false'}},
                 'release_configuration': {'result': 'success'}, 'shared': {'result': 'success'},
                 'simulator': {'result': 'skipped'}, 'archive': {'result': 'skipped'}}
        self.assertTrue(ci.gate(needs))
        for status in ['failure', 'cancelled', 'skipped']:
            needs['shared']['result'] = status
            self.assertFalse(ci.gate(needs))
        needs['shared']['result'] = 'success'
        del needs['simulator']
        self.assertFalse(ci.gate(needs))

    def test_deleted_and_renamed_paths_are_detected(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            def git(*args):
                return subprocess.check_output(['git', '-C', temp, *args], stderr=subprocess.DEVNULL)
            git('init'); git('config', 'user.name', 'test'); git('config', 'user.email', 'test@example.invalid')
            (root / 'DDAudio.m').write_text('old')
            git('add', '.'); git('commit', '-m', 'base')
            base = git('rev-parse', 'HEAD').decode().strip()
            git('mv', 'DDAudio.m', 'README.md'); git('commit', '-m', 'rename')
            env = os.environ.copy()
            env.pop('GITHUB_OUTPUT', None); env.pop('GITHUB_STEP_SUMMARY', None)
            result = subprocess.check_output(['python3', str(ROOT / 'ios/scripts/ci-plan.py'), '--base', base], cwd=temp, env=env)
            self.assertEqual(json.loads(result)['tests'], sorted(ci.SUITES['audio']))


class LocalSimulator(unittest.TestCase):
    def test_deferral_only_removes_booted_tests(self):
        full = ci.plan([], full=True)
        deferred = ci.defer_simulator_tests(full)
        self.assertEqual(deferred["tests"], [])
        for job in ("shared", "simulator", "archive"):
            self.assertEqual(deferred[job], full[job], job)
        self.assertIn("deferred", deferred["reasons"][-1])
        docs = ci.plan(["README.md"])
        self.assertEqual(ci.defer_simulator_tests(docs), docs)

    def test_only_automatic_workflow_runs_defer(self):
        lines = (ROOT / ".github/workflows/ios.yml").read_text().splitlines()
        for event, defers in [
            ("pull_request)", True),
            ("push)", True),
            ("workflow_dispatch)", False),
        ]:
            (line,) = [line for line in lines if line.strip().startswith(event)]
            self.assertEqual("--defer-simulator-tests" in line, defers, event)

    def test_verdict_needs_a_success_for_this_context(self):
        def status(context, state):
            return dict(context=context, state=state, description="77 passed")

        self.assertFalse(local.verdict([])[0])
        self.assertFalse(local.verdict([status("other", "success")])[0])
        for state in ("failure", "error", "pending"):
            self.assertFalse(local.verdict([status(local.CONTEXT, state)])[0], state)
        self.assertTrue(local.verdict([status(local.CONTEXT, "success")])[0])

    def test_release_selection(self):
        head_to_head = local.SMOKE + "testHeadToHead"
        self.assertEqual(local.select([]), local.RELEASE_TESTS)
        core = "src/com/dddumpling/game/GameCore.java"
        self.assertEqual(local.select([core]), local.RELEASE_TESTS)
        for path, test in [
            ("src/com/dddumpling/game/DuelBot.java", "testHeadToHead"),
            ("src/com/dddumpling/game/ModeSelector.java", "testHeadToHead"),
            ("src/com/dddumpling/game/KeyboardInput.java", "testPhysicalKeyboardSixKeys"),
            ("ios/DDDumpling/DDGameCloud.m", "testCloudFailureNoticeOpensStatus"),
        ]:
            tests = local.select([path])
            self.assertIn(local.SMOKE + test, tests, path)
            self.assertEqual(tests[:4], local.RELEASE_TESTS)
        cloud = local.select(["ios/java/com/dddumpling/game/IOSCloud.java"])
        self.assertNotIn(head_to_head, cloud)
        everything = ["DDDumplingTests", "DDDumplingUITests"]
        self.assertEqual(local.select(["ios/UITests/SmokeTests.swift"]), everything)

    def test_every_ui_test_is_selected_somewhere(self):
        source = (ROOT / "ios/UITests/SmokeTests.swift").read_text()
        written = set(re.findall(r"func (test\w+)\(", source))
        tests = local.RELEASE_TESTS + sum(local.CHANGED_TESTS.values(), [])
        selected = {name[len(local.SMOKE) :] for name in tests if "/" in name}
        self.assertEqual(selected, written)

    def test_a_pass_needs_real_passing_tests(self):
        good = dict(passedTests=3, failedTests=0)
        self.assertTrue(local.tests_passed(0, good))
        self.assertFalse(local.tests_passed(65, good))
        self.assertFalse(local.tests_passed(0, dict(passedTests=0, failedTests=0)))
        self.assertFalse(local.tests_passed(0, dict(passedTests=3, failedTests=1)))


class SimulatorScript(unittest.TestCase):
    def test_compile_only_focused_and_full_execution(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            scripts = root / 'ios/scripts'; scripts.mkdir(parents=True)
            build = root / 'ios/build'; build.mkdir()
            binary = root / 'bin'; binary.mkdir()
            for name in ('env.sh', 'test-simulator.sh'):
                shutil.copyfile(ROOT / 'ios/scripts' / name, scripts / name)
            (scripts / 'translate.sh').write_text('#!/bin/bash\nexit 0\n')
            (scripts / 'boot-simulator.sh').write_text('#!/bin/bash\necho unexpected-boot >&2; exit 1\n')
            fake = '#!/usr/bin/env python3\nimport json,os,sys\nwith open(os.environ["CALL_LOG"],"a") as out: out.write(json.dumps(sys.argv)+"\\n")\n'
            for name in ('xcodebuild', 'xcodegen', 'xcrun'):
                p = binary / name; p.write_text(fake); p.chmod(0o755)
            log = root / 'calls'
            env = dict(os.environ, PATH=str(binary)+os.pathsep+os.environ['PATH'],
                       JAVA_HOME=str(root / 'java'), CALL_LOG=str(log), SIMULATOR_ID='test-device',
                       DDDUMPLING_BUILD_ID='test-build')
            command = ['bash', str(scripts / 'test-simulator.sh')]
            subprocess.run(command + ['--build-only'], env=env, check=True, stdout=subprocess.DEVNULL)
            calls = [json.loads(line) for line in log.read_text().splitlines()]
            self.assertFalse(any(Path(call[0]).name == 'xcrun' for call in calls))
            self.assertTrue(any('build' in call and 'generic/platform=iOS Simulator' in call
                                and 'ONLY_ACTIVE_ARCH=YES' in call
                                and any(arg.startswith('ARCHS=') for arg in call) for call in calls))
            log.write_text("")
            subprocess.run(
                command + ["--build-tests"],
                env=env,
                check=True,
                stdout=subprocess.DEVNULL,
            )
            calls = [json.loads(line) for line in log.read_text().splitlines()]
            self.assertFalse(any(Path(call[0]).name == "xcrun" for call in calls))
            self.assertEqual(sum("build-for-testing" in call for call in calls), 1)
            self.assertFalse(any("test-without-building" in call for call in calls))
            log.write_text('')
            (build / 'simulator-id').write_text('test-device')
            env['IOS_TEST_TARGETS'] = '["DDDumplingTests/DDAudioTests"]'
            subprocess.run(command + ['--selected'], env=env, check=True, stdout=subprocess.DEVNULL)
            calls = [json.loads(line) for line in log.read_text().splitlines()]
            compiles = [call for call in calls if 'build-for-testing' in call]
            tests = [call for call in calls if 'test-without-building' in call]
            self.assertEqual(len(compiles), 1); self.assertEqual(len(tests), 1)
            self.assertIn('-only-testing:DDDumplingTests/DDAudioTests', tests[0])
            self.assertLess(calls.index(compiles[0]), calls.index(tests[0]))
            self.assertTrue(any('bootstatus' in call for call in calls))
            for flags in (['--full'], []):
                log.write_text('')
                subprocess.run(command + flags, env=env, check=True, stdout=subprocess.DEVNULL)
                calls = [json.loads(line) for line in log.read_text().splitlines()]
                compiles = [call for call in calls if 'build-for-testing' in call]
                tests = [call for call in calls if 'test-without-building' in call]
                self.assertEqual(len(compiles), 1); self.assertEqual(len(tests), 1)
                self.assertFalse(any(arg.startswith('-only-testing:') for call in calls for arg in call))
                self.assertLess(calls.index(compiles[0]), calls.index(tests[0]))


class BuildIdentity(unittest.TestCase):
    def test_explicit_test_identity_and_default_release_identity(self):
        with tempfile.TemporaryDirectory() as temp:
            command = ['sh', str(ROOT / 'tools/build-flags.sh'), temp, 'true']
            env = dict(os.environ, DDDUMPLING_BUILD_ID='ios-check-abc123')
            subprocess.run(command, env=env, check=True)
            output = Path(temp) / 'com/dddumpling/game/BuildFlags.java'
            first = output.read_text()
            subprocess.run(command, env=env, check=True)
            self.assertEqual(first, output.read_text())
            self.assertIn('ios-check-abc123', first)
            del env['DDDUMPLING_BUILD_ID']
            subprocess.run(command, env=env, check=True)
            self.assertNotIn('ios-check-', output.read_text())
            env['DDDUMPLING_BUILD_ID'] = 'bad"identity'
            self.assertNotEqual(subprocess.run(command, env=env, stderr=subprocess.DEVNULL).returncode, 0)


class Translation(unittest.TestCase):
    def test_reuse_invalidation_deletion_and_failure(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            build = root / 'ios/build'
            build.mkdir(parents=True)
            for name in ['ios/prefixes.properties', 'ios/scripts/translate.sh', 'ios/scripts/translate-cache.py',
                         'ios/scripts/sources.py', 'ios/scripts/bootstrap.sh', 'src/A.java']:
                p = root / name; p.parent.mkdir(parents=True, exist_ok=True); p.write_text('one')
            source = root / 'src/A.java'
            (build / 'sources.list').write_text(str(source) + '\n')
            translator = root / 'fake-translator'
            translator.write_text('#!/usr/bin/env python3\nimport pathlib,sys\np=pathlib.Path(sys.argv[sys.argv.index("-d")+1]); (p/"A.m").write_text("generated")\n')
            translator.chmod(0o755)
            cache.translate(root, 'Debug', translator, ['v1'])
            output = build / 'generated/A.m'
            stamp = build / 'translation-cache.json'
            first_key = json.loads(stamp.read_text())['key']
            os.utime(output, (1000, 1000))
            cache.translate(root, 'Debug', translator, ['v1'])
            self.assertEqual(output.stat().st_mtime, 1000)
            source.write_text('two')
            cache.translate(root, 'Debug', translator, ['v1'])
            self.assertNotEqual(json.loads(stamp.read_text())['key'], first_key)
            self.assertEqual(output.stat().st_mtime, 1000)  # Identical output need not recompile.
            (build / 'generated/Removed.m').write_text('stale')
            cache.translate(root, 'Debug', translator, ['v1'])
            self.assertFalse((build / 'generated/Removed.m').exists())
            output.write_text('corrupt')
            cache.translate(root, 'Debug', translator, ['v1'])
            self.assertEqual(output.read_text(), 'generated')
            debug_key = json.loads(stamp.read_text())['key']
            cache.translate(root, 'Release', translator, ['v1'])
            self.assertNotEqual(json.loads(stamp.read_text())['key'], debug_key)
            translator.write_text('#!/usr/bin/env python3\nraise SystemExit(1)\n')
            with self.assertRaises(subprocess.CalledProcessError):
                cache.translate(root, 'Release', translator, ['v2'])
            self.assertFalse(stamp.exists())


class RuntimeCache(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.dist = Path(self.temp.name) / 'j2objc-3.1/dist'
        self.dist.parent.mkdir()
        self.archive = Path(self.temp.name) / 'j2objc-3.1.tar.gz'
        self.stamp = self.dist.parent / '.dddumpling-runtime.json'
        self.files = ['j2objc', 'lib/j2objc.jar', 'include/JreEmulation.h',
                      'lib/iphone/libjre_emul.a', 'lib/simulator/libjre_emul.a',
                      'lib/macosx/libjre_emul.a']

    def populate(self, *args, **kwargs):
        if args and args[0][0] == 'tar':
            self.dist.parent.mkdir(parents=True, exist_ok=True)
            return
        for name in self.files:
            path = self.dist / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text('built ' + name)
        (self.dist / 'j2objc').chmod(0o755)

    def test_build_reuse_and_timestamp_only_changes(self):
        with patch.object(runtime.subprocess, 'run', side_effect=self.populate) as make:
            runtime.build(self.dist, 'one', self.archive, ['make'])
            self.assertEqual(make.call_args_list[-1].args, (['make'],))
            self.assertEqual(make.call_args_list[-1].kwargs, dict(cwd=self.dist.parent, check=True))
            for path in self.dist.rglob('*'):
                os.utime(path, (1, 1))
            runtime.build(self.dist, 'one', self.archive, ['make'])
            self.assertEqual(make.call_count, 2)

    def test_rebuild_on_changed_key_missing_corrupt_or_nonexecutable_output(self):
        with patch.object(runtime.subprocess, 'run', side_effect=self.populate) as make:
            runtime.build(self.dist, 'one', self.archive, ['make'])
            runtime.build(self.dist, 'two', self.archive, ['make'])
            self.assertEqual(make.call_count, 4)
            for name in self.files:
                with self.subTest(missing=name):
                    (self.dist / name).unlink()
                    before = make.call_count
                    runtime.build(self.dist, 'two', self.archive, ['make'])
                    self.assertEqual(make.call_count, before + 2)
            (self.dist / 'lib/iphone/libjre_emul.a').write_text('corrupt')
            before = make.call_count
            runtime.build(self.dist, 'two', self.archive, ['make'])
            self.assertEqual(make.call_count, before + 2)
            (self.dist / 'j2objc').chmod(0o644)
            runtime.build(self.dist, 'two', self.archive, ['make'])
            self.assertEqual(make.call_count, before + 4)

    def test_invalid_stamp_and_failed_or_incomplete_build_cannot_be_reused(self):
        with patch.object(runtime.subprocess, 'run', side_effect=self.populate) as make:
            for invalid in ('broken json', '[]', '{}'):
                self.stamp.write_text(invalid)
                before = make.call_count
                runtime.build(self.dist, 'one', self.archive, ['make'])
                self.assertEqual(make.call_count, before + 2)
        with patch.object(runtime.subprocess, 'run', side_effect=subprocess.CalledProcessError(1, 'make')):
            with self.assertRaises(subprocess.CalledProcessError):
                runtime.build(self.dist, 'two', self.archive, ['make'])
        self.assertFalse(self.stamp.exists())
        with patch.object(runtime.subprocess, 'run'):
            with self.assertRaises(ValueError):
                runtime.build(self.dist, 'two', self.archive, ['make'])
        self.assertFalse(self.stamp.exists())

    def test_fingerprint_tracks_scripts_and_native_toolchain(self):
        root = Path(self.temp.name)
        scripts = root / 'ios/scripts'
        scripts.mkdir(parents=True)
        for name in ('bootstrap.sh', 'env.sh', 'runtime-cache.py'):
            (scripts / name).write_text('original')
        versions = {'uname': b'arm64', 'xcodebuild': b'Xcode 26.6 build 17F', 'java': b'Java 21'}
        with patch.object(runtime.subprocess, 'check_output', side_effect=lambda cmd, **kw: versions[cmd[0]]):
            key = runtime.fingerprint(root)
            for name in versions:
                original = versions[name]
                versions[name] += b'changed'
                self.assertNotEqual(runtime.fingerprint(root), key, name)
                versions[name] = original
            for script in scripts.iterdir():
                script.write_text('changed')
                self.assertNotEqual(runtime.fingerprint(root), key, script.name)
                script.write_text('original')


if __name__ == '__main__':
    unittest.main()
