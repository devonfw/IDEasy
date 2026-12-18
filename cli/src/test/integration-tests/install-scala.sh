echo "Running install scala integration test"
ide -d install scala

# the tool is named "scala" but the underlying binary keeps its upstream name "scala-cli"
scala_binary="scala-cli"
if doIsWindows
then
  scala_binary="scala-cli.exe"
fi

assertThat "${IDE_ROOT}/${TEST_PROJECT_NAME}/software/scala/.ide.software.version" exists
assertThat "${IDE_ROOT}/${TEST_PROJECT_NAME}/software/scala/${scala_binary}" exists

# the commandlet is a command-wrapper: ensure it actually executes the installed binary and forwards its arguments
ide scala --version
assertThat $? equals 0
