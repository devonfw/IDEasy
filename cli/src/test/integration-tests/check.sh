echo "Running check integration test"

# ide check works on the current working directory, so the test uses controlled temporary repositories inside the
# throwaway test instance (IDE_ROOT) - a plain .git directory is enough for ide check to find the repository root,
# no git command is executed. All temporary state is cleaned up before the test ends.
CHECK_TEST_DIR="${IDE_ROOT}/check-integ-test"
rm -rf "${CHECK_TEST_DIR}"

# a directory that is not part of a git repository is reported, but the check does not fail
mkdir -p "${CHECK_TEST_DIR}/not-a-repo"
cd "${CHECK_TEST_DIR}/not-a-repo" || exit 1
output=$(ide --batch check 2>&1)
assertThat "$output" contains "does not seem to be a git repository"

# a repository without a .gitignore reports the issue and fails
mkdir -p "${CHECK_TEST_DIR}/missing-gitignore/.git"
cd "${CHECK_TEST_DIR}/missing-gitignore" || exit 1
output=$(ide --batch check 2>&1) || true
assertThat "$output" contains "No .gitignore found in repository root."

# the issue can be fixed by 'ide check --fix' which creates the .gitignore with the expected rules ...
# (assertions are anchored to the full line, as the assertion is a grep pattern and '.' would otherwise match any char)
output=$(ide --batch check --fix 2>&1)
assertThat "$output" contains "Fixed:"
assertThat "$(cat "${CHECK_TEST_DIR}/missing-gitignore/.gitignore")" contains '^\.\*$'
assertThat "$(cat "${CHECK_TEST_DIR}/missing-gitignore/.gitignore")" contains '^!\.gitignore$'
# ... so the check passes now
output=$(ide --batch check 2>&1)
assertThat "$output" contains "No issues found."

# a repository with a proper .gitignore passes the check
mkdir -p "${CHECK_TEST_DIR}/ok/.git"
printf '.*\n!.gitignore\n' > "${CHECK_TEST_DIR}/ok/.gitignore"
cd "${CHECK_TEST_DIR}/ok" || exit 1
output=$(ide --batch check 2>&1)
assertThat "$output" contains "No issues found."

# clean up the temporary repositories and restore the working directory of the other tests
cd "${IDE_ROOT}/${TEST_PROJECT_NAME}" || exit 1
rm -rf "${CHECK_TEST_DIR}"
