# Development Scripts

## Git Hooks

### Installation

```bash
bash scripts/install-git-hooks.sh
```

### What the hooks do

**Pre-commit hook** (runs on `git commit`):
- Syncs beads changes
- Build and run unit tests (`mvn clean install`)
- Takes ~10 seconds

**Pre-push hook** (runs on `git push`):
- Syncs beads changes
- Runs full compatibility test suite
- Takes ~30 seconds

### Skipping hooks

If you need to skip the hooks temporarily:

```bash
# Skip pre-commit
git commit --no-verify

# Skip pre-push
git push --no-verify
```

**Note:** Only skip hooks if you're certain your changes don't break anything. CI will still catch issues.

### Manual testing

To run compatibility tests manually:

```bash
cd compatibility-tests
bash run-tests.sh
```

To test a specific compatibility project:

```bash
cd compatibility-tests/spring-boot-latest
bash test.sh
```

## Spec fixtures

`scripts/sync-fixtures.sh 0.1.0` copies the fixtures of version 0.1.0 of `tabletest-spec` into
the test resources. A `SPEC_VERSION` file beside each copy names the spec version of the copy.

For work on a change of the spec, `TABLETEST_SPEC=../tabletest-spec scripts/sync-fixtures.sh`
copies from a checkout. `SPEC_VERSION` then names the commit of the checkout.

| Fixtures | Copy | Run by |
|---|---|---|
| slug | `tabletest-reporter-junit/src/test/resources/spec-fixtures/slug/` | `SlugFixturesTest` |
| report-write | `tabletest-reporter-junit/src/test/resources/spec-fixtures/report-write/` | `ReportWriteFixturesTest` |
| report-read | `tabletest-reporter-core/src/test/resources/spec-fixtures/report-read/` | `ReportReadFixturesTest` |

## What your work changed

```bash
scripts/what-changed.sh            # compares your files with the commit where your work left origin/main
scripts/what-changed.sh 1a2b3c4    # compares with another commit
```

The script makes the page *What changed*: the new, changed and removed rows of every table, and what
the old code gave for them. It takes the old code from git and runs your tests on it, which takes
about 25 seconds. The page is in `.what-changed`, which git ignores.

Your tests must compile with the old code. Where they do not, the script says so. Then keep the
results of a run while your new test fails:

```bash
scripts/what-changed.sh keep -Dtest=PassFailRollupTest
```
