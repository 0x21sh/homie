#!/usr/bin/env bash
# Build and verify an unsigned Homie release APK without GitHub Actions.
set -euo pipefail

usage() {
    printf 'Usage: %s NEW_OUTPUT_DIRECTORY\n' "${0##*/}"
    printf 'Set ANDROID_HOME to the Android SDK path. Run from a clean checkout.\n'
}

if [[ ${1:-} == --help ]]; then
    usage
    exit 0
fi
if [[ $# != 1 || -z ${1:-} ]]; then
    usage >&2
    exit 2
fi
output=$(realpath -m -- "$1")
repo=$(cd -- "$(dirname -- "$0")/.." && pwd -P)
if [[ $output == "$repo" || $output == "$repo/"* || -e $output ]]; then
    printf 'Output must be a new directory outside the checkout: %s\n' "$output" >&2
    exit 2
fi
cd -- "$repo"
if [[ -n $(git status --porcelain) ]]; then
    printf 'Refusing to build a release candidate from a dirty checkout.\n' >&2
    exit 2
fi

export ANDROID_HOME=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/srv/android-sdk}}
build_tools="$ANDROID_HOME/build-tools/37.0.0"
for tool in aapt zipalign; do
    if [[ ! -x $build_tools/$tool ]]; then
        printf 'Missing Android SDK tool: %s/%s\n' "$build_tools" "$tool" >&2
        exit 2
    fi
done

sha=$(git rev-parse --verify HEAD)
version_info=$(PYTHONDONTWRITEBYTECODE=1 python3 .github/scripts/release_version.py "v$(< release-version.txt)")
version=''
code=''
while IFS='=' read -r key value; do
    case $key in
        version) version=$value ;;
        code) code=$value ;;
    esac
done <<< "$version_info"
: "${version:?missing version}" "${code:?missing version code}"

printf 'Building Homie %s (%s) from %s\n' "$version" "$code" "$sha"
./gradlew --no-daemon :app:assembleRelease --no-build-cache "-PversionName=$version" "-PversionCode=$code"
apk=app/build/outputs/apk/release/app-release-unsigned.apk
PYTHONDONTWRITEBYTECODE=1 python3 .github/scripts/verify_release_apk.py --identity-only \
    --apk "$apk" --version-name "$version" --version-code "$code" --aapt "$build_tools/aapt"
"$build_tools/zipalign" -c -P 16 4 "$apk"

./gradlew --no-daemon :app:testDebugUnitTest -Dkotlin.daemon.jvmargs=-Xmx3072m \
    --tests '*GatewayContractTest' --tests '*GatewayRouteContractTest'
if [[ $(git rev-parse --verify HEAD) != "$sha" || -n $(git status --porcelain) ]]; then
    printf 'The checkout changed during the build; the candidate was not exported.\n' >&2
    exit 2
fi

# Export only after every check passes. mkdir refuses to replace an existing release directory.
mkdir -- "$output"
name="homie-v$version-unsigned.apk"
cp -- "$apk" "$output/$name"
printf 'versionName=%s\nversionCode=%s\nsourceCommit=%s\n' "$version" "$code" "$sha" > "$output/version.txt"
(cd -- "$output" && sha256sum -- "$name" version.txt > SHA256SUMS && sha256sum -c SHA256SUMS)
printf 'Verified unsigned APK: %s/%s\n' "$output" "$name"
