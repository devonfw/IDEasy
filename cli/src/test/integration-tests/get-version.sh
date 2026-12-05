echo "Running get-version and list-versions integration test"

# mvn is installed by 'ide create' (part of the default IDE_TOOLS) while the default settings do not configure
# MVN_VERSION (configured version is '*'). All assertions below are offline-safe (no downloads are triggered, the
# urls data is already on disk). The concrete installed maven version tracks the latest stable release and is thus
# volatile, so instead of pinning it the test asserts the *behavior*: for an installed tool the default (no-flag)
# get-version returns the installed version, which equals the explicit --installed value and is a concrete version
# (not the '*' wildcard).
output=$(ide --batch get-version mvn)
assertThat "$output" equals "$(ide --batch get-version mvn --installed)"
assertThat "$output" contains '[0-9]'

output=$(ide --batch get-version mvn --configured)
# the default configured version is the wildcard pattern
assertThat "$output" equals "*"

output=$(ide --batch get-version mvn --installed --configured)
# with both flags the installed and configured values are printed as multi-line report
# (the version numbers are omitted from the assertions so a new maven release does not break the test)
assertThat "$output" contains "The installed version for tool mvn is"
assertThat "$output" contains "The configured version for tool mvn is"
# as the configured version (*) does not equal the installed one the matching installation command is suggested
assertThat "$output" contains "ide install mvn"

output=$(ide --batch get-version eclipse --installed 2>&1) || true
# requesting the installed version of a tool that is not installed is an error (the error message itself is
# written to the log file only, so the stable console signal is the wrapper's failure line)
assertThat "$output" contains "Error: IDEasy failed with exit code 1"

output=$(ide --batch get-version eclipse --installed --configured)
# with both flags a missing installation is reported instead of failing
assertThat "$output" contains "No installation of tool eclipse was found."
assertThat "$output" contains "The configured version for tool eclipse is"
assertThat "$output" contains "ide install eclipse"

output=$(ide --batch list-versions mvn)
# maven's version list is read from the local urls data; these are old stable versions and thus not volatile
# (the latest entries of the list change over time and are deliberately not asserted)
assertThat "$output" contains '^3\.1\.0$'
assertThat "$output" contains '^3\.6\.3$'
assertThat "$output" contains '^3\.9\.4$'
assertThat "$output" contains '^3\.9\.9$'
