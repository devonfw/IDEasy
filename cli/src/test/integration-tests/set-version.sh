echo "Running set-version and set-edition integration test"

# set-version/set-edition write the value into the project specific settings (default destination SETTINGS), so the
# test is isolated from the developer's real configuration and offline-safe (the version/edition only has to exist in
# the local urls data, no download is triggered). The pristine settings file is backed up up front and restored at
# the end so later tests (and the user's real config) run against the default settings - restoring via cp/mv is
# portable (unlike 'sed -i', which differs between GNU sed and BSD sed).
SETTINGS_FILE="${IDE_ROOT}/${TEST_PROJECT_NAME}/settings/ide.properties"
SETTINGS_BACKUP="${SETTINGS_FILE}.2686-bak"
# remove a stale backup from a previous interrupted run so the settings directory is left clean
rm -f "${SETTINGS_BACKUP}"
cp "${SETTINGS_FILE}" "${SETTINGS_BACKUP}"

output=$(ide --batch set-version mvn 3.9.9)
assertThat "$output" contains "Version of tool mvn has been set to 3.9.9"
assertThat "$output" contains "MVN_VERSION=3.9.9"
# as the configured version (3.9.9) does not equal the installed one the installation command is suggested
assertThat "$output" contains "ide install mvn"

# the project settings file must now contain the configured version (anchored to the full line, as the assertion is a
# grep pattern that would also match a hypothetical commented out template line like '#MVN_VERSION=*')
assertThat "$(cat "${SETTINGS_FILE}")" contains "^MVN_VERSION=3\.9\.9$"

# read the value back to verify the set was persisted (set -> read -> verify)
output=$(ide --batch get-version mvn --configured)
assertThat "$output" equals "3.9.9"

# set a version that does not exist in the urls data - this must fail with a clear error and must not modify the settings
output=$(ide --batch set-version mvn 999.0.0 2>&1) || true
assertThat "$output" contains "Could not find any version matching"
output=$(ide --batch get-version mvn --configured)
assertThat "$output" equals "3.9.9"

# set-edition writes the edition into the project specific settings (like set-version) - java has the editions 'azul' and 'java'
output=$(ide --batch set-edition java azul)
assertThat "$output" contains "JAVA_EDITION=azul has been set in"
assertThat "$output" contains "ide install java"

assertThat "$(cat "${SETTINGS_FILE}")" contains "^JAVA_EDITION=azul$"

# read the value back to verify the set was persisted (set -> read -> verify)
output=$(ide --batch get-edition java --configured)
assertThat "$output" equals "azul"

# the multi-line report shows the (installed) and (configured) editions as different values
# (asserted without the edition values so a new java release does not break the test)
output=$(ide --batch get-edition java --installed --configured)
assertThat "$output" contains "The installed edition for tool java is"
assertThat "$output" contains "The configured edition for tool java is"

# restore the pristine settings and verify the baseline is back (no MVN_VERSION, java configured edition is 'java')
mv "${SETTINGS_BACKUP}" "${SETTINGS_FILE}"
output=$(ide --batch get-version mvn --configured)
assertThat "$output" equals "*"
output=$(ide --batch get-edition java --configured)
assertThat "$output" equals "java"

# the editions of java are read from the local urls data (stable and offline-safe)
output=$(ide --batch list-editions java)
assertThat "$output" contains "^azul$"
assertThat "$output" contains "^java$"
