#!/bin/bash
# Renders the table report of the reporter's own tables in spec/, for the atlas
# (atlas/atlas.json → app.build.report). It reads the table files and the CLI that
# scripts/atlas-tables.sh left in .atlas, and takes the atlas's stylesheet and scripts.
set -euo pipefail
cd "$(dirname "$0")/.."
site_options=$(python3 -I "$ATLAS_TOOLS/atlas_site.py" assets specSite)
rm -rf spec
# shellcheck disable=SC2086  # the options of the site's assets, one word each
java -jar .atlas/tabletest-reporter-cli.jar -f html \
  --config tabletest-reporter-core/tabletest-reporter.yaml -i .atlas/tables -o spec $site_options
