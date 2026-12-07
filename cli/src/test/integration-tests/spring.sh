echo "Running spring (spring-boot-cli) integration test"
ide -d install spring

assertThat "${IDE_ROOT}/${TEST_PROJECT_NAME}/software/spring/bin/spring" exists

output=$(ide spring --version)
assertThat "$output" contains 'Spring CLI v[0-9]'
