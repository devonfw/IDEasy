package com.devonfw.tools.ide.tool.pip;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.common.Tag;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.io.FileAccess;
import com.devonfw.tools.ide.log.IdeLogLevel;
import com.devonfw.tools.ide.process.ProcessContext;
import com.devonfw.tools.ide.process.ProcessErrorHandling;
import com.devonfw.tools.ide.process.ProcessMode;
import com.devonfw.tools.ide.process.ProcessResult;
import com.devonfw.tools.ide.property.FlagProperty;
import com.devonfw.tools.ide.step.Step;
import com.devonfw.tools.ide.tool.PackageManagerRequest;
import com.devonfw.tools.ide.tool.ToolInstallRequest;
import com.devonfw.tools.ide.tool.ide.AbstractIdeToolCommandlet;
import com.devonfw.tools.ide.tool.ide.IdeToolCommandlet;
import com.devonfw.tools.ide.tool.ide.IdeWorkspaceConfigurer;
import com.devonfw.tools.ide.tool.plugin.PluginBasedCommandlet;
import com.devonfw.tools.ide.tool.plugin.PluginManager;
import com.devonfw.tools.ide.tool.plugin.ToolPluginDescriptor;
import com.devonfw.tools.ide.version.VersionIdentifier;

/**
 * Base class for pip-based IDE tools that should launch in the background instead of blocking the terminal. Implements {@link IdeToolCommandlet} to provide IDE
 * workspace configuration capabilities and {@link PluginBasedCommandlet} for plugin management.
 */
public abstract class PipBasedIdeToolCommandlet extends PipBasedCommandlet implements IdeToolCommandlet, PluginBasedCommandlet {

  private static final Logger LOG = LoggerFactory.getLogger(PipBasedIdeToolCommandlet.class);

  private final IdeWorkspaceConfigurer workspaceConfigurer;

  private final PluginManager pluginManager;

  /** {@link FlagProperty} to force the reset and reinstallation of plugins as configured in the project settings. */
  public final FlagProperty forcePluginReinstall;

  /**
   * The constructor.
   *
   * @param context the {@link IdeContext}.
   * @param tool the {@link #getName() tool name}.
   * @param tags the {@link #getTags() tags} classifying the tool.
   */
  public PipBasedIdeToolCommandlet(IdeContext context, String tool, Set<Tag> tags) {
    super(context, tool, tags);
    this.workspaceConfigurer = new IdeWorkspaceConfigurer(context, tool);
    this.pluginManager = new PluginManager(context, this);
    this.forcePluginReinstall = add(new FlagProperty("--force-plugin-reinstall"));
  }

  /**
   * @return {@code true} if the reset and reinstallation of the plugins is forced for the current run via the {@code --force-plugin-reinstall} flag.
   */
  @Override
  public boolean isForcePluginReinstall() {

    return this.forcePluginReinstall.isTrue();
  }

  @Override
  public ProcessResult runTool(List<String> args) {
    configureWorkspace();
    return runTool(ProcessMode.BACKGROUND, null, args);
  }

  /**
   * @return the {@link IdeWorkspaceConfigurer} for this IDE.
   */
  @Override
  public IdeWorkspaceConfigurer getWorkspaceConfigurer() {

    return this.workspaceConfigurer;
  }

  /**
   * @return the {@link PluginManager} implementing the plugin logic of this {@link PipBasedIdeToolCommandlet}.
   */
  @Override
  public PluginManager getPluginManager() {

    return this.pluginManager;
  }

  /**
   * @return the {@link Path} to the python environment the plugins are installed into. Unlike for an {@link AbstractIdeToolCommandlet} this is not a folder
   *     owned by this tool but the shared python environment (containing {@code site-packages}) that also holds the IDE itself. It must therefore never be
   *     deleted - plugins are removed via {@link #uninstallPlugin(ToolPluginDescriptor)} instead.
   */
  @Override
  public Path getPluginsInstallationPath() {

    return getParentTool().getToolPath();
  }

  @Override
  protected void postInstall(ToolInstallRequest request) {

    super.postInstall(request);

    configureWorkspace();
    if (isPluginPurgeRequired(request)) {
      this.pluginManager.resetPlugins(request);
    }
    installPlugins(getPlugins().getPlugins(), request);
  }

  @Override
  public boolean installPlugin(ToolPluginDescriptor plugin, Step step, ToolInstallRequest request) {
    ProcessResult result = runPluginPackageManager(PackageManagerRequest.TYPE_INSTALL, plugin, request);
    if (result.isSuccessful()) {
      step.success("Successfully installed plugin: {}", plugin.name());
      return true;
    }
    result.log(IdeLogLevel.DEBUG, IdeLogLevel.ERROR);
    step.error("Failed to install plugin {} ({}): exit code was {}", plugin.name(), plugin.id(), result.getExitCode());
    return false;
  }

  @Override
  public void installPlugin(ToolPluginDescriptor plugin, final Step step) {

    ProcessContext pc = this.context.newProcess().errorHandling(ProcessErrorHandling.THROW_CLI);
    ToolInstallRequest request = new ToolInstallRequest(true);
    request.setProcessContext(pc);
    install(request);
    installPlugin(plugin, step, request);
  }

  @Override
  public void uninstallPlugin(ToolPluginDescriptor plugin) {

    doUninstallPlugin(plugin);
  }

  /**
   * @param plugin the {@link ToolPluginDescriptor} to uninstall.
   * @return {@code true} if the plugin was uninstalled successfully, {@code false} otherwise (the failure has already been logged).
   */
  protected boolean doUninstallPlugin(ToolPluginDescriptor plugin) {

    ProcessResult result = runPluginPackageManager(PackageManagerRequest.TYPE_UNINSTALL, plugin, null);
    if (result.isSuccessful()) {
      IdeLogLevel.SUCCESS.log(LOG, "Successfully uninstalled plugin {}", plugin.name());
      return true;
    }
    result.log(IdeLogLevel.DEBUG, IdeLogLevel.ERROR);
    LOG.error("Could not uninstall plugin {} ({}): exit code was {}", plugin.name(), plugin.id(), result.getExitCode());
    return false;
  }

  /**
   * Uninstalls all plugins that have a plugin marker file. The marker files are the only record of the plugins installed into the shared python environment,
   * so the marker of a plugin is deleted right after the plugin was uninstalled. If a plugin cannot be uninstalled, its marker is kept and the failure is
   * reported, so a later purge still finds it.
   */
  @Override
  public void deleteAllPlugins() {

    FileAccess fileAccess = this.context.getFileAccess();
    List<String> failedPlugins = new ArrayList<>();
    for (ToolPluginDescriptor plugin : getPlugins().getPlugins()) {
      Path markerFile = retrievePluginMarkerFilePath(plugin);
      if ((markerFile != null) && Files.exists(markerFile)) {
        if (doUninstallPlugin(plugin)) {
          fileAccess.delete(markerFile);
        } else {
          failedPlugins.add(plugin.name());
        }
      }
    }
    if (!failedPlugins.isEmpty()) {
      throw new CliException("Could not uninstall the plugins " + failedPlugins + " of " + getName() + ".");
    }
  }

  /**
   * @param type the {@link PackageManagerRequest#getType() type} of the request ({@link PackageManagerRequest#TYPE_INSTALL install} or
   *     {@link PackageManagerRequest#TYPE_UNINSTALL uninstall}).
   * @param plugin the {@link ToolPluginDescriptor} to install or uninstall. Its {@link ToolPluginDescriptor#id() ID} is used as name of the python
   *     package.
   * @param request the {@link ToolInstallRequest} carrying the {@link com.devonfw.tools.ide.process.ProcessContext} and the real install context for the
   *     install case, or {@code null} for the uninstall path only (the install path requires a non-{@code null} request).
   * @return the {@link ProcessResult}
   */
  private ProcessResult runPluginPackageManager(String type, ToolPluginDescriptor plugin, ToolInstallRequest request) {

    PackageManagerRequest pmRequest = new PackageManagerRequest(type, plugin.id()).setProcessMode(ProcessMode.DEFAULT_CAPTURE);
    if (PackageManagerRequest.TYPE_INSTALL.equals(type)) {
      // the plugin is installed as part of the tool installation, so the package manager install is tracked as a dependency of that tool installation
      // (the CVE check covers the package manager tools such as pip/uv, not the plugin package itself)
      pmRequest.setToolInstallRequest(request).setProcessContext(request.getProcessContext());
      String version = plugin.version();
      if ((version != null) && !version.isBlank()) {
        pmRequest.setVersion(VersionIdentifier.ofRequired(version));
      }
    } else {
      pmRequest.setProcessContext((request != null) ? request.getProcessContext() : null);
    }
    return runPackageManager(pmRequest);
  }
}
