#!/bin/bash

set -e

# Source common test functions
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$SCRIPT_DIR/../test-common.sh"

# Color codes for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

PROPERTIES_FILE="src/test/resources/junit-platform.properties"

echo "=========================================="
echo "JUnit 5 Maven with Markdown"
echo "=========================================="

# ==================================================================
# Pass 1: junit-platform.properties with autodetection only
# (demonstrates the simpler, portable approach)
# ==================================================================
echo -e "\n--- Pass 1: junit-platform.properties (autodetection only) ---"

# Step 1: Run tests (with intentional failures)
echo -e "\n${YELLOW}[1/9] Running tests (properties file autodetection)...${NC}"
mvn -B clean test || true
echo -e "${GREEN}✓ Tests completed${NC}"

# Step 2: Validate YAML generation at convention location
echo -e "\n${YELLOW}[2/9] Validating YAML generation at target/junit-jupiter...${NC}"
validate_yaml_files "target/junit-jupiter" 10
validate_status "target/junit-jupiter" "disabledTest" "skipped" "This test is disabled"
python3 "$SCRIPT_DIR/../verify-parallel-publication.py" "target/junit-jupiter" "target/surefire-reports"
echo -e "${GREEN}✓ YAML files generated${NC}"

# Step 3: Generate Markdown
echo -e "\n${YELLOW}[3/9] Generating Markdown reports...${NC}"
mvn -B tabletest-reporter:report
echo -e "${GREEN}✓ Markdown generation completed${NC}"

# Step 4: Validate Markdown generation
echo -e "\n${YELLOW}[4/9] Validating Markdown generation...${NC}"
validate_output_files "target/generated-docs/tabletest" "*.md" "Markdown" 11
echo -e "${GREEN}✓ Markdown files generated${NC}"

# Step 5: Verify custom expectation pattern in YAML
echo -e "\n${YELLOW}[5/9] Verifying custom expectation pattern...${NC}"
YAML_FILE=$(find target/junit-jupiter -path "*CustomExpectationPatternTest*" -name "*.yaml" -exec grep -l '"headers"' {} \; | head -1)
if [ -z "$YAML_FILE" ]; then
    echo -e "${RED}✗ Custom expectation pattern YAML file not found${NC}"
    exit 1
fi

if grep -q '"expectation"' "$YAML_FILE" && grep -q '"Expected Result"' "$YAML_FILE"; then
    echo -e "${GREEN}✓ Custom expectation pattern captured in YAML${NC}"
else
    echo -e "${RED}✗ Custom expectation pattern not found in YAML${NC}"
    echo "YAML content:"
    cat "$YAML_FILE"
    exit 1
fi

# ==================================================================
# Pass 2: junit-platform.properties with custom output dir
# (demonstrates output directory configuration)
# ==================================================================
echo -e "\n--- Pass 2: junit-platform.properties (custom output dir) ---"

# Step 6: Add custom output dir to properties file
echo -e "\n${YELLOW}[6/9] Adding custom output dir to junit-platform.properties...${NC}"
cat > "$PROPERTIES_FILE" << 'EOF'
# Enable JUnit extension autodetection for TableTest Reporter
junit.jupiter.extensions.autodetection.enabled=true
# Custom output directory for YAML reports
junit.platform.reporting.output.dir=target/custom-reports
EOF
echo -e "${GREEN}✓ Properties file updated${NC}"

# Step 7: Re-run tests (clean to remove convention output)
echo -e "\n${YELLOW}[7/9] Running tests (properties file with custom dir)...${NC}"
mvn -B clean test || true
echo -e "${GREEN}✓ Tests completed${NC}"

# Step 8: Validate YAML at custom location
echo -e "\n${YELLOW}[8/9] Validating YAML generation at target/custom-reports...${NC}"
validate_yaml_files "target/custom-reports" 10
validate_status "target/custom-reports" "disabledTest" "skipped" "This test is disabled"
python3 "$SCRIPT_DIR/../verify-parallel-publication.py" "target/custom-reports" "target/surefire-reports"
echo -e "${GREEN}✓ YAML files generated at custom location${NC}"

# Step 9: Generate Markdown (discovers input via properties file)
echo -e "\n${YELLOW}[9/9] Generating Markdown reports (properties file discovery)...${NC}"
mvn -B tabletest-reporter:report
echo -e "${GREEN}✓ Markdown generation completed${NC}"

# Validate Markdown output
validate_output_files "target/generated-docs/tabletest" "*.md" "Markdown" 11
echo -e "${GREEN}✓ Markdown files generated${NC}"

# Restore properties file to original state (autodetection only)
cat > "$PROPERTIES_FILE" << 'EOF'
# Enable JUnit extension autodetection for TableTest Reporter
junit.jupiter.extensions.autodetection.enabled=true
EOF

# ==================================================================
# Spec metadata: tabletest-reporter.yaml discovered from ${project.basedir}
# and applied to the just-generated report
# ==================================================================
echo -e "\n--- Spec metadata (tabletest-reporter.yaml) ---"
echo -e "\n${YELLOW}Validating spec title, intro, retitle and feature order...${NC}"
validate_spec_metadata "target/generated-docs/tabletest/index.md" "JUnit 5 Maven Compatibility Spec"
echo -e "${GREEN}✓ Spec metadata applied${NC}"

echo -e "\n${YELLOW}Validating publish selection (exclude, subtree, include override)...${NC}"
validate_publish_selection "target/generated-docs/tabletest"
echo -e "${GREEN}✓ Publish selection applied${NC}"

echo -e "\n=========================================="
echo -e "${GREEN}SUCCESS: All verification steps passed${NC}"
echo -e "=========================================="
