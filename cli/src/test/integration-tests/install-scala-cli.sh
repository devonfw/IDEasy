echo "Running install scala-cli integration test"
ide -d install scala-cli

scala_cli_binary="scala-cli"
if doIsWindows
then
  scala_cli_binary="scala-cli.exe"
fi

assertThat "${IDE_ROOT}/${TEST_PROJECT_NAME}/software/scala-cli/.ide.software.version" exists
assertThat "${IDE_ROOT}/${TEST_PROJECT_NAME}/software/scala-cli/${scala_cli_binary}" exists

# the commandlet is a command-wrapper: ensure it actually executes the installed binary and forwards its arguments
ide scala-cli --version
assertThat $? equals 0
