#!/bin/bash
# Runs the tests that publish a table and collects their table files in .atlas/tables, which
# the atlas reads (atlas/atlas.json → app.build.tables and app.outputs.tableExport). It keeps
# the CLI that it built in .atlas too, for scripts/atlas-report.sh.
#
# The profile report publishes every @TableTest of a module. It runs for one module at a
# time, so the modules are installed first (tabletest-reporter-core/pom.xml says why).
set -euo pipefail
cd "$(dirname "$0")/.."
SKIP="-Dspotless.apply.skip=true -Dspotless.check.skip=true"
mvn -q -DskipTests $SKIP clean install
for module in tabletest-reporter-junit tabletest-reporter-core; do
  mvn -q -f "$module" -Preport $SKIP test
done
rm -rf .atlas/tables
mkdir -p .atlas/tables
for module in tabletest-reporter-junit tabletest-reporter-core; do
  cp -R "$module"/target/junit-jupiter/. .atlas/tables/
done
cp "$(ls tabletest-reporter-cli/target/tabletest-reporter-cli-*.jar | grep -v /original- | head -1)" .atlas/tabletest-reporter-cli.jar
