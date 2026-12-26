#!/bin/bash
# The secret scan must catch each of these fake keys, and accept harmless files. No real key is used.
set -eu
qa=$(cd "$(dirname "$0")" && pwd); work=$(mktemp -d); trap 'rm -rf "${work:?}"' EXIT
python3 -I - "$work" "$qa/test-only.jks" <<'P'
import base64,bz2,gzip,io,lzma,os,sys,tarfile,zipfile
work,jks=sys.argv[1:]; der=b'\x30\x82\x0a\x00\x02\x01\x03'+bytes(range(256))*10
with open(jks,'rb') as f: store=f.read()
b=base64.b64encode
def z(name,data):
    o=io.BytesIO()
    with zipfile.ZipFile(o,'w') as a: a.writestr(name,data)
    return o.getvalue()
def tgz(name,data):
    o=io.BytesIO()
    with tarfile.open(fileobj=o,mode='w:gz') as t:
        i=tarfile.TarInfo(name); i.size=len(data); t.addfile(i,io.BytesIO(data))
    return o.getvalue()
bad={'key.p12':der,'renamed.bin':der,'renamed-jks.dat':store,'KEYSTORE_B64.txt':b'x','MyStationX Recovery.txt':b'password: x',
 'notes.txt':b(der),'wrapped.md':b'text\n'+base64.encodebytes(der),'jks.txt':b(store),'jks-url.txt':base64.urlsafe_b64encode(store),'jceks-url.txt':base64.urlsafe_b64encode(b'\xce\xce\xce\xce'+store[4:]),'der-url.txt':base64.urlsafe_b64encode(der),'config.json':b'{"k":"'+b(der)+b'"}','bom.txt':b(der).decode().encode('utf-16'),
 'ber.txt':b(b'\x30\x80\x02\x01\x03'+der),'backup.zip':z('a/k.p12',der),'plainname.zip':z('data.bin',der),'text.zip':z('n.txt',b(der)),'nested.zip':z('in.zip',z('k.bin',store)),
 'x.tar.gz':tgz('k.bin',der),'one.gz':gzip.compress(der),'one.xz':lzma.compress(der),'one.bz2':bz2.compress(b(der)),'broken.zip':b'PK\3\4oops','a.7z':b'7z\xbc\xaf\x27\x1cxxxx','pem.txt':b'-----BEGIN '+b'PRIVATE KEY-----\n'+base64.encodebytes(der[9:]),'pem.json':b'"-----BEGIN RSA '+b'PRIVATE KEY-----\\n'+b(der[9:])+b'"','token.txt':b'ghp_'+b'a'*36,'QA/test-only.jks':der}
good={'readme.md':b'MIT licence. '*50,'hash.txt':b'28aceb256fa0c71dfe54f37fe340c50ab2a9d797255a194fd743ae7a19dc36ea','source.c':b'if(strstr(s,"-----BEGIN '+b'PRIVATE KEY-----")) return MIDI demuxer and decoder for the MIDI file format on all platforms;','ok.zip':z('hello.txt',b'hello'),'img.txt':b(b'\x89PNG'+der),'QA/test-only.jks':store}
for i,(n,d) in enumerate([*bad.items(),*good.items()]):
    r=f'{work}/{"bad" if i<len(bad) else "good"}{i}'; p=os.path.join(r,n); os.makedirs(os.path.dirname(p))
    with open(p,'wb') as f: f.write(d)
P
n=0
for r in "$work"/*/; do
 git -C "$r" init -q; git -C "$r" -c core.excludesFile=/dev/null add -f -A
 if SCAN_ROOT=$r bash "$qa/scan-secrets.sh" > /dev/null 2>&1; then got=good; else got=bad; fi
 case $(basename "$r") in $got*) n=$((n+1));; *) echo "FAIL scan result for: $(git -C "$r" ls-files)" >&2; exit 1;; esac
done
echo "PASS secret scan judged $n fake keys, archives and harmless files correctly"
