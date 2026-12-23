echo "Running install helidon integration test"

HELIDON_VERSION="4.0.31"

# Pin a fixed helidon version by seeding the urls repository with the official Maven Central
# release of the Helidon CLI. The integration test project does not ship tool definitions, so
# without this seed "ide install helidon" would have to discover the version online. The seed is
# written below the (possibly linked) urls repository; a leftover from an interrupted run is
# removed first so the test stays deterministic.
rm -rf "${IDE_ROOT:?}/_ide/urls/helidon/helidon/${HELIDON_VERSION}"
mkdir -p "${IDE_ROOT}/_ide/urls/helidon/helidon/${HELIDON_VERSION}"
echo "https://repo1.maven.org/maven2/io/helidon/build-tools/cli/helidon-cli-impl/${HELIDON_VERSION}/helidon-cli-impl-${HELIDON_VERSION}.zip" \
  > "${IDE_ROOT}/_ide/urls/helidon/helidon/${HELIDON_VERSION}/urls"

# -f (force) is required because helidon 4.0.31 is affected by known CVEs and no alternative
# version resolves them; without it, the batch install aborts at the interactive version prompt.
ide -b -f install helidon

assertThat "${IDE_ROOT}/${TEST_PROJECT_NAME}/software/helidon/bin/helidon" exists
assertThat "$(cat "${IDE_ROOT}/${TEST_PROJECT_NAME}/software/helidon/.ide.software.version")" contains "${HELIDON_VERSION}"

# The commandlet passes all arguments to the helidon binary, so the real CLI's version output
# confirms the installation is functional (not just extracted).
output=$(ide -b helidon --version)
assertThat "$output" contains "build.version"
assertThat "$output" contains "${HELIDON_VERSION}"

# Cleanup: the test downloads real bytes, so remove the installation again.
rm -rf "${IDE_ROOT:?}/${TEST_PROJECT_NAME}/software/helidon"
rm -rf "${IDE_ROOT:?}/_ide/software/default/helidon"
rm -rf "${IDE_ROOT:?}/_ide/urls/helidon"