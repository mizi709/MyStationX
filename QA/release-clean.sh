#!/bin/bash
# Fails when a feature under test is in the app people install, or when that cannot be told. Usage: release-clean.sh [release.apk]
set -eu
fail(){ echo "FAIL: $1";exit 1; }
stub=app/src/release/java/my/sonar/raya/Trial.java
test -s $stub || fail "$stub is missing"
test ! -d .git -a ! -f .git || git ls-files --error-unmatch $stub >/dev/null 2>&1 || fail "$stub is not in git"
code=0;grep -rniE 'lrclib|tritondigital|voice\.bin|class Lyric' app/src/main app/src/release || code=$?
test $code -eq 1 || fail "test code outside src/debug, or it could not be searched"
test ! -e app/src/main/assets/voice.bin || fail "the model is in src/main"
if [ $# -gt 0 ];then
 python3 - "$1" <<'P'
import sys,zipfile
z=zipfile.ZipFile(sys.argv[1]);names=z.namelist();dex=b''.join(z.read(n) for n in names if n.endswith('.dex'))
bad=[n for n in names if n.endswith('voice.bin')]+[w for w in('lrclib','np.tritondigital','voice.bin','my/sonar/raya/Lyric') if w.encode() in dex]
if b'my/sonar/raya/Ambient' not in dex:sys.exit('FAIL: not the app')
if bad:sys.exit('FAIL: in the release: '+', '.join(bad))
P
 echo 'PASS: nothing under test is in this APK'
else echo 'PASS: nothing under test is in the release source (the APK was not checked)';fi
