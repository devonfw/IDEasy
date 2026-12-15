package com.devonfw.tools.ide.tool.pip;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.common.Tag;
import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.context.ProcessContextTestImpl;
import com.devonfw.tools.ide.os.SystemInfoMock;
import com.devonfw.tools.ide.step.Step;
import com.devonfw.tools.ide.tool.ToolEdition;
import com.devonfw.tools.ide.tool.ToolEditionAndVersion;
import com.devonfw.tools.ide.tool.ToolInstallRequest;
import com.devonfw.tools.ide.tool.plugin.ToolPluginDescriptor;
import com.devonfw.tools.ide.tool.plugin.ToolPlugins;
import com.devonfw.tools.ide.tool.python.Python;
import com.devonfw.tools.ide.version.VersionIdentifier;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;

/**
 * Test of {@link PipBasedIdeToolCommandlet}.
 */
@WireMockTest
class PipBasedIdeToolCommandletTest extends AbstractIdeContextTest {

  private static final String PROJECT_PIP = "pip";

  /** The (dummy) name of the tool managed by the test commandlet. */
  private static final String TOOL = "mockedide";

  /**
   * Tests that the plugin installation path of a pip-based IDE points at the shared python environment (the parent tool) that holds the IDE itself.
   */
  @Test
  void testPluginsInstallationPathIsSharedPythonEnvironment() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PIP);
    ExamplePipBasedIdeToolCommandlet commandlet = new ExamplePipBasedIdeToolCommandlet(context, TOOL, Set.of(Tag.PYTHON));
    Python python = context.getCommandletManager().getCommandlet(Python.class);

    // assert
    assertThat(commandlet.getPluginsInstallationPath()).isEqualTo(python.getToolPath());
    assertThat(commandlet.getPluginsInstallationPath()).isEqualTo(commandlet.getToolPath());
  }

  /**
   * Tests that installing a plugin of a pip-based IDE is delegated to the package manager (pip): the plugin's python package id is used and the installation is
   * reported as successful.
   *
   * @param wireMockRuntimeInfo wireMock server on a random port providing the mocked PyPI index.
   */
  @Test
  void testInstallPluginIsDelegatedToPackageManager(WireMockRuntimeInfo wireMockRuntimeInfo) {

    // arrange
    IdeTestContext context = newContext(PROJECT_PIP, wireMockRuntimeInfo);
    context.setSystemInfo(SystemInfoMock.LINUX_X64);
    ExamplePipBasedIdeToolCommandlet commandlet = new ExamplePipBasedIdeToolCommandlet(context, TOOL, Set.of(Tag.PYTHON));
    ToolPluginDescriptor plugin = new ToolPluginDescriptor("testplugin", "TestPlugin", null, "1.0.0", true, null, null);
    Step step = context.newStep("Install plugin TestPlugin");

    // act - the request is the tool install request propagated down from postInstall, so it carries the tool's requested edition
    ToolInstallRequest request = new ToolInstallRequest(true);
    request.setProcessContext(new ProcessContextTestImpl(context));
    request.setRequested(new ToolEditionAndVersion(new ToolEdition(TOOL, null), VersionIdentifier.ofRequired("1.0.0")));
    step.run(() -> commandlet.installPlugin(plugin, step, request));

    // assert
    assertThat(context).logAtSuccess().hasMessage("Successfully installed plugin: TestPlugin");
    // the package manager request carries the tool install request propagated down from postInstall (the actual fix)
    assertThat(commandlet.getLastPackageManagerRequest()).isNotNull();
    assertThat(commandlet.getLastPackageManagerRequest().getToolInstallRequest()).isSameAs(request);
    assertThat(context).logAtSuccess().hasNoMessageContaining("Successfully ended step 'Install plugin TestPlugin");
  }

  /**
   * Tests that {@link PipBasedIdeToolCommandlet#runTool(List)} (the entry point of {@code ide run «tool»}) triggers
   * {@link PipBasedIdeToolCommandlet#configureWorkspace()}.
   */
  @Test
  void testRunToolTriggersWorkspaceConfiguration() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PIP);
    ExamplePipBasedIdeToolCommandlet commandlet = new ExamplePipBasedIdeToolCommandlet(context, TOOL, Set.of(Tag.PYTHON));

    // act
    commandlet.runTool(List.of());

    // assert - runTool triggered the workspace configuration as part of the run flow
    assertThat(commandlet.wasWorkspaceConfigured()).isTrue();
  }

  /**
   * Tests that {@link PipBasedIdeToolCommandlet#deleteAllPlugins()} deletes the marker of a plugin only after it was uninstalled. If uninstalling a plugin
   * fails, its marker is kept so that it is not lost, the others are still uninstalled and the failure is reported.
   */
  @Test
  void testResetPluginsKeepsMarkerOfPluginThatCouldNotBeUninstalled() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PIP);
    ToolPluginDescriptor first = newPlugin("first", true);
    ToolPluginDescriptor failing = newPlugin("failing", true);
    ToolPluginDescriptor inactive = newPlugin("inactive", false);
    ExamplePipBasedIdeToolCommandlet commandlet = newCommandlet(context, plugin -> !plugin.equals(failing), first, failing, inactive);

    // act
    assertThatThrownBy(() -> commandlet.getPluginManager().resetPlugins(new ToolInstallRequest(true))).isInstanceOf(CliException.class)
        .hasMessageContaining("failing");

    // assert
    assertThat(commandlet.retrievePluginMarkerFilePath(first)).doesNotExist();
    assertThat(commandlet.retrievePluginMarkerFilePath(failing)).exists();
    assertThat(commandlet.retrievePluginMarkerFilePath(inactive)).doesNotExist();
  }

  /**
   * Tests that the original exception of a failing uninstall is passed on and that the markers of all plugins that were not uninstalled are kept, so a later
   * purge does not lose track of them.
   */
  @Test
  void testResetPluginsKeepsMarkersOfPluginsNotUninstalledWhenUninstallThrows() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PIP);
    ToolPluginDescriptor first = newPlugin("first", true);
    ToolPluginDescriptor locked = newPlugin("locked", true);
    ToolPluginDescriptor inactive = newPlugin("inactive", false);
    List<ToolPluginDescriptor> uninstalled = new ArrayList<>();
    ExamplePipBasedIdeToolCommandlet commandlet = newCommandlet(context, plugin -> {
      if (plugin.equals(locked)) {
        throw new IllegalStateException("File of plugin locked is in use");
      }
      uninstalled.add(plugin);
      return true;
    }, first, locked, inactive);

    // act
    assertThatThrownBy(() -> commandlet.getPluginManager().resetPlugins(new ToolInstallRequest(true))).isInstanceOf(IllegalStateException.class)
        .hasMessage("File of plugin locked is in use");

    // assert
    assertThat(commandlet.retrievePluginMarkerFilePath(locked)).exists();
    // the plugins are not uninstalled in a fixed order: each marker is gone if and only if its plugin was uninstalled before the failure
    for (ToolPluginDescriptor plugin : List.of(first, inactive)) {
      Path markerFile = commandlet.retrievePluginMarkerFilePath(plugin);
      if (uninstalled.contains(plugin)) {
        assertThat(markerFile).doesNotExist();
      } else {
        assertThat(markerFile).exists();
      }
    }

    // act - next run: the lock is gone, the markers left by the failed purge are the only record of the plugins that are still installed
    List<ToolPluginDescriptor> uninstalledInSecondRun = new ArrayList<>();
    List<ToolPluginDescriptor> installedInSecondRun = new ArrayList<>();
    ExamplePipBasedIdeToolCommandlet secondCommandlet = newCommandlet(context, plugin -> {
      uninstalledInSecondRun.add(plugin);
      return true;
    }, installedInSecondRun, false, first, locked, inactive);
    secondCommandlet.getPluginManager().resetPlugins(new ToolInstallRequest(true));
    secondCommandlet.getPluginManager().installPlugins(secondCommandlet.getPlugins().getPlugins(), new ToolInstallRequest(true));

    // assert - every plugin that was not uninstalled by the failed run is uninstalled now, none is uninstalled twice
    List<ToolPluginDescriptor> expectedUninstalledInSecondRun = new ArrayList<>(List.of(first, locked, inactive));
    expectedUninstalledInSecondRun.removeAll(uninstalled);
    assertThat(uninstalledInSecondRun).containsExactlyInAnyOrderElementsOf(expectedUninstalledInSecondRun);
    assertThat(uninstalledInSecondRun).contains(locked);
    // the active plugins are installed again, the inactive one is not
    assertThat(installedInSecondRun).containsExactlyInAnyOrder(first, locked);
    assertThat(commandlet.retrievePluginMarkerFilePath(first)).exists();
    assertThat(commandlet.retrievePluginMarkerFilePath(locked)).exists();
    assertThat(commandlet.retrievePluginMarkerFilePath(inactive)).doesNotExist();
  }

  private static ToolPluginDescriptor newPlugin(String name, boolean active) {

    return new ToolPluginDescriptor(name, name, null, null, active, Set.of(), Set.of());
  }

  /**
   * @param context the {@link IdeTestContext}.
   * @param uninstall the {@link Predicate} simulating the uninstallation of a plugin (returns {@code true} on success).
   * @param plugins the configured {@link ToolPluginDescriptor plugins}. A marker file is created for each of them.
   * @return the {@link ExamplePipBasedIdeToolCommandlet}.
   */
  private ExamplePipBasedIdeToolCommandlet newCommandlet(IdeTestContext context, Predicate<ToolPluginDescriptor> uninstall,
      ToolPluginDescriptor... plugins) {

    return newCommandlet(context, uninstall, new ArrayList<>(), true, plugins);
  }

  /**
   * @param context the {@link IdeTestContext}.
   * @param uninstall the {@link Predicate} simulating the uninstallation of a plugin (returns {@code true} on success).
   * @param installed the {@link List} to which every plugin is added that gets installed.
   * @param createMarkers {@code true} to create a marker file for each plugin, {@code false} to keep the markers that already exist (e.g. from a previous
   *     run).
   * @param plugins the configured {@link ToolPluginDescriptor plugins}.
   * @return the {@link ExamplePipBasedIdeToolCommandlet}.
   */
  private ExamplePipBasedIdeToolCommandlet newCommandlet(IdeTestContext context, Predicate<ToolPluginDescriptor> uninstall,
      List<ToolPluginDescriptor> installed, boolean createMarkers, ToolPluginDescriptor... plugins) {

    ToolPlugins toolPlugins = new ToolPlugins() {
      {
        for (ToolPluginDescriptor plugin : plugins) {
          add(plugin);
        }
      }
    };
    ExamplePipBasedIdeToolCommandlet commandlet = new ExamplePipBasedIdeToolCommandlet(context, TOOL, Set.of(Tag.PYTHON)) {
      @Override
      public ToolPlugins getPlugins() {

        return toolPlugins;
      }

      @Override
      protected boolean doUninstallPlugin(ToolPluginDescriptor plugin) {

        return uninstall.test(plugin);
      }

      @Override
      public boolean installPlugin(ToolPluginDescriptor plugin, Step step, ToolInstallRequest request) {

        installed.add(plugin);
        return true;
      }
    };
    if (createMarkers) {
      for (ToolPluginDescriptor plugin : plugins) {
        commandlet.createPluginMarkerFile(plugin);
        assertThat(commandlet.retrievePluginMarkerFilePath(plugin)).exists();
      }
    }
    return commandlet;
  }
}
