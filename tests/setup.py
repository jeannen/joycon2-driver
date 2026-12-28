"""Exercise the APK setup and rollback scripts in a temporary tree, without root."""
import hashlib
import pathlib
import subprocess
import sys
import tempfile
import zipfile

apk = pathlib.Path(sys.argv[1]).resolve()
digest = hashlib.sha256(apk.read_bytes()).hexdigest()
module = 'android.hardware.bluetooth@1.1-impl-joycon2.so'
with zipfile.ZipFile(apk) as bundle:
    install, remove = [bundle.read('assets/offline-' + task + '.sh').decode()
                       for task in ('install', 'remove')]
    assert hashlib.sha256(bundle.read('assets/' + module)).hexdigest() == '7eab3221ab4d16f48935aa40a5ff55a3135e36573ee9fb0d1e18906e7cb52385'

def exercise(case):
    with tempfile.TemporaryDirectory(prefix='joycon-setup-') as f:
        root = pathlib.Path(f)
        data = root / 'data'
        dest = data / 'joycon2-setup'
        boot = data / 'boot_start.sh'
        original = data / 'joycon2-motion/start'
        package = data / 'app/test/base.apk'
        package.parent.mkdir(parents=True)
        package.symlink_to(apk)
        prefs = data / 'user/0/dev.joycon2.driver/shared_prefs/pad.xml'
        prefs.parent.mkdir(parents=True)
        prefs.write_text('<string name="device0">11:22:33:44:55:66</string>\n'
                         '<string name="device1">11:22:33:44:55:77</string>\n')
        if case == 'missing peer':
            prefs.write_text('')
        if case == 'unknown':
            boot.write_text('unrelated')
        if case == 'symlink':
            boot.symlink_to(root / 'other')
        if case == 'gyro':
            original.parent.mkdir()
            original.write_text('# Joy-Con 2 Driver offline motion v1\n')
            boot.hardlink_to(original)
        stubs = """
id() { echo 0; }
getprop() { case "$1" in ro.build.display.id) echo Thor_V1.0.0.377_20260206_165408_user;; *) echo running;; esac; }
stat() {
  case "$2" in "%u %i") echo "10143 123";; "%u %a") if [ -d "$3" ]; then echo '0 711'; else echo '0 700'; fi;; "%u") echo 10143;; "%g") echo 3011;; esac
}
chown() { true; }
pm() { if [ "$1" = list ]; then echo 'package:dev.joycon2.driver uid:10143'; else echo package:/data/app/test/base.apk; fi; }
getenforce() { echo Permissive; }
dumpsys() { echo '  address: 10:20:30:40:50:60'; }
sha256sum() {
  case "$1" in /vendor/*) echo 08703cc523f8c215e7f4dcc0124ab3002d62f925aa6e935f8f82909f616945ed;;
  *) shasum -a 256 "$1";; esac
}
"""
        if case == 'unsupported':
            stubs += 'getenforce() { echo Enforcing; }\n'
        if case == 'mismatch':
            stubs += 'getprop() { echo other; }\n'

        def run(contents, *args):
            script = stubs + contents.replace('export PATH=/system/bin', 'export PATH=/usr/bin:/bin')
            script = script.replace('/data/', str(data) + '/').replace('/odm/', f + '/odm/')
            assert 'mount ' not in script and 'setprop ' not in script
            return subprocess.run(['bash', '-c', script, 'setup', *args], cwd=f, capture_output=True, text=True)

        mode = 'motion' if case == 'motion' else 'both'
        test_hash = 'bad' if case == 'bad hash' else digest
        result = run(install, test_hash, '10143','123',mode)
        if case in ('symlink','unknown','missing peer','bad hash','unsupported','mismatch'):
            assert result.returncode != 0 and not dest.exists(), (case,result.stderr)
            if case == 'unknown':
                assert boot.read_text() == 'unrelated'
            if case == 'symlink':
                assert boot.is_symlink()
            return
        assert result.returncode == 0 and boot.samefile(dest/'start'), (case,result.stderr)
        assert (dest/module).exists() == (mode == 'both')
        assert '@UID@' not in boot.read_text() and digest in boot.read_text()
        assert run(install,digest,'10143','123',mode).returncode != 0
        if case == 'changed boot':
            boot.rename(root/'saved')
            boot.write_text('unrelated')
            assert run(remove,'shared').returncode != 0 and boot.read_text() == 'unrelated'
            return
        assert run(remove,'legacy').returncode != 0
        result = run(remove,'shared')
        assert result.returncode == 0 and not dest.exists(), (case,result.stderr)
        assert run(remove,'shared').returncode != 0
        if case == 'gyro':
            assert boot.samefile(original)
        else:
            assert not boot.exists()

for scenario in ('fresh','gyro','motion','unknown','bad hash','symlink','changed boot','missing peer','unsupported','mismatch'):
    exercise(scenario)
    print('Passed',scenario)
