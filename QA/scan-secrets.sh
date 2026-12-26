#!/bin/bash
# Fail when a tracked file looks like a private key, keystore or access token.
set -eu
cd "$(dirname "$0")/.."
python3 -I - <<'P'
import hashlib,re,subprocess,sys
# The one public test key allowed in the repository, pinned by content.
TEST_KEY='d4f52257572e9f472a05528aa03d0d42579bcbbe0f5fb8439ba1430f17b3ddea'
bad=[]
for name in subprocess.check_output(['git','ls-files','-z']).decode().split('\0'):
    if not name: continue
    with open(name,'rb') as f: d=f.read()
    if name=='QA/test-only.jks' and hashlib.sha256(d).hexdigest()==TEST_KEY: continue
    if re.search(r'\.(jks|keystore|p12|pfx|pem|pk8|key|apk|aab)$',name,re.I): bad.append((name,'file type'))
    if d[:4] in (b'\xfe\xed\xfe\xed',b'\xce\xce\xce\xce') or (d[:2]==b'\x30\x82' and len(d)<20000): bad.append((name,'keystore'))
    if re.search(rb'-----BEGIN [A-Z ]*PRIVATE KEY-----',d): bad.append((name,'private key'))
    if re.search(rb'gh[pousr]_[A-Za-z0-9]{36}|github_pat_[A-Za-z0-9_]{60}|AIza[A-Za-z0-9_-]{35}|sk-[A-Za-z0-9_-]{40}',d): bad.append((name,'token'))
for b in bad: print('FOUND',*b)
print('PASS no secrets in tracked files' if not bad else 'FAIL')
sys.exit(bool(bad))
P
