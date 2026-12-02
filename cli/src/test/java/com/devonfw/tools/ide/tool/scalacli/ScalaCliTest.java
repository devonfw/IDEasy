package com.devonfw.tools.ide.tool.scalacli;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.common.Tag;
import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeTestContext;

/**
 * Test of {@link ScalaCli}.
 */
class ScalaCliTest extends AbstractIdeContextTest {

  private static final String SCALA_CLI_NAME = "scala-cli";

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
   * Tests that running {@link ScalaCli#run()} installs the tool on demand and actually executes the installed binary, forwarding the given
   * arguments. This asserts the commandlet behaves correctly at runtime, not only that the install wrote its markers.
   */
  @Test
  void testScalaCliRunExecutesTheInstalledBinary() {

    IdeTestContext context = newContext(SCALA_CLI_PROJECT);
    ScalaCli scalaCli = new ScalaCli(context);
    scalaCli.arguments.setValue("--version");

    scalaCli.run();

    assertInstalled(context);
    // the mock binary echoes the executed command, so a successful execution of the installed binary is observable in the log
    assertThat(context).logAtInfo().hasMessageContaining("scala-cli --version");
  }

  private void assertInstalled(IdeTestContext context) {

    assertThat(context.getSoftwarePath().resolve("scala-cli/.ide.software.version")).exists().hasContent(SCALA_CLI_VERSION);
    // the compressed downloaded payload (a raw gzip / zip of the binary) must be normalized to the name the launcher resolves
    String binaryName = context.getSystemInfo().isWindows() ? "scala-cli.exe" : "scala-cli";
    Path toolDir = context.getSoftwarePath().resolve("scala-cli");
    // proves the decompression actually happened: the download mock names the served file "content.scala-cli.gz",
    // so the launcher-expected name (scala-cli / scala-cli.exe) only exists if installDownloadedToolPayload decompressed it.
    assertThat(toolDir.resolve(binaryName)).exists();
    assertThat(context).logAtSuccess().hasMessageContaining("Successfully installed scala-cli in version " + SCALA_CLI_VERSION);
  }
}
