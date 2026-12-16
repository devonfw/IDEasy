package com.devonfw.tools.ide.tool.scalacli;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.cli.CliArguments;
import com.devonfw.tools.ide.common.Tag;
import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.os.SystemInfoMock;

/**
 * Test of {@link ScalaCli}.
 */
class ScalaCliTest extends AbstractIdeContextTest {

  private static final String SCALA_CLI_NAME = "scala";

  private static final String SCALA_CLI_PROJECT = "scala-cli";

  private static final String SCALA_CLI_VERSION = "1.17.1";

  @Test
  void testScalaCliNameAndTag() {

    ScalaCli scalaCli = new ScalaCli(newContext(SCALA_CLI_PROJECT));

    assertThat(scalaCli.getName()).isEqualTo(SCALA_CLI_NAME);
    assertThat(scalaCli.getTags()).containsExactly(Tag.SCALA);
  }

  @Test
  void testScalaCliInstallSucceedsViaLocalRepository() {

    IdeTestContext context = newContext(SCALA_CLI_PROJECT);
    ScalaCli scalaCli = new ScalaCli(context);

    scalaCli.install();

    assertInstalled(context);
  }

  /**
   * Tests that the {@code ide install scala} command resolves the tool by its (renamed) exact name {@code scala} via the commandlet name map — not the old
   * {@code scala-cli} — and installs it.
   */
  @Test
  void testScalaCliInstallViaCommandDispatchResolvesTheScalaName() {

    IdeTestContext context = newContext(SCALA_CLI_PROJECT);

    // act - a real CLI launch exactly like `ide install scala`
    int exitCode = context.run(new CliArguments("install", "scala"));

    // assert
    assertThat(exitCode).isEqualTo(0);
    assertInstalled(context);
  }

  /**
   * Tests that the old command word {@code scala-cli} (used before the rename to {@code scala}) is no longer dispatched to the {@link ScalaCli}
   * commandlet. Instead it is reported as an unknown command, the user is pointed at the new name {@code scala}, and nothing is installed under the old
   * name. This guards against the old word silently being revived (e.g. by an accidental alias or a stale keyword registration).
   */
  @Test
  void testScalaCliOldCommandWordIsNotDispatched() {

    IdeTestContext context = newContext(SCALA_CLI_PROJECT);

    // act - the old command word "scala-cli" no longer exists after the rename to "scala"
    int exitCode = context.run(new CliArguments("scala-cli"));

    // assert - the old word is rejected (not dispatched to ScalaCli) and the user is redirected to the new name
    assertThat(exitCode).isEqualTo(1);
    assertThat(context).log().hasMessageContaining("Unknown command \"scala-cli\"");
    assertThat(context).log().hasMessageContaining("Did you mean \"scala\"?");
    // and nothing was installed under the old name
    assertThat(context.getSoftwarePath().resolve("scala-cli")).doesNotExist();
  }

  /**
   * Tests that the {@code ide scala <args>} command actually dispatches to the {@link ScalaCli} commandlet (the tool is named {@code scala}, not
   * {@code scala-cli}), installs it on demand, and executes the installed binary, forwarding the given arguments. This drives the full command-word
   * dispatch via {@link IdeTestContext#run(CliArguments)} — not just {@code run()} directly — and asserts the commandlet behaves correctly at runtime, not
   * only that the install wrote its markers.
   */
  @Test
  void testScalaCliCommandDispatchesAndExecutesTheInstalledBinary() {

    IdeTestContext context = newContext(SCALA_CLI_PROJECT);

    // act - a real CLI launch exactly like `ide scala --version`
    int exitCode = context.run(new CliArguments("scala", "--version"));

    // assert
    assertThat(exitCode).isEqualTo(0);
    assertInstalled(context);
    // the mock binary echoes the executed command, so a successful execution of the installed binary is observable in the log
    assertThat(context).logAtInfo().hasMessageContaining("scala-cli --version");
  }

  /**
   * Tests that the Windows zip payload (scala-cli-*.zip containing the entry {@code scala-cli.exe}) is extracted and normalized to the
   * launcher-expected binary name. The mock repository serves the OS-specific fixture {@code windows/content.scala-cli.zip} when the system info
   * is Windows, so this covers the {@code extractZip} branch of the payload normalization which the gzip-only tests cannot reach.
   */
  @Test
  void testScalaCliInstallSucceedsFromZipPayloadOnWindows() {

    IdeTestContext context = newContext(SCALA_CLI_PROJECT);
    context.setSystemInfo(SystemInfoMock.of("windows"));
    ScalaCli scalaCli = new ScalaCli(context);

    scalaCli.install();

    // the zip branch must extract the entry scala-cli.exe from the zip (not just the gzip fixture) - the OS-specific windows/ fixture is used
    assertThat(context.getSoftwarePath().resolve("scala/.ide.software.version")).exists().hasContent(SCALA_CLI_VERSION);
    assertThat(context.getSoftwarePath().resolve("scala").resolve("scala-cli.exe")).exists();
    assertThat(context).logAtSuccess().hasMessageContaining("Successfully installed scala in version " + SCALA_CLI_VERSION);
  }

  private void assertInstalled(IdeTestContext context) {

    // the tool is named "scala" (ide install scala / software/scala) while the underlying binary keeps its upstream name "scala-cli"
    assertThat(context.getSoftwarePath().resolve("scala/.ide.software.version")).exists().hasContent(SCALA_CLI_VERSION);
    // the compressed downloaded payload (a raw gzip / zip of the binary) must be normalized to the upstream binary name the launcher resolves
    String binaryName = context.getSystemInfo().isWindows() ? "scala-cli.exe" : "scala-cli";
    Path toolDir = context.getSoftwarePath().resolve("scala");
    // proves the decompression actually happened: the download mock names the served file "content.scala-cli.gz",
    // so the launcher-expected name (scala-cli / scala-cli.exe) only exists if installDownloadedToolPayload decompressed it.
    assertThat(toolDir.resolve(binaryName)).exists();
    assertThat(context).logAtSuccess().hasMessageContaining("Successfully installed scala in version " + SCALA_CLI_VERSION);
  }
}
