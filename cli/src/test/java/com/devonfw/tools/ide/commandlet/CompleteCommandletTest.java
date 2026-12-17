package com.devonfw.tools.ide.commandlet;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.log.IdeLogLevel;

/**
 * Test of {@link CompleteCommandlet}.
 */
class CompleteCommandletTest extends AbstractIdeContextTest {

  private static final String PROJECT = "basic";

  /** The hint {@link CompleteCommandlet} appends to its completion warnings. */
  private static final String CONTINUATION_HINT = "Press Ctrl-C to clear the current input line and continue.";

  private ByteArrayOutputStream out;

  private ByteArrayOutputStream err;

  private PrintStream originalOut;

  private PrintStream originalErr;

  /**
   * Replaces {@link System#out} and {@link System#err} with capturable streams before each test, because the {@code complete} commandlet writes its
   * suggestions to stdout and its completion warnings to stderr (see <a href=
   * "https://github.com/devonfw/IDEasy/issues/2915">#2915</a>).
   */
  @BeforeEach
  void redirectSystemStreams() {

    this.originalOut = System.out;
    this.originalErr = System.err;
    this.out = new ByteArrayOutputStream();
    this.err = new ByteArrayOutputStream();
    System.setOut(new PrintStream(this.out, true, StandardCharsets.UTF_8));
    System.setErr(new PrintStream(this.err, true, StandardCharsets.UTF_8));
  }

  /** Restores the original {@link System#out} and {@link System#err} after each test. */
  @AfterEach
  void restoreSystemStreams() {

    System.setOut(this.originalOut);
    System.setErr(this.originalErr);
  }

  /**
   * @return the text written to {@link System#out} since {@link #redirectSystemStreams()}.
   */
  private String capturedStdout() {

    return this.out.toString(StandardCharsets.UTF_8);
  }

  /**
   * @return the text written to {@link System#err} since {@link #redirectSystemStreams()}.
   */
  private String capturedStderr() {

    return this.err.toString(StandardCharsets.UTF_8);
  }

  /** Test of {@link CompleteCommandlet} run: the suggestions must be written to stdout. */
  @Test
  void testCompleteWritesCandidatesToStdout() {

    // arrange
    IdeTestContext context = newContext(PROJECT);
    CompleteCommandlet complete = context.getCommandletManager().getCommandlet(CompleteCommandlet.class);
    complete.args.setValueAsString("", context);

    // act
    complete.run();

    // assert - the top-level candidates are offered on stdout, one per line
    assertThat(capturedStdout()).contains("install").contains("version");
  }

  /**
   * Test of {@link CompleteCommandlet} run: a completion warning must be written to <em>stderr</em> and must not pollute the suggestions on stdout. The
   * stdout is what the shell turns into completion candidates, so a warning there would show up as a bogus suggestion. See <a href=
   * "https://github.com/devonfw/IDEasy/issues/2915">#2915</a>.
   */
  @Test
  void testCompletionWarningGoesToStderrNotStdout() {

    // arrange - colors disabled so the assertion covers the message and its layout, not the ANSI escape codes
    IdeTestContext context = newContext(PROJECT);
    context.getStartContext().setNoColorsMode(true);
    CompleteCommandlet complete = context.getCommandletManager().getCommandlet(CompleteCommandlet.class);
    complete.args.setValueAsString("", context);
    context.addCompletionWarning("some dependency is missing");

    // act
    complete.run();

    // assert - the warning reaches stderr on a fresh line, followed by the hint how to continue, and stays out of the stdout suggestions
    assertThat(capturedStderr()).isEqualTo("\nsome dependency is missing\n" + CONTINUATION_HINT + "\n");
    assertThat(capturedStdout()).doesNotContain("some dependency is missing");
  }

  /**
   * Test of {@link CompleteCommandlet} run: a completion warning is highlighted as a warning when colors are enabled.
   */
  @Test
  void testCompletionWarningIsColoredAsWarning() {

    // arrange - colors enabled (the default), so the warning carries the WARNING color codes
    IdeTestContext context = newContext(PROJECT);
    context.getStartContext().setNoColorsMode(false);
    CompleteCommandlet complete = context.getCommandletManager().getCommandlet(CompleteCommandlet.class);
    complete.args.setValueAsString("", context);
    context.addCompletionWarning("some dependency is missing");

    // act
    complete.run();

    // assert
    assertThat(capturedStderr()).startsWith("\n" + IdeLogLevel.WARNING.getStartColor() + "some dependency is missing"
        + IdeLogLevel.WARNING.getEndColor() + "\n");
  }

  /**
   * Test of {@link CompleteCommandlet} run: no warning means no output on stderr at all, so the normal completion stays indistinguishable from before.
   */
  @Test
  void testNoCompletionWarningMeansNoStderr() {

    // arrange
    IdeTestContext context = newContext(PROJECT);
    CompleteCommandlet complete = context.getCommandletManager().getCommandlet(CompleteCommandlet.class);
    complete.args.setValueAsString("", context);

    // act
    complete.run();

    // assert
    assertThat(capturedStderr()).isEmpty();
  }

  /**
   * Test of {@link CompleteCommandlet} run: the collected warnings are drained, so a second run cannot repeat them.
   */
  @Test
  void testCompletionWarningsAreDrainedByCommandlet() {

    // arrange
    IdeTestContext context = newContext(PROJECT);
    CompleteCommandlet complete = context.getCommandletManager().getCommandlet(CompleteCommandlet.class);
    complete.args.setValueAsString("", context);
    context.addCompletionWarning("first warning");

    // act
    complete.run();
    complete.run();

    // assert - only the first run reports the warning
    assertThat(capturedStderr()).contains("first warning");
    assertThat(context.drainCompletionWarnings()).isEmpty();
  }
}
