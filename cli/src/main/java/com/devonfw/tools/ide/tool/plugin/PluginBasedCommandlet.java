package com.devonfw.tools.ide.tool.plugin;

import static com.devonfw.tools.ide.version.VersionIdentifier.MINOR_SEGMENT;

import java.nio.file.Path;
import java.util.Collection;
import java.util.Set;

import com.devonfw.tools.ide.commandlet.Commandlet;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.step.Step;
import com.devonfw.tools.ide.tool.LocalToolCommandlet;
import com.devonfw.tools.ide.tool.ToolInstallRequest;
import com.devonfw.tools.ide.version.VersionIdentifier;

/**
 * {@link Commandlet} for tools that support plugin management.
 * <p>
 * This follows the same pattern as {@link com.devonfw.tools.ide.tool.ide.IdeToolCommandlet}, decoupling plugin capabilities from the installation mechanism.
 * Both binary-installed IDEs (VS Code, IntelliJ) and package-manager-installed tools (Spyder via pip) can support plugins by composing a
 * {@link PluginManager}.
 * </p>
 */
public interface PluginBasedCommandlet extends LocalToolCommandlet {

  /**
   * @return the {@link PluginManager} implementing the plugin logic of the tool. Needed so that the default methods of this interface can delegate the shared
   *     plugin behaviour to a single implementation.
   */
  PluginManager getPluginManager();

  /**
   * @return {@code true} if the reset and reinstallation of the plugins is forced for the current run via the {@code --force-plugin-reinstall} flag.
   */
  boolean isForcePluginReinstall();

  /**
   * Determines whether all installed plugins of this tool have to be purged (reset and reinstalled) as part of the installation. A purge is required if the
   * reset and reinstallation is {@link #isForcePluginReinstall() forced via the {@code --force-plugin-reinstall} flag}, if the version changed at the
   * {@link #getIncompatibleVersionSegmentIndex() incompatible version segment} or at a more significant segment, if the tool edition changed, or if the tool is
   * installed for the first time. Concrete IDEs may override this to apply their own compatibility strategy and should account for a forced plugin
   * reinstallation so that {@code --force-plugin-reinstall} is not silently ignored.
   *
   * @param request the {@link ToolInstallRequest} carrying the {@link ToolInstallRequest#getInstalled() installed} and
   *     {@link ToolInstallRequest#getRequested() requested} edition and version.
   * @return {@code true} if the installed plugins have to be purged (either because they are considered incompatible with the requested version or because the
   *     purge is forced via the {@code --force-plugin-reinstall} flag), {@code false} otherwise.
   */
  default boolean isPluginPurgeRequired(ToolInstallRequest request) {

    return getPluginManager().isPluginPurgeRequired(request);
  }

  /**
   * @return the zero-based index of the version segment at which a change is considered incompatible with the installed plugins and hence requires a purge,
   *     e.g. {@link VersionIdentifier#MAJOR_SEGMENT}, {@link VersionIdentifier#MINOR_SEGMENT}, or {@link VersionIdentifier#FIX_SEGMENT}. A change at this
   *     segment or at a more significant one (towards the major segment) triggers a purge. By default only a change of the
   *     {@link VersionIdentifier#MINOR_SEGMENT minor} segment triggers a purge. Concrete IDEs may override this to reflect their own versioning scheme.
   */
  default int getIncompatibleVersionSegmentIndex() {

    return MINOR_SEGMENT;
  }

  /**
   * @return the configured edition of the tool owning the plugins (see {@code AbstractToolCommandlet#getConfiguredEdition()}).
   */
  String getConfiguredEdition();

  /**
   * @return the installed edition of the tool owning the plugins or {@code null} if not installed (see {@code AbstractToolCommandlet#getInstalledEdition()}).
   */
  String getInstalledEdition();

  /**
   * @return the {@link Path} to the folder with the plugin configuration files inside the settings. The default implementation is shared by all plugin-capable
   *     tools (see {@link AbstractPluginBasedCommandlet} and {@link com.devonfw.tools.ide.tool.pip.PipBasedIdeToolCommandlet}).
   */
  default Path getPluginsConfigPath() {

    return getContext().getSettingsPath().resolve(getName()).resolve(IdeContext.FOLDER_PLUGINS);
  }

  /**
   * @return the {@link Path} where the plugins of this tool shall be installed.
   */
  Path getPluginsInstallationPath();

  /**
   * @return {@code true} if the {@link ToolPluginDescriptor#url() plugin url} is needed, {@code false} otherwise. The default (no URL) is shared by all
   *     plugin-capable tools; IDEs that need a URL (e.g. Eclipse) override this.
   */
  default boolean isPluginUrlNeeded() {

    return false;
  }

  /**
   * @return the {@link ToolPlugins} configured for this tool. The default implementation is shared by all plugin-capable tools.
   */
  default ToolPlugins getPlugins() {

    return getPluginManager().getPlugins();
  }

  /**
   * @param key the filename of the properties file configuring the requested plugin (typically excluding the ".properties" extension).
   * @return the {@link ToolPluginDescriptor} for the given {@code key}. The default implementation is shared by all plugin-capable tools.
   */
  default ToolPluginDescriptor getPlugin(String key) {

    return getPluginManager().getPlugin(key);
  }

  /**
   * @param plugins the configured {@link ToolPluginDescriptor plugins} used to detect undefined entries.
   * @return the {@link Set} of plugin names to additionally install, taken from the tool-specific {@code «TOOL»_EXTRA_PLUGINS} variable (see
   *     {@link PluginManager#getExtraPlugins(Collection)}). The default implementation is shared by all plugin-capable tools.
   */
  default Set<String> getExtraPlugins(Collection<ToolPluginDescriptor> plugins) {

    return getPluginManager().getExtraPlugins(plugins);
  }

  /**
   * Installs the given active plugins and handles the inactive ones. The default implementation is shared by all plugin-capable tools.
   *
   * @param plugins the {@link Collection} of {@link ToolPluginDescriptor plugins} to install.
   * @param request the {@link ToolInstallRequest} of the tool installation that triggers the plugin installation (carries the
   *     {@link com.devonfw.tools.ide.process.ProcessContext} and the real install context, e.g. for the CVE check).
   */
  default void installPlugins(Collection<ToolPluginDescriptor> plugins, ToolInstallRequest request) {

    getPluginManager().installPlugins(plugins, request);
  }

  /**
   * Performs the tool-specific installation of a single plugin.
   *
   * @param plugin the {@link ToolPluginDescriptor} to install.
   * @param step the {@link Step} for the plugin installation.
   * @param request the {@link ToolInstallRequest} of the tool installation that triggers the plugin installation.
   * @return {@code true} if the installation of the plugin succeeded, {@code false} if not.
   */
  boolean installPlugin(ToolPluginDescriptor plugin, Step step, ToolInstallRequest request);

  /**
   * Ensures that the tool itself is installed and then installs the plugin.
   *
   * @param plugin the {@link ToolPluginDescriptor} to install.
   * @param step the {@link Step} for the plugin installation.
   */
  void installPlugin(ToolPluginDescriptor plugin, final Step step);

  /**
   * @param plugin the {@link ToolPluginDescriptor} to uninstall.
   */
  void uninstallPlugin(ToolPluginDescriptor plugin);

  /**
   * Uninstalls all currently installed plugins so that they can be installed again as configured in the project settings.
   * <p>
   * The plugin marker files still exist while this method runs and are deleted by {@link PluginManager#resetPlugins(ToolInstallRequest)} only after it
   * returned. An implementation that uses them to find the installed plugins must delete the marker of each plugin it uninstalled and throw an exception if
   * a plugin could not be uninstalled, so that its marker is kept.
   */
  void deleteAllPlugins();

  /**
   * @param plugin the {@link ToolPluginDescriptor plugin} to search for.
   * @return the {@link Path} to the plugin marker file or {@code null} if we are not inside an IDEasy project. The default implementation is shared by all
   *     plugin-capable tools.
   */
  default Path retrievePluginMarkerFilePath(ToolPluginDescriptor plugin) {

    return getPluginManager().retrievePluginMarkerFilePath(plugin);
  }

  /**
   * Creates a marker file for a plugin in {@code $IDE_HOME/.ide/plugin.<<tool>>.<<edition>>.<<plugin-name>>}. The default implementation is shared by all
   * plugin-capable tools.
   *
   * @param plugin the plugin the {@link ToolPluginDescriptor plugin} for which the marker file should be created.
   */
  default void createPluginMarkerFile(ToolPluginDescriptor plugin) {

    getPluginManager().createPluginMarkerFile(plugin);
  }
}
