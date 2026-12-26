#!/bin/bash
# Decides whether this commit is a new release. Prints release=true or release=false, with the reason on stderr.
# A merge that keeps the published version number, such as a change to documents, releases nothing.
set -eu
cd "$(dirname "$0")/.."
version=$(sed -n 's/.*versionName "\(.*\)"/\1/p' app/build.gradle)
code=$(sed -n 's/.*versionCode \([0-9]*\)/\1/p' app/build.gradle)
[[ $version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ && $code =~ ^[0-9]+$ ]] || { echo 'Cannot read the version' >&2; exit 1; }
test -s QA/signer.sha256
source=$(git rev-parse HEAD)
git fetch -q origin +refs/heads/release/0.7.0:refs/remotes/origin/release/0.7.0 +refs/heads/updates:refs/remotes/origin/updates
git merge-base --is-ancestor "$source" origin/release/0.7.0 || { echo 'Not a commit of release/0.7.0' >&2; exit 1; }
if [ "${GITHUB_REF_TYPE:-branch}" = tag ] && [ "$GITHUB_REF_NAME" != "v$version" ]; then echo "Tag does not match $version" >&2; exit 1; fi
live=$(git show origin/updates:latest.json | python3 -I -c 'import json,sys;print(int(json.load(sys.stdin)["versionCode"]))')
if [ "$code" -le "$live" ]; then echo "versionCode $code is not above the published $live: nothing to release" >&2; echo release=false; exit 0; fi
# A tag made earlier fixes which commit that version is.
tagged=$(git ls-remote --tags origin "refs/tags/v$version" "refs/tags/v$version^{}" | tail -1 | cut -f1)
if [ -n "$tagged" ] && [ "$tagged" != "$source" ]; then echo "v$version already names $tagged" >&2; exit 1; fi
echo "Release $version ($code) from $source" >&2; echo release=true
