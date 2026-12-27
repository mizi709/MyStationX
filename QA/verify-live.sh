#!/bin/bash
# Checks what users really get: both update sources, the public APK, its certificate and the upgrade from the last one.
#   ANDROID_HOME=... bash QA/verify-live.sh [folder for the APK]
# VERSION, CODE and SOURCE default to this checkout. Uses no secret.
set -eu
cd "$(dirname "$0")/.."
version=${VERSION:-$(sed -n 's/.*versionName "\(.*\)"/\1/p' app/build.gradle)}
code=${CODE:-$(sed -n 's/.*versionCode \([0-9]*\)/\1/p' app/build.gradle)}
source=${SOURCE:-$(git rev-parse HEAD)}
out=${1:-build/live}; mkdir -p "$out"; tools=$ANDROID_HOME/build-tools/35.0.0
raw=https://raw.githubusercontent.com/mizi709/MyStationX/updates
api=https://api.github.com/repos/mizi709/MyStationX/contents
auth=(); if [ -n "${GH_TOKEN:-}" ]; then auth=(-H "Authorization: Bearer $GH_TOKEN"); fi
get(){ curl -fsSL --retry 3 --max-time 180 -H 'Cache-Control: no-cache' "$@"; }
right(){ python3 -I - "$1" "$version" "$code" "$source" <<'P'
import json,sys
with open(sys.argv[1]) as f: d=json.load(f)
want=dict(applicationId='my.sonar.raya.direct.test',versionName=sys.argv[2],versionCode=int(sys.argv[3]),sourceCommit=sys.argv[4])
wrong={k:d.get(k) for k in want if d.get(k)!=want[k]}
if wrong: sys.exit(f'{sys.argv[1]} says {wrong}')
P
}
# GitHub may serve an old raw copy for about five minutes.
for try in $(seq "${TRIES:-20}"); do
 ok=1
 get ${auth[@]+"${auth[@]}"} -H 'Accept: application/vnd.github.raw+json' "$api/latest.json?ref=updates" -o "$out/api.json" && right "$out/api.json" || ok=0
 get "$raw/latest.json" -o "$out/raw.json" && right "$out/raw.json" || ok=0
 if [ $ok = 1 ]; then break; fi
 if [ "$try" = "${TRIES:-20}" ]; then echo 'The update sources are not right' >&2; exit 1; fi
 sleep 30
done
cmp "$out/api.json" "$out/raw.json"; echo "PASS both update sources: $version ($code) from $source"
apk=$out/MyStationX-$version.apk; get "$raw/MyStationX-$version.apk" -o "$apk"
python3 -I - "$out/raw.json" "$apk" <<'P'
import hashlib,json,sys
with open(sys.argv[1]) as f: d=json.load(f)
with open(sys.argv[2],'rb') as f: b=f.read()
if len(b)!=d['bytes'] or hashlib.sha256(b).hexdigest()!=d['sha256']: sys.exit('The public APK does not match latest.json')
print('PASS public APK:',len(b),'bytes, SHA-256',d['sha256'])
P
badge(){ "$tools/aapt2" dump badging "$1" | sed -n "s/^package: name='\([^']*\)' versionCode='\([0-9]*\)' versionName='\([^']*\)'.*/\1 \2 \3/p"; }
cert(){ "$tools/apksigner" verify --print-certs "$1" | sed -n 's/.*certificate SHA-256 digest: //p'; }
[ "$(badge "$apk")" = "my.sonar.raya.direct.test $code $version" ] || { echo "Wrong package: $(badge "$apk")" >&2; exit 1; }
if "$tools/aapt2" dump badging "$apk" | grep -q application-debuggable; then echo 'This is a debug build' >&2; exit 1; fi
for v in 'v1 scheme (JAR signing)' 'v2 scheme (APK Signature Scheme v2)' 'v3 scheme (APK Signature Scheme v3)'; do
 "$tools/apksigner" verify --verbose --min-sdk-version 21 "$apk" | grep -qF "Verified using $v: true" || { echo "Not signed with $v" >&2; exit 1; }
done
pin=$(tr -d '[:space:]:' < QA/signer.sha256 | tr '[:upper:]' '[:lower:]')
[ "$(cert "$apk")" = "$pin" ] || { echo 'WRONG CERTIFICATE' >&2; exit 1; }
echo "PASS package, v1 v2 v3 signatures and certificate $pin"
get ${auth[@]+"${auth[@]}"} "$api?ref=updates" -o "$out/list.json"
last=$(python3 -I - "$out/list.json" "$version" <<'P'
import json,re,sys
key=lambda v:tuple(map(int,v.split('.')))
with open(sys.argv[1]) as f: names=[re.fullmatch(r'MyStationX-(\d+\.\d+\.\d+)\.apk',x['name']) for x in json.load(f)]
print(max((m[1] for m in names if m and key(m[1])<key(sys.argv[2])),key=key))
P
)
get "$raw/MyStationX-$last.apk" -o "$out/previous.apk"
read -r id before name <<<"$(badge "$out/previous.apk")"
[ "$id" = my.sonar.raya.direct.test ] && [ "$before" -lt "$code" ] && [ "$(cert "$out/previous.apk")" = "$pin" ] || { echo "$last cannot be updated to $version" >&2; exit 1; }
echo "PASS upgrade from $name ($before) to $version ($code): same package and certificate"
