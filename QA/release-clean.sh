#!/bin/bash
# Fails when a feature under test is in the app people install. Usage: release-clean.sh [release.apk]
set -eu
if grep -rniE 'lrclib|tritondigital|voice\.bin|class Lyric' app/src/main/java app/src/release;then echo 'FAIL: test code outside src/debug';exit 1;fi
test ! -e app/src/main/assets/voice.bin
if [ $# -gt 0 ];then
 python3 - "$1" <<'P'
import sys,zipfile
z=zipfile.ZipFile(sys.argv[1]);names=z.namelist();dex=b''.join(z.read(n) for n in names if n.endswith('.dex'))
bad=[n for n in names if n.endswith('voice.bin')]+[w for w in('lrclib','np.tritondigital','voice.bin','my/sonar/raya/Lyric') if w.encode() in dex]
if not dex or b'my/sonar/raya/Trial' not in dex and b'my/sonar/raya/Ambient' not in dex:sys.exit('FAIL: not the app')
if bad:sys.exit('FAIL: in the release: '+', '.join(bad))
P
fi
echo 'PASS: nothing under test is in the release'
