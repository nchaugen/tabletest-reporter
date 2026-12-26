#!/bin/sh
# Copies the fixtures of tabletest-spec into the test resources, and names the spec version of
# each copy in a SPEC_VERSION file: the slug fixtures and the report-write fixtures into
# tabletest-reporter-junit, and the report-read fixtures into tabletest-reporter-core.
#
#   scripts/sync-fixtures.sh 0.1.0     copies the fixtures of the published version 0.1.0
#
# For work on a change of the spec, set TABLETEST_SPEC to a checkout and give no version. The
# script then uses the commit of the checkout, and SPEC_VERSION names that commit.
set -eu
repo=$(cd "$(dirname "$0")/.." && pwd)
url=${TABLETEST_SPEC_URL:-https://github.com/nchaugen/tabletest-spec.git}

usage() {
    sed -n '2,9p' "$0" | sed 's/^# \{0,1\}//' >&2
    exit 2
}

# Sets spec to a clone of the published version $1, and version to $1.
use_published_version() {
    version=$1
    spec=$(mktemp -d)
    trap 'rm -rf "$spec"' EXIT
    git -c init.defaultBranch=main init --quiet "$spec"
    # A fetch can start a clean-up in the background, which writes while the trap removes.
    git -C "$spec" config gc.auto 0
    git -C "$spec" config maintenance.auto false
    if ! git -C "$spec" fetch --quiet --depth 1 "$url" "refs/tags/$version:refs/tags/$version"; then
        echo "tabletest-spec has no version $version at $url" >&2
        exit 1
    fi
    git -C "$spec" -c advice.detachedHead=false checkout --quiet "$version"
}

# Sets spec to the checkout in TABLETEST_SPEC, and version to the description of its commit.
use_checkout() {
    spec=$TABLETEST_SPEC
    if [ -n "$(git -C "$spec" status --porcelain -- fixtures)" ]; then
        echo "The spec fixtures have uncommitted changes; commit them first so SPEC_VERSION is true" >&2
        exit 1
    fi
    version=$(git -C "$spec" describe --tags --always)
}

if [ -n "${TABLETEST_SPEC:-}" ]; then
    [ $# -eq 0 ] || usage
    use_checkout
else
    [ $# -eq 1 ] || usage
    use_published_version "$1"
fi

copy() {
    kind=$1
    fixtures=$2
    if [ ! -d "$spec/fixtures/$kind" ]; then
        echo "No $kind fixtures in spec $version" >&2
        exit 1
    fi
    rm -rf "$fixtures/$kind"
    mkdir -p "$fixtures/$kind"
    cp "$spec/fixtures/$kind"/*.json "$fixtures/$kind/"
    rm -f "$fixtures/SPEC_COMMIT"
    echo "$version" > "$fixtures/SPEC_VERSION"
    echo "Copied $(ls "$fixtures/$kind" | wc -l | tr -d ' ') $kind fixture files of spec $version"
}

copy slug "$repo/tabletest-reporter-junit/src/test/resources/spec-fixtures"
copy report-write "$repo/tabletest-reporter-junit/src/test/resources/spec-fixtures"
copy report-read "$repo/tabletest-reporter-core/src/test/resources/spec-fixtures"
