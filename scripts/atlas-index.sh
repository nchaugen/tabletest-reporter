#!/bin/bash
# Writes the SCIP index of the code, target/index.scip, which the atlas reads
# (atlas/atlas.json → producers.scip-index). The profile atlas-index of pom.xml says how.
set -euo pipefail
cd "$(dirname "$0")/.."
mvn -q -Patlas-index -DskipTests -Dspotless.apply.skip=true -Dspotless.check.skip=true clean test-compile
mvn -q -Patlas-index -N exec:java@atlas-scip
