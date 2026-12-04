package com.devonfw.tools.ide.process;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.platform.commons.util.ReflectionUtils;

import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.log.IdeLogLevel;

/**
 * Unit tests of {@link ProcessContextImpl}.
 */
class ProcessContextImplTest extends AbstractIdeContextTest {

  private ProcessContextImpl processContextUnderTest;

  private Process processMock;

  private ProcessBuilder mockProcessBuilder;

  private IdeTestContext context;

  @BeforeEach
  void setUp() throws Exception {

    this.mockProcessBuilder = mock(ProcessBuilder.class);
    this.context = newContext(PROJECT_BASIC, null, false);
    this.processContextUnderTest = new ProcessContextImpl(this.context);

    Field field = ReflectionUtils.findFields(ProcessContextImpl.class, f -> f.getName().equals("processBuilder"),
        ReflectionUtils.HierarchyTraversalMode.TOP_DOWN).get(0);

    field.setAccessible(true);
    field.set(this.processContextUnderTest, this.mockProcessBuilder);
    field.setAccessible(false);

    // underTest needs executable
    Field underTestExecutable = ReflectionUtils.findFields(ProcessContextImpl.class,
        f -> f.getName().equals("executable"), ReflectionUtils.HierarchyTraversalMode.TOP_DOWN).get(0);
    underTestExecutable.setAccessible(true);
    underTestExecutable.set(this.processContextUnderTest,
        TEST_PROJECTS.resolve("_ide/software/nonExistingBinaryForTesting"));
    underTestExecutable.setAccessible(false);

    this.processMock = mock(Process.class);
    when(this.mockProcessBuilder.start()).thenReturn(this.processMock);

    when(this.mockProcessBuilder.redirectOutput(ProcessBuilder.Redirect.PIPE)).thenReturn(this.mockProcessBuilder);
    when(this.mockProcessBuilder.redirectError(ProcessBuilder.Redirect.PIPE)).thenReturn(this.mockProcessBuilder);
    when(this.mockProcessBuilder.redirectOutput(ProcessBuilder.Redirect.DISCARD)).thenReturn(this.mockProcessBuilder);
    when(this.mockProcessBuilder.redirectError(ProcessBuilder.Redirect.DISCARD)).thenReturn(this.mockProcessBuilder);
    when(this.mockProcessBuilder.redirectOutput(ProcessBuilder.Redirect.INHERIT)).thenReturn(this.mockProcessBuilder);
    when(this.mockProcessBuilder.redirectError(ProcessBuilder.Redirect.INHERIT)).thenReturn(this.mockProcessBuilder);

  }

  @Test
  void missingExecutableShouldThrowIllegalState() throws Exception {

    // arrange
    String expectedMessage = "Missing executable to run process!";

    Field underTestExecutable = ReflectionUtils.findFields(ProcessContextImpl.class,
        f -> f.getName().equals("executable"), ReflectionUtils.HierarchyTraversalMode.TOP_DOWN).get(0);
    underTestExecutable.setAccessible(true);
    underTestExecutable.set(this.processContextUnderTest, null);
    underTestExecutable.setAccessible(false);

    // act & assert
    Exception exception = assertThrows(IllegalStateException.class, () -> {
      this.processContextUnderTest.run(ProcessMode.DEFAULT);
    });

    String actualMessage = exception.getMessage();

    assertThat(actualMessage).isEqualTo(expectedMessage);
  }

  @Test
  void onSuccessfulProcessStartReturnSuccessResult() throws Exception {

    // arrange

    when(this.processMock.waitFor()).thenReturn(ProcessResult.SUCCESS);

    // act
    ProcessResult result = this.processContextUnderTest.run(ProcessMode.DEFAULT);

    // assert
    verify(this.mockProcessBuilder).redirectOutput(
        (ProcessBuilder.Redirect) argThat(arg -> arg.equals(ProcessBuilder.Redirect.INHERIT)));

    verify(this.mockProcessBuilder).redirectError(
        (ProcessBuilder.Redirect) argThat(arg -> arg.equals(ProcessBuilder.Redirect.INHERIT)));
    assertThat(result.isSuccessful()).isTrue();

  }

  @Test
  void enablingCaptureShouldRedirectAndCaptureStreamsCorrectly() throws Exception {

    // arrange
    when(this.processMock.waitFor()).thenReturn(ProcessResult.SUCCESS);
    String outputText = "hello world";
    String errorText = "error";

    try (InputStream outputStream = new ByteArrayInputStream(outputText.getBytes());
        InputStream errorStream = new ByteArrayInputStream(errorText.getBytes())) {

      when(this.processMock.getInputStream()).thenReturn(outputStream);

      when(this.processMock.getErrorStream()).thenReturn(errorStream);

      // act
      ProcessResult result = this.processContextUnderTest.run(ProcessMode.DEFAULT_CAPTURE);

      // assert
      verify(this.mockProcessBuilder).redirectOutput(
          (ProcessBuilder.Redirect) argThat(arg -> arg.equals(ProcessBuilder.Redirect.PIPE)));

      verify(this.mockProcessBuilder).redirectError(
          (ProcessBuilder.Redirect) argThat(arg -> arg.equals(ProcessBuilder.Redirect.PIPE)));

      assertThat(outputText).isEqualTo(result.getOut().get(0));
      assertThat(errorText).isEqualTo(result.getErr().get(0));
    }
  }

  @ParameterizedTest
  @EnumSource(value = ProcessMode.class, names = { "BACKGROUND", "BACKGROUND_SILENT", "BACKGROUND_NEW_WINDOW" })
  void enablingBackgroundProcessShouldNotBeAwaitedAndShouldNotPassStreams(ProcessMode processMode)
      throws Exception {

    // arrange
    when(this.processMock.waitFor()).thenReturn(ProcessResult.SUCCESS);

    // act
    ProcessResult result = this.processContextUnderTest.run(processMode);

    // assert
    if (processMode == ProcessMode.BACKGROUND) {
      verify(this.mockProcessBuilder).redirectOutput(
          (ProcessBuilder.Redirect) argThat(arg -> arg.equals(ProcessBuilder.Redirect.INHERIT)));

      verify(this.mockProcessBuilder).redirectError(
          (ProcessBuilder.Redirect) argThat(arg -> arg.equals(ProcessBuilder.Redirect.INHERIT)));
    } else if (processMode == ProcessMode.BACKGROUND_SILENT || processMode == ProcessMode.BACKGROUND_NEW_WINDOW) {
      verify(this.mockProcessBuilder).redirectOutput(
          (ProcessBuilder.Redirect) argThat(arg -> arg.equals(ProcessBuilder.Redirect.DISCARD)));

      verify(this.mockProcessBuilder).redirectError(
          (ProcessBuilder.Redirect) argThat(arg -> arg.equals(ProcessBuilder.Redirect.DISCARD)));
    }

    verify(this.processMock, never()).waitFor();

    assertThat(result.getOut()).isEmpty();
    assertThat(result.getErr()).isEmpty();

  }

  @Test
  void unsuccessfulProcessShouldThrowIllegalState() throws Exception {

    // arrange
    when(this.processMock.waitFor()).thenReturn(ProcessResult.TOOL_NOT_INSTALLED);

    this.processContextUnderTest.errorHandling(ProcessErrorHandling.THROW_ERR);

    // act & assert
    assertThrows(IllegalStateException.class, () -> {
      this.processContextUnderTest.run(ProcessMode.DEFAULT_CAPTURE);
    });

  }

  @ParameterizedTest
  @EnumSource(value = ProcessErrorHandling.class, names = { "LOG_WARNING", "LOG_ERROR" })
  void processWarningAndErrorShouldBeLogged(ProcessErrorHandling processErrorHandling) throws Exception {

    // arrange
    when(this.processMock.waitFor()).thenReturn(ProcessResult.TOOL_NOT_INSTALLED);
    this.processContextUnderTest.errorHandling(processErrorHandling);
    String expectedMessage = "failed with exit code 4!";
    // act
    this.processContextUnderTest.run(ProcessMode.DEFAULT);

    // assert
    IdeLogLevel level = convertToIdeLogLevel(processErrorHandling);
    assertThat(this.context).log(level).hasMessageContaining(expectedMessage);
  }

  @Test
  void enablingCaptureShouldRedirectAndCaptureStreamsWithErrorsCorrectly() {
    // arrange
    IdeTestContext context = newContext(PROJECT_BASIC, null, false);

    // act
    IllegalStateException thrown = assertThrows(IllegalStateException.class,
        () -> context.newProcess().executable(TEST_RESOURCES.resolve("process-context").resolve("dotnet.sh")).run());

    // assert
    assertThat(thrown.getMessage()).contains("failed with exit code 2");
    assertThat(context).log(IdeLogLevel.ERROR).hasMessageContaining("content to stdout");
    assertThat(context).log(IdeLogLevel.ERROR).hasMessageContaining("more content to stdout");
    assertThat(context).log(IdeLogLevel.ERROR).hasMessageContaining("error message to stderr");
    assertThat(context).log(IdeLogLevel.ERROR).hasMessageContaining("another error message to stderr");
  }

  @Test
  void defaultCaptureShouldCaptureStreamsWithCorrectOrder() {
    // arrange
    IdeTestContext context = newContext(PROJECT_BASIC, null, false);

    // act
    context.newProcess().executable(TEST_RESOURCES.resolve("process-context").resolve("log-order.sh")).run();

    // assert
    assertThat(context).log(IdeLogLevel.INFO).hasEntries("out1", "err1", "out2", "err2");
  }

  private IdeLogLevel convertToIdeLogLevel(ProcessErrorHandling processErrorHandling) {

    return switch (processErrorHandling) {
      case NONE, THROW_ERR, THROW_CLI -> null;
      case LOG_WARNING -> IdeLogLevel.WARNING;
      case LOG_ERROR -> IdeLogLevel.ERROR;
    };
  }

  @Test
  void exportEnvVarShouldBeAddedToProcessEnvironment() {

    // arrange
    java.util.Map<String, String> env = new java.util.HashMap<>();
    when(this.mockProcessBuilder.environment()).thenReturn(env);

    // act
    this.processContextUnderTest.withEnvVar("TEST_VAR", "test-value", VariableScope.EXPORT);

    // assert
    assertThat(env).containsEntry("TEST_VAR", "test-value");
  }

  @Test
  void localEnvVarShouldNotBeAddedToProcessEnvironment() {

    // arrange
    java.util.Map<String, String> env = new java.util.HashMap<>();
    when(this.mockProcessBuilder.environment()).thenReturn(env);

    // act
    this.processContextUnderTest.withEnvVar("TEST_VAR", "test-value", VariableScope.LOCAL);

    // assert
    assertThat(env).doesNotContainKey("TEST_VAR");
  }

  /**
   * Verifies the {@link VariableScope#EXPORT_ENV_ONLY} semantics that underpin the fix for #2544: such a variable is exported to the shell (and thus
   * inherited into this process environment) but must be <b>removed</b> from the {@link ProcessContext} so that it does not leak into a tool that does
   * not use it (e.g. the docker installation process inheriting {@code npm_config_prefix}).
   */
  @Test
  void environmentOnlyExportedEnvVarShouldBeRemovedFromProcessEnvironment() {

    // arrange
    java.util.Map<String, String> env = new java.util.HashMap<>();
    env.put("TEST_VAR", "inherited-from-shell");
    when(this.mockProcessBuilder.environment()).thenReturn(env);

    // act
    this.processContextUnderTest.withEnvVar("TEST_VAR", "inherited-from-shell", VariableScope.EXPORT_ENV_ONLY);

    // assert - the inherited value is dropped so it does not leak into the process
    assertThat(env).doesNotContainKey("TEST_VAR");
  }

  @Test
  void removeEnvVarShouldRemoveVariableFromProcessEnvironment() {

    // arrange
    java.util.Map<String, String> env = new java.util.HashMap<>();
    env.put("ANTHROPIC_API_KEY", "leaked-value");
    env.put("KEEP_ME", "stays");
    when(this.mockProcessBuilder.environment()).thenReturn(env);

    // act
    this.processContextUnderTest.removeEnvVar("ANTHROPIC_API_KEY");

    // assert
    assertThat(env).doesNotContainKey("ANTHROPIC_API_KEY");
    assertThat(env).containsEntry("KEEP_ME", "stays");
  }

  @Test
  void testModifyArgumentsOnBackgroundProcessWithBackgroundMode() throws Exception {

    // This test verifies that modifyArgumentsOnBackgroundProcess works correctly
    // with background process modes (it should not throw an exception or fail an assert)

    // arrange
    when(this.processMock.waitFor()).thenReturn(ProcessResult.SUCCESS);

    // act & assert - this should not throw any exception
    ProcessResult result = this.processContextUnderTest.run(ProcessMode.BACKGROUND);

    // verify the result is successful
    assertThat(result.isSuccessful()).isTrue();
  }

  /**
   * Verify that {@code windowsQuote} rejects an argument containing a double quote. The guard throws so a double quote cannot be injected into the
   * {@code start "" cmd.exe /k "..."} command line (which would break out of the quoting and allow command injection).
   */
  @Test
  void windowsQuoteShouldThrowOnArgumentContainingDoubleQuote() throws Exception {

    // act & assert
    IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class, () -> {
      invokeWindowsQuote("normal\"evil");
    });

    assertThat(thrown.getMessage()).contains("must not contain a double quote character");
  }

  /**
   * Verify that {@code windowsQuote} escapes the special {@code cmd.exe} metacharacters ({@code ^ & | > < %}) and surrounds the value with double quotes, so
   * the argument is passed through as a single literal token.
   */
  @Test
  void windowsQuoteShouldEscapeCommandInjectionCharactersAndWrapInDoubleQuotes() throws Exception {

    // act
    String result = invokeWindowsQuote("echo hi & rm /s | x < y > z %VAR% ^caret");

    // assert
    assertThat(result).isEqualTo("\"echo hi ^& rm /s ^| x ^< y ^> z %%VAR%% ^^caret\"");
  }

  /**
   * Invoke the private {@code windowsQuote} method via reflection.
   *
   * @param value the value to quote
   * @return the quoted value
   */
  private String invokeWindowsQuote(String value) throws Exception {

    Method method = ReflectionUtils.findMethod(ProcessContextImpl.class, "windowsQuote", String.class).get();
    method.setAccessible(true);
    try {
      return (String) method.invoke(this.processContextUnderTest, value);
    } catch (InvocationTargetException e) {
      // Unwrap so the actual cause (e.g. IllegalArgumentException) is what gets asserted on
      if (e.getCause() instanceof RuntimeException re) {
        throw re;
      }
      throw e;
    } finally {
      method.setAccessible(false);
    }
  }

  /**
   * Verify that the log message of a failing process contains the explicitly set working directory.
   */
  @Test
  void failingProcessShouldIncludeWorkingDirectoryInLogMessage() throws InterruptedException {
    Path workingDirectory = Path.of("/opt/my-repo");
    when(this.processMock.waitFor()).thenReturn(ProcessResult.TOOL_NOT_INSTALLED);
    this.processContextUnderTest.errorHandling(ProcessErrorHandling.LOG_WARNING);
    this.processContextUnderTest.directory(workingDirectory);

    this.processContextUnderTest.run(ProcessMode.DEFAULT);

    assertThat(this.context).log(IdeLogLevel.WARNING).hasMessageContaining("Running command");
    assertThat(this.context).log(IdeLogLevel.WARNING).hasMessageContaining("in '" + workingDirectory + "'");
  }
}
