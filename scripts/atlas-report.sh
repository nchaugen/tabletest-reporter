#!/bin/bash
# Renders the table report of the reporter's own tables in spec/, for the atlas
# (atlas/atlas.json → app.build.report). It reads the table files and the CLI that
# scripts/atlas-tables.sh left in .atlas, and takes the atlas's stylesheet and scripts. It
# renders the report a second time with no site around it, in .atlas/report.
set -euo pipefail
cd "$(dirname "$0")/.."
site_options=$("$ATLAS_TOOLS/atlas" site assets specSite)
rm -rf spec
# shellcheck disable=SC2086  # the options of the site's assets, one word each
java -jar .atlas/tabletest-reporter-cli.jar -f html \
  --config tabletest-reporter-core/tabletest-reporter.yaml -i .atlas/tables -o spec $site_options
# The report as a reader of no atlas gets it: the atlas crawls it for the screens of the reporter.
rm -rf .atlas/report
java -jar .atlas/tabletest-reporter-cli.jar -f html \
  --config tabletest-reporter-core/tabletest-reporter.yaml -i .atlas/tables -o .atlas/report
# Three cases of the report format's fixtures, each as a report of its own: a failed suite, one
# with a known issue and a skipped one, which the reporter's own tables never show. The atlas
# crawls them too.
fixtures=tabletest-reporter-core/src/test/resources/spec-fixtures/report-read/status.json
rm -rf .atlas/fixtures .atlas/report-fixtures
python3 -I scripts/atlas-fixtures.py "$fixtures" .atlas/fixtures \
  "failed=A suite failed when one of its tables failed" \
  "known-issue=A suite has a known issue when one of its tables has one and none failed" \
  "skipped=A suite is skipped when one of its tables is skipped and none failed"
for case in failed known-issue skipped; do
  java -jar .atlas/tabletest-reporter-cli.jar -f html -i ".atlas/fixtures/$case" -o ".atlas/report-fixtures/$case"
done
