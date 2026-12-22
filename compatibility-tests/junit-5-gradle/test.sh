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

echo "=========================================="
echo "JUnit 5 Gradle with Markdown"
echo "=========================================="

# Ensure JAVA_HOME points to Java 21 for Gradle daemon
if [ -z "$JAVA_HOME" ] || ! "$JAVA_HOME/bin/java" -version 2>&1 | grep -q "version \"21"; then
    if command -v /usr/libexec/java_home &> /dev/null; then
        # macOS
        export JAVA_HOME=$(/usr/libexec/java_home -v 21 2>/dev/null || /usr/libexec/java_home -v 21.0 2>/dev/null)
    elif [ -d "/usr/lib/jvm/temurin-21-jdk-amd64" ]; then
        # Linux (Temurin on CI)
        export JAVA_HOME=/usr/lib/jvm/temurin-21-jdk-amd64
    elif [ -d "/usr/lib/jvm/java-21-openjdk-amd64" ]; then
        # Linux (OpenJDK)
        export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
    fi
fi

# ==================================================================
# Pass 1: Convention fallback (build/junit-jupiter)
# ==================================================================
echo -e "\n--- Pass 1: Convention fallback ---"

# Step 1: Run tests (with intentional failures)
echo -e "\n${YELLOW}[1/9] Running tests (convention fallback)...${NC}"
./gradlew --console=plain clean test
echo -e "${GREEN}✓ Tests completed${NC}"

# Step 2: Validate YAML generation
echo -e "\n${YELLOW}[2/9] Validating YAML generation at build/junit-jupiter...${NC}"
validate_yaml_files "build/junit-jupiter" 10
validate_status "build/junit-jupiter" "disabledTest" "skipped" "This test is disabled"
python3 "$SCRIPT_DIR/../verify-parallel-publication.py" "build/junit-jupiter" "build/test-results/test"
echo -e "${GREEN}✓ YAML files generated${NC}"

# Step 3: Generate Markdown
echo -e "\n${YELLOW}[3/9] Generating Markdown reports...${NC}"
./gradlew --console=plain reportTableTests
echo -e "${GREEN}✓ Markdown generation completed${NC}"

# Step 4: Validate Markdown generation
echo -e "\n${YELLOW}[4/9] Validating Markdown generation...${NC}"
validate_output_files "build/generated-docs/tabletest" "*.md" "Markdown" 11
echo -e "${GREEN}✓ Markdown files generated${NC}"

# Step 5: Verify custom expectation pattern in YAML
echo -e "\n${YELLOW}[5/9] Verifying custom expectation pattern...${NC}"
# Find the method-level YAML file for CustomExpectationPatternTest (contains "headers")
YAML_FILE=$(find build/junit-jupiter -path "*CustomExpectationPatternTest*" -name "*.yaml" -exec grep -l '"headers"' {} \; | head -1)
if [ -z "$YAML_FILE" ]; then
    echo -e "${RED}✗ Custom expectation pattern YAML file not found${NC}"
    exit 1
fi

# Check that "Expected Result" column has expectation role in YAML
if grep -q '"expectation"' "$YAML_FILE" && grep -q '"Expected Result"' "$YAML_FILE"; then
    echo -e "${GREEN}✓ Custom expectation pattern captured in YAML${NC}"
else
    echo -e "${RED}✗ Custom expectation pattern not found in YAML${NC}"
    echo "YAML content:"
    cat "$YAML_FILE"
    exit 1
fi

# ==================================================================
# Pass 2: jvmArgumentProviders output dir
# ==================================================================
echo -e "\n--- Pass 2: jvmArgumentProviders output dir ---"

# Step 6: Run tests (with intentional failures)
echo -e "\n${YELLOW}[6/9] Running tests (custom output dir)...${NC}"
./gradlew --console=plain clean test -PjunitOutputDir=build/custom-reports
echo -e "${GREEN}✓ Tests completed${NC}"

# Step 7: Validate YAML generation
echo -e "\n${YELLOW}[7/9] Validating YAML generation at build/custom-reports...${NC}"
validate_yaml_files "build/custom-reports" 10
validate_status "build/custom-reports" "disabledTest" "skipped" "This test is disabled"
python3 "$SCRIPT_DIR/../verify-parallel-publication.py" "build/custom-reports" "build/test-results/test"
echo -e "${GREEN}✓ YAML files generated${NC}"

# Step 8: Generate Markdown
echo -e "\n${YELLOW}[8/9] Generating Markdown reports (jvmArgumentProviders)...${NC}"
./gradlew --console=plain reportTableTests -PjunitOutputDir=build/custom-reports
echo -e "${GREEN}✓ Markdown generation completed${NC}"

# Step 9: Validate Markdown generation
echo -e "\n${YELLOW}[9/9] Validating Markdown generation...${NC}"
validate_output_files "build/generated-docs/tabletest" "*.md" "Markdown" 11
echo -e "${GREEN}✓ Markdown files generated${NC}"

# ==================================================================
# Spec metadata: tabletest-reporter.yaml discovered from projectDir
# and applied to the just-generated report
# ==================================================================
echo -e "\n--- Spec metadata (tabletest-reporter.yaml) ---"
echo -e "\n${YELLOW}Validating spec title, intro, retitle and feature order...${NC}"
validate_spec_metadata "build/generated-docs/tabletest/index.md" "JUnit 5 Gradle Compatibility Spec"
echo -e "${GREEN}✓ Spec metadata applied${NC}"

echo -e "\n${YELLOW}Validating publish selection (exclude, subtree, include override)...${NC}"
validate_publish_selection "build/generated-docs/tabletest"
echo -e "${GREEN}✓ Publish selection applied${NC}"

echo -e "\n=========================================="
echo -e "${GREEN}SUCCESS: All verification steps passed${NC}"
echo -e "=========================================="
