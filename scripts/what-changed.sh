#!/bin/bash
# Shows what your work changed in the tables of the tests, and what the old code gave for them.
#
#   scripts/what-changed.sh [commit]        makes the page What changed, and prints where it is
#   scripts/what-changed.sh keep [options]  runs the tests, and keeps the results of those that fail
#
# The page compares your files, committed or not, with the commit where your work left origin/main,
# or with the commit that you name. The script takes the old code from git and runs its own tests on
# it, and then your tests. So a failed run needs no copy, as long as your tests compile with the old
# code. Where they do not, because they call something new, run them with `keep` while they fail.
# The options of `keep` go to Maven, for example -Dtest=PassFailRollupTest.
#
# Everything is in .what-changed, one folder for each old commit. Delete it when you like.
set -euo pipefail
cd "$(dirname "$0")/.."

modules="tabletest-reporter-junit tabletest-reporter-core"
module_list=${modules/ /,}
recording="-Djunit.jupiter.extensions.autodetection.enabled=true"
no_format="-Dspotless.apply.skip=true -Dspotless.check.skip=true"

# Runs the tests of the source tree $1 with the Maven arguments after it, and records the tables of
# that run alone.
record() {
  local tree=$1 module
  shift
  for module in $modules; do rm -rf "$tree/$module/target/junit-jupiter"; done
  # shellcheck disable=SC2086  # two options, one word each
  mvn -B -f "$tree/pom.xml" $recording $no_format "$@"
}

# Copies the recorded tables of the source tree $1 to the folder $2.
collect() {
  local module
  rm -rf "$2" "$2.part"
  mkdir -p "$2.part"
  for module in $modules; do
    if [ -d "$1/$module/target/junit-jupiter" ]; then cp -R "$1/$module/target/junit-jupiter/." "$2.part/"; fi
  done
  mv "$2.part" "$2"
}

keep_failed_run() {
  local run class
  if record . test -pl "$module_list" -Dsurefire.failIfNoSpecifiedTests=false "$@"; then
    echo "Every test passed, so there is nothing to keep."
    return
  fi
  run="$work/failed/$(date +%Y%m%d-%H%M%S)"
  collect . "$run"
  # A class where nothing failed may run on new code already, so it cannot tell what the old code gave.
  for class in "$run"/*/; do
    if [ -d "$class" ] && ! grep -rqE '"?status"?: *"?failed' "$class"; then rm -rf "$class"; fi
  done
  if [ -z "$(ls "$run")" ]; then
    rm -rf "$run"
    echo "No table failed, so there is nothing to keep." >&2
    exit 1
  fi
  echo "Kept the failed run in $run"
}

# Runs the old tests and then your tests on the old code. The first result stays valid for a commit.
record_old_code() {
  local tree="$work/tree" module
  if [ ! -d "$work/before" ]; then
    rm -rf "$tree"
    mkdir -p "$tree"
    git archive "$base" | tar -x -C "$tree"
    record "$tree" test -pl "$module_list" -Dmaven.test.failure.ignore=true
    collect "$tree" "$work/before"
  fi
  for module in $modules; do
    rm -rf "$tree/$module/src/test"
    cp -R "$module/src/test" "$tree/$module/src/test"
  done
  rm -rf "$work/old-code"
  if record "$tree" test -pl "$module_list" -Dmaven.test.failure.ignore=true; then
    collect "$tree" "$work/old-code"
  fi
}

make_page() {
  local old_code run cli earlier
  echo "Comparing with $(git log -1 --format='%h %s' "$base")"
  record_old_code > "$work/old-code.log" 2>&1 &
  old_code=$!
  if ! record . package -pl "$module_list,tabletest-reporter-cli" -Dmaven.test.failure.ignore=true > "$work/now.log" 2>&1; then
    wait "$old_code" || true
    echo "Your code does not build: see $work/now.log" >&2
    exit 1
  fi
  collect . "$work/now"
  if ! wait "$old_code"; then
    echo "The old code does not build: see $work/old-code.log" >&2
    exit 1
  fi

  earlier=(--before "$work/before" --before-name "$(git log -1 --format='%h %s' "$base")")
  if [ -d "$work/old-code" ]; then
    earlier+=(--failed-run "$work/old-code")
  else
    echo "Your tests do not compile with the old code (see $work/old-code.log)."
    echo "A new row then has an old result only from a run that you kept."
  fi
  for run in "$work"/failed/*/; do
    if [ -d "$run" ]; then earlier+=(--failed-run "$run"); fi
  done
  cli=$(ls tabletest-reporter-cli/target/tabletest-reporter-cli-*.jar | grep -v /original- | head -1)
  rm -rf "$work/report"
  java -jar "$cli" -f html -i "$work/now" -o "$work/report" "${earlier[@]}"
  sed -n 's/.*<p class="verdict">\(.*\)<\/p>.*/\1/p' "$work/report/what-changed.html"
  echo "$PWD/$work/report/what-changed.html"
}

command=page
if [ "${1:-}" = keep ]; then
  command=keep
  shift
fi
if [ "$command" = keep ]; then compared=origin/main; else compared=${1:-origin/main}; fi
base=$(git merge-base HEAD "$compared")
work=.what-changed/$(git rev-parse --short=12 "$base")
mkdir -p "$work"
if [ "$command" = keep ]; then keep_failed_run "$@"; else make_page; fi
