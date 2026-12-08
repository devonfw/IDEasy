package com.devonfw.tools.ide.tool.spyder;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.CapturingProcessContextMock;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.os.SystemInfoMock;
import com.devonfw.tools.ide.process.ProcessMode;
import com.devonfw.tools.ide.tool.ToolInstallRequest;
import com.devonfw.tools.ide.tool.ToolInstallation;
import com.devonfw.tools.ide.tool.claude.RecordingEnvironmentContext;
import com.devonfw.tools.ide.tool.pip.PipBasedCommandlet;
import com.devonfw.tools.ide.tool.pip.PipBasedIdeToolCommandlet;
import com.devonfw.tools.ide.version.VersionIdentifier;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;

/**
 * Test of {@link Spyder}.
 */
@WireMockTest
class SpyderTest extends AbstractIdeContextTest {

  private static final String PROJECT_PIP = "pip";

  /**
   * Tests that the {@link Spyder} commandlet can be installed via the pip-based installation logic.
   *
   * @param wireMockRuntimeInfo wireMock server on a random port
   */
  @Test
  void testSpyderInstall(WireMockRuntimeInfo wireMockRuntimeInfo) {

    // arrange
    IdeTestContext context = newContext(PROJECT_PIP, wireMockRuntimeInfo);
    context.setSystemInfo(SystemInfoMock.LINUX_X64);
    Spyder commandlet = new Spyder(context);

    // act
    commandlet.install();

    // assert
    assertThat(context).logAtSuccess().hasMessageContaining("Successfully installed spyder");
  }

  /**
   * Tests that {@link Spyder} is implemented as {@link PipBasedCommandlet}.
   *
   * @param wireMockRuntimeInfo wireMock server on a random port
   */
  @Test
  void testSpyderIsPipBasedIdeToolCommandlet(WireMockRuntimeInfo wireMockRuntimeInfo) {

    // arrange
    IdeTestContext context = newContext(PROJECT_PIP, wireMockRuntimeInfo);
    context.setSystemInfo(SystemInfoMock.LINUX_X64);

    // act
    Spyder commandlet = new Spyder(context);

    // assert
    assertThat(commandlet).isInstanceOf(PipBasedIdeToolCommandlet.class);
  }

  /**
   * Tests that {@link Spyder#setEnvironment} points SPYDER_CONFDIR to the workspace-specific config directory.
   */
  @Test
  void testSpyderSetEnvironmentUsesWorkspaceConfigDir() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PIP);
    Spyder commandlet = new Spyder(context);
    Path rootDir = context.getSoftwarePath().resolve("spyder");
    ToolInstallation installation = new ToolInstallation(rootDir, rootDir, rootDir.resolve("bin"), VersionIdentifier.ofRequired("1.0.0"), false);
    RecordingEnvironmentContext environmentContext = new RecordingEnvironmentContext();

    // act
    commandlet.setEnvironment(environmentContext, installation, new ToolInstallRequest(false));

    // assert — SPYDER_CONFDIR points to workspace/.spyder-py3
    assertThat(environmentContext.set).containsEntry("SPYDER_CONFDIR", context.getWorkspacePath().resolve(".spyder-py3").toString());
  }

  /**
   * Tests that {@link Spyder#configureToolArgs} points the IDE at the current workspace by adding the {@code --project} argument.
   */
  @Test
  void testSpyderConfigureToolArgsAddsProjectArg() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PIP);
    Spyder commandlet = new Spyder(context);
    CapturingProcessContextMock pc = new CapturingProcessContextMock(context);

    // act
    commandlet.configureToolArgs(pc, ProcessMode.DEFAULT, List.of());

    // assert — spyder is started with --project pointing to the workspace
    assertThat(pc.getArgs()).containsExactly("--project", context.getWorkspacePath().toString());
  }
}
