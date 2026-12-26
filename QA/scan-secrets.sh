#!/bin/bash
# Fail when a tracked file looks like, encodes or archives a private key, keystore or access token.
# SCAN_ROOT points the scan at another repository (used by scan-test.sh).
set -eu
cd "${SCAN_ROOT:-$(dirname "$0")/..}"
python3 -I - <<'P'
import base64,bz2,gzip,hashlib,io,lzma,re,subprocess,sys,tarfile,zipfile
# The one public test key allowed in the repository, pinned by content.
TEST_KEY='d4f52257572e9f472a05528aa03d0d42579bcbbe0f5fb8439ba1430f17b3ddea'
STORE=(b'\xfe\xed\xfe\xed',b'\xce\xce\xce\xce')
LIMIT=256<<20
PACKED={b'\x1f\x8b':gzip.open,b'BZ':bz2.open,b'\xfd7':lzma.open}
bad=[]
def scan(name,d,depth=0):
    def hit(why): bad.append((name,why))
    base=re.split(r'[/!]',name)[-1]
    if re.search(r'\.(jks|keystore|p12|pfx|pem|pk8|key|b64|apk|aab)$',base,re.I): hit('file type')
    if re.search(r'keystore|storepass',base,re.I) or (re.search(r'recovery.*\.(txt|md|json)$',base,re.I) and name!='QA/recovery.txt'): hit('signing backup name')
    if d[:4] in STORE or (d[:2] in (b'\x30\x82',b'\x30\x80') and len(d)<20000): hit('keystore')
    if re.search(rb'-----BEGIN [A-Z ]*PRIVATE KEY-----(?:\\[rn]|\s)*[A-Za-z0-9+/=:,\-\s]{40}',d): hit('private key')
    if re.search(rb'gh[pousr]_[A-Za-z0-9]{36}|github_pat_[A-Za-z0-9_]{60}|AIza[A-Za-z0-9_-]{35}|sk-[A-Za-z0-9_-]{40}',d): hit('token')
    # Base64 of a DER structure (PKCS12, PKCS8), JKS or JCEKS, on one line or wrapped.
    text=d.replace(b'\0',b'') if d[:2] in (b'\xff\xfe',b'\xfe\xff') else d
    for m in re.finditer(rb'(?<![A-Za-z0-9+/_-])(?:MI[A-L]|[/_]u3[+-]7|zs7Oz)[A-Za-z0-9+/_-]{40,}',text):
        head=base64.b64decode(m.group()[:40].translate(bytes.maketrans(b'-_',b'+/')))
        if head[:4] in STORE or head[:2] in (b'\x30\x82',b'\x30\x80'): hit('encoded key material'); break
    if depth>3: hit('archive nested too deeply'); return
    try:
        if d[:4]==b'PK\3\4':
            with zipfile.ZipFile(io.BytesIO(d)) as z:
                if sum(i.file_size for i in z.infolist())>LIMIT: hit('archive too large to scan'); return
                for i in z.infolist():
                    if i.flag_bits&1: hit('encrypted archive'); return
                    if not i.is_dir(): scan(name+'!'+i.filename,z.read(i),depth+1)
        elif d[:2]==b'\x1f\x8b' or d[:3]==b'BZh' or d[:6]==b'\xfd7zXZ\0':
            with PACKED[d[:2]](io.BytesIO(d)) as g: inner=g.read(LIMIT+1)
            if len(inner)>LIMIT: hit('archive too large to scan'); return
            scan(name+'!'+re.sub(r'\.(t?gz|bz2|xz)$','',base,flags=re.I),inner,depth+1)
        elif d[257:262]==b'ustar':
            with tarfile.open(fileobj=io.BytesIO(d)) as t:
                for i in t:
                    if i.isfile(): scan(name+'!'+i.name,t.extractfile(i).read(),depth+1)
        elif d[:6] in (b'7z\xbc\xaf\x27\x1c',b'Rar!\x1a\x07'): hit('archive that cannot be scanned')
    except Exception as e: hit('unreadable archive')
for name in subprocess.check_output(['git','ls-files','-z']).decode().split('\0'):
    if not name: continue
    with open(name,'rb') as f: d=f.read()
    if name=='QA/test-only.jks' and hashlib.sha256(d).hexdigest()==TEST_KEY: continue
    scan(name,d)
for b in bad: print('FOUND',*b)
print('PASS no secrets in tracked files' if not bad else 'FAIL')
sys.exit(bool(bad))
P
