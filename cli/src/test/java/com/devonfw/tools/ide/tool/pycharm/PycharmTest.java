package com.devonfw.tools.ide.tool.pycharm;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.os.SystemInfo;
import com.devonfw.tools.ide.os.SystemInfoMock;
import com.devonfw.tools.ide.tool.ToolInstallRequest;
import com.devonfw.tools.ide.tool.ToolInstallation;
import com.devonfw.tools.ide.tool.claude.RecordingEnvironmentContext;
import com.devonfw.tools.ide.tool.intellij.Intellij;
import com.devonfw.tools.ide.version.VersionIdentifier;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;

/**
 * Test of {@link Pycharm}.
 */
@WireMockTest
class PycharmTest extends AbstractIdeContextTest {

  private static final String PROJECT_PYCHARM = "pycharm";

  private final IdeTestContext context = newContext(PROJECT_PYCHARM);

  /**
   * Tests if the {@link Pycharm} can be installed properly.
   *
   * @param os String of the OS to use.
   */
  @ParameterizedTest
  @ValueSource(strings = { "windows", "mac", "linux" })
  void testPycharmInstall(String os) {

    // arrange
    SystemInfo systemInfo = SystemInfoMock.of(os);
    this.context.setSystemInfo(systemInfo);
    Pycharm commandlet = new Pycharm(this.context);

    // act
    commandlet.install();

    // assert
    checkInstallation(this.context);

    //if tool already installed
    commandlet.install();
    assertThat(this.context).logAtDebug().hasMessageContaining("Version 2024.3.5 of tool pycharm is already installed");
  }

  /**
   * Tests if the {@link Pycharm} can be installed properly, and a plugin can be uninstalled afterward.
   *
   * @param os String of the OS to use.
   */
  @ParameterizedTest
  @ValueSource(strings = { "windows", "mac", "linux" })
  void testPycharmUninstallPluginAfterwards(String os) {

    // arrange
    SystemInfo systemInfo = SystemInfoMock.of(os);
    this.context.setSystemInfo(systemInfo);
    Pycharm commandlet = new Pycharm(this.context);

    // act
    commandlet.install();

    // assert
    checkInstallation(this.context);
    assertThat(commandlet.getToolBinPath().resolve("customRepoTest")).hasContent("custom plugin repo url is: http://customRepo");

    // act
    commandlet.uninstallPlugin(commandlet.getPlugins().getById("activePlugin"));

    //assert
    assertThat(context.getPluginsPath().resolve("pycharm").resolve("activePlugin")).doesNotExist();

  }

  /**
   * Tests if {@link Intellij IntelliJ IDE} can be run.
   *
   * @param os String of the OS to use.
   */
  @ParameterizedTest
  @ValueSource(strings = { "windows", "mac", "linux" })
  void testPycharmRun(String os) {

    // arrange
    SystemInfo systemInfo = SystemInfoMock.of(os);
    this.context.setSystemInfo(systemInfo);
    Pycharm commandlet = new Pycharm(this.context);

    // act
    commandlet.run();

    // assert
    checkInstallation(this.context);
    assertThat(commandlet.getToolBinPath().resolve("pycharmtest")).hasContent(
        "pycharm " + this.context.getSystemInfo().getOs() + " " + this.context.getWorkspacePath());
  }

  /**
   * Tests if after the installation of pycharm the expected plugin marker file is existing.
   */
  @Test
  void testCheckPluginInstallation() {
    // arrange
    IdeTestContext context = newContext("pycharm");

    // act
    Pycharm commandlet = context.getCommandletManager().getCommandlet(Pycharm.class);
    commandlet.run();

    assertThat(context).logAtSuccess().hasMessage("Successfully installed plugin: ActivePlugin");
    assertThat(context).logAtSuccess().hasNoMessageContaining("Successfully ended step 'Install plugin ActivePlugin");
    assertThat(context).log().hasMessage("Start: Install plugin ActivePlugin (1/1)");

    // assert
    assertThat(commandlet.retrievePluginMarkerFilePath(commandlet.getPlugin("ActivePlugin"))).exists();

    // part 2 of test

    // arrange
    context.getTestStartContext().getEntries().clear();
    // act
    commandlet.run();
    // assert
    assertThat(context).log().hasNoMessageContaining("Install plugin ActivePlugin");
  }

  /**
   * Tests by using 2 installations of pycharm with different editions, if the plugins get re-installed and if all marker files get re-initialized properly.
   */
  @Test
  void testCheckEditionConflictInstallation() {
    // arrange
    IdeTestContext context = newContext("pycharm");
    SystemInfo systemInfo = SystemInfoMock.of("windows");
    context.setSystemInfo(systemInfo);

    // act
    Pycharm commandlet = context.getCommandletManager().getCommandlet(Pycharm.class);
    commandlet.run();

    // assert
    assertThat(commandlet.retrievePluginMarkerFilePath(commandlet.getPlugin("ActivePlugin"))).exists();

    // act
    commandlet.setEdition("professional");
    commandlet.run();

    // assert
    assertThat(context).logAtDebug()
        .hasEntries("Plugin marker file " + context.getIdeHome().resolve(".ide").resolve("plugin.pycharm.pycharm.ActivePlugin") + " got deleted.");
    assertThat(commandlet.retrievePluginMarkerFilePath(commandlet.getPlugin("ActivePlugin"))).exists();
  }

  /**
   * Tests if the custom jvm options of the ide variable PYCHARM_STUDIO_VM_ARGS have been set.
   */
  @ParameterizedTest
  @ValueSource(strings = { "windows", "mac", "linux" })
  void testPycharmRunWithCustomJvmOptions(String os) {
    // arrange
    SystemInfo systemInfo = SystemInfoMock.of(os);
    context.setSystemInfo(systemInfo);
    Pycharm pycharm = context.getCommandletManager().getCommandlet(Pycharm.class);

    // act
    pycharm.run();

    // assert
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_DOT_IDE).resolve("pycharm").resolve(context.getWorkspaceName()).resolve(".pycharm.vmoptions"))
        .exists()
        .hasContent("""
            -Xms256m
            -Xmx4096m
            -XX:ReservedCodeCacheSize=256m
            -ea
            -Dsun.io.useCanonCaches=true
            -Didea.plugins.path=""" + context.getPluginsPath().resolve("pycharm").resolve("2024.3").toAbsolutePath());
  }

  /**
   * Tests if the environment variable {@code PYCHARM_PROPERTIES} is set to the path of the {@code pycharm.properties} file that IDEasy generates outside of
   * the workspace (see #2531).
   */
  @Test
  void testSetEnvironmentSetsPycharmProperties() {

    // arrange
    Pycharm commandlet = new Pycharm(this.context);
    Path dummy = this.context.getSoftwarePath().resolve("pycharm");
    ToolInstallation installation = new ToolInstallation(dummy, dummy, dummy, VersionIdentifier.ofRequired("2024.3.5"), false);
    RecordingEnvironmentContext environmentContext = new RecordingEnvironmentContext();

    // act
    commandlet.setEnvironment(environmentContext, installation, new ToolInstallRequest(false));

    // assert
    Path pycharmProperties = this.context.getIdeHome().resolve(IdeContext.FOLDER_DOT_IDE).resolve("pycharm").resolve(this.context.getWorkspaceName())
        .resolve("pycharm.properties");
    assertThat(environmentContext.set).containsEntry("PYCHARM_PROPERTIES", pycharmProperties.toString());
  }

  private void checkInstallation(IdeTestContext context) {

    Pycharm commandlet = context.getCommandletManager().getCommandlet(Pycharm.class);
    assertThat(commandlet.getInstalledVersion().toString()).isEqualTo("2024.3.5");
    assertThat(context).logAtSuccess().hasMessageContaining("Successfully installed pycharm in version 2024.3.5");
    assertThat(context).logAtDebug().hasMessage("Omitting installation of inactive plugin InactivePlugin (inactivePlugin).");
    assertThat(context).logAtSuccess().hasMessage("Successfully installed plugin: ActivePlugin");
  }

}
