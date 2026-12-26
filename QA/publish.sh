#!/bin/bash
# Used by the release workflow after signing. Commits the APK and latest.json to updates in one step.
set -eu
cd "$(dirname "$0")/.."
version=$(sed -n 's/.*versionName "\(.*\)"/\1/p' app/build.gradle)
code=$(sed -n 's/.*versionCode \([0-9]*\)/\1/p' app/build.gradle)
apk=$PWD/build/release/MyStationX-$version.apk; source=$(git rev-parse HEAD)
git fetch --depth=1 origin updates
work=$(mktemp -d); git worktree add --detach "$work" FETCH_HEAD; cd "$work"
python3 -I - "$apk" "$version" "$code" "$source" <<'P'
import hashlib,json,os,shutil,sys
apk,version,code,source=sys.argv[1],sys.argv[2],int(sys.argv[3]),sys.argv[4]
if os.path.exists('latest.json'):
    with open('latest.json') as f: old=json.load(f)['versionCode']
    if code<=old: sys.exit(f'versionCode {code} must be above the published {old}')
name=f'MyStationX-{version}.apk'
if os.path.exists(name): sys.exit(f'{name} is already published')
with open(apk,'rb') as f: data=f.read()
shutil.copyfile(apk,name)
with open('latest.json','w') as f:
    json.dump(dict(applicationId='my.sonar.raya.direct.test',versionCode=code,versionName=version,bytes=len(data),
        sha256=hashlib.sha256(data).hexdigest(),sourceCommit=source),f,indent=2); f.write('\n')
P
git add -f "MyStationX-$version.apk" latest.json
git -c user.name='github-actions[bot]' -c user.email='41898282+github-actions[bot]@users.noreply.github.com' commit -m "Publish MyStationX $version"
git push origin HEAD:updates
