echo "Running completion-warning integration test"

# The 'complete' commandlet writes its suggestions to stdout, which the shell consumes as the completion
# candidates. Warnings therefore have to go to stderr, otherwise they would show up as bogus candidates
# (see https://github.com/devonfw/IDEasy/issues/2915). This test verifies both streams separately for the
# case the issue is about: auto-completing Python versions without 'uv' being installed.
#
# 'uv' is a dependency of python, so a project without it installed cannot resolve any concrete Python
# version and only offers the wildcard patterns - the exact situation a user hits before 'ide install uv'.

# capture stdout and stderr in separate files: a command substitution would merge the two streams and the
# stderr assertions would pass although the warning had leaked into the suggestions.
stdout_file="$(mktemp)"
stderr_file="$(mktemp)"
ide complete install python 3. >"${stdout_file}" 2>"${stderr_file}"

output=$(cat "${stdout_file}")
stderr_output=$(cat "${stderr_file}")

# the wildcard patterns are still suggested although no concrete version can be resolved
assertThat "$output" contains '^3\.\*$'
assertThat "$output" contains '^3\.\*!$'

# the user is told why nothing better is suggested and what to do about it
assertThat "$stderr_output" contains "needs 'uv', which is not installed"
assertThat "$stderr_output" contains "ide install uv"

# the warning must not leak into the suggestions consumed by the shell. assertThat cannot express a
# negation, so this is checked directly.
if echo "${output}" | grep -q "uv"; then
  doError "The completion warning leaked into the stdout suggestions"
  integration_test_result=1
fi

# the hint how to continue is printed after the warning, because the output desynchronizes the line editor
# of the calling shell
assertThat "$stderr_output" contains "Press Ctrl-C"

rm -f "${stdout_file}" "${stderr_file}"