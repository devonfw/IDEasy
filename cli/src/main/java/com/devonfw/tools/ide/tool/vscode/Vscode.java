package com.devonfw.tools.ide.tool.vscode;

import static com.devonfw.tools.ide.version.VersionIdentifier.MAJOR_SEGMENT;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.common.Tag;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.io.FileAccess;
import com.devonfw.tools.ide.process.ProcessContext;
import com.devonfw.tools.ide.process.ProcessMode;
import com.devonfw.tools.ide.process.ProcessResult;
import com.devonfw.tools.ide.step.Step;
import com.devonfw.tools.ide.tool.AbstractToolCommandlet;
import com.devonfw.tools.ide.tool.ToolInstallRequest;
import com.devonfw.tools.ide.tool.ide.AbstractIdeToolCommandlet;
import com.devonfw.tools.ide.tool.plugin.ToolPluginDescriptor;
import com.devonfw.tools.ide.variable.IdeVariables;

/**
 * {@link AbstractToolCommandlet} for <a href="https://code.visualstudio.com/">vscode</a>.
 */
public class Vscode extends AbstractIdeToolCommandlet {

  private static final Logger LOG = LoggerFactory.getLogger(Vscode.class);

  /** The {@link #getConfiguredEdition() edition} for VSCodium. */
  private static final String EDITION_VSCODIUM = "vscodium";

  /** The {@link Path} of the legacy VSCode user-data folder relative to the workspace, still used by the workspace templates in the settings. */
  private static final Path LEGACY_USER_DATA = Path.of(".vscode", ".userdata");

  /**
   * The constructor.
   *
   * @param context the {@link IdeContext}.
   */
  public Vscode(IdeContext context) {

    super(context, "vscode", Set.of(Tag.VS_CODE));
  }

  @Override
  protected String getBinaryName() {

    if (EDITION_VSCODIUM.equals(getConfiguredEdition())) {
      return "codium";
    }
    return "code";
  }

  @Override
  public boolean installPlugin(ToolPluginDescriptor plugin, Step step, ToolInstallRequest request) {

    ProcessContext pc = request.getProcessContext();
    List<String> extensionsCommands = new ArrayList<>();
    extensionsCommands.add("--force");
    extensionsCommands.add("--install-extension");
    String extensionInstallTarget = plugin.id();
    // If a version number was specified, add it to the extension identifier with the format "extensionId@version"
    boolean versionSpecified = (plugin.version() != null) && !plugin.version().isBlank();
    if (versionSpecified) {
      extensionInstallTarget = extensionInstallTarget + "@" + plugin.version();
    }
    extensionsCommands.add(extensionInstallTarget);
    ProcessResult result = runTool(pc, ProcessMode.DEFAULT_CAPTURE, extensionsCommands);
    if (result.isSuccessful()) {
      if (versionSpecified) {
        step.success("Successfully installed plugin: {} with version: {}", plugin.name(), plugin.version());
      } else {
        step.success("Successfully installed plugin: {}", plugin.name());
      }
      return true;
    }
    if (versionSpecified) {
      step.error("Failed to install plugin: {} with version: {}", plugin.name(), plugin.version());
    } else {
      step.error("Failed to install plugin: {}", plugin.name());
    }
    return false;
  }

  /**
   * @return the name of the VSCode profile used to isolate settings, extension state and authentication per IDEasy project and workspace.
   */
  private String getProfileName() {

    return "ideasy-" + this.context.getProjectName() + "-" + this.context.getWorkspaceName();
  }

  /**
   * @return the {@link Path} to the VSCode user-data folder passed via {@code --user-data-dir}.
   */
  private Path getUserDataPath() {

    return getIdeMetadataPath().resolve("config");
  }

  /**
   * @return the {@link Path} to the VSCode shared-data folder passed via {@code --shared-data-dir}. It must have the same scope as the
   *     {@link #getUserDataPath() user-data folder}: VSCode stores the GitHub login there but encrypts it with a key of the user-data folder, so any other
   *     user-data folder using the same shared-data folder deletes the login (see #2581).
   */
  private Path getSharedDataPath() {

    return getIdeMetadataPath().resolve("shared-data");
  }

  @Override
  public void configureWorkspace() {

    cleanupLegacyUserData();
    super.configureWorkspace();
  }

  @Override
  public int getIncompatibleVersionSegmentIndex() {

    return MAJOR_SEGMENT;
  }

  /**
   * Removes the legacy user-data folder from the workspace that VSCode does not read anymore (see #2142 and #2509). If the actual user-data folder does not yet
   * exist, the legacy folder is moved there to preserve its content, otherwise it is backed up.
   */
  private void cleanupLegacyUserData() {

    Path legacyUserData = this.context.getWorkspacePath().resolve(LEGACY_USER_DATA);
    if (!Files.isDirectory(legacyUserData)) {
      return;
    }
    FileAccess fileAccess = this.context.getFileAccess();
    Path userData = getUserDataPath();
    try {
      if (Files.exists(userData)) {
        LOG.warn("Removing obsolete VSCode user-data folder {} from workspace since VSCode uses {}", legacyUserData, userData);
        fileAccess.backup(legacyUserData);
      } else {
        LOG.info("Moving VSCode user-data folder {} out of workspace to {}", legacyUserData, userData);
        fileAccess.mkdirs(userData.getParent());
        fileAccess.move(legacyUserData, userData);
      }
    } catch (CliException e) {
      throw e;
    } catch (RuntimeException e) {
      // this is only house-keeping (e.g. files may be locked on Windows) and must never prevent the IDE from starting
      LOG.warn("Failed to remove obsolete VSCode user-data folder {} from workspace. You can delete it manually.", legacyUserData, e);
    }
  }

  @Override
  public Map<Path, Path> getWorkspaceRedirects(Path workspaceFolder) {

    // the settings still provide the user settings template in the legacy location inside the workspace
    return Map.of(workspaceFolder.resolve(LEGACY_USER_DATA), getUserDataPath());
  }

  @Override
  protected void configureToolArgs(ProcessContext pc, ProcessMode processMode, List<String> args) {

    if (this.context.getSystemInfo().isWsl()) {
      pc.withEnvVar("DONT_PROMPT_WSL_INSTALL", "1");
    }
    pc.addArg("--new-window");
    if (Boolean.TRUE.equals(IdeVariables.VSCODE_PROFILE_ENABLED.get(this.context))) {
      // Use a named profile (not --user-data-dir) so VS Code keeps its IPC lock at the default location.
      // This lets the OS-level vscode:// protocol handler (OAuth callbacks e.g. GitHub/Copilot) find the
      // already-running IDEasy window. Each project and workspace gets its own profile for isolated auth and settings.
      pc.addArg("--profile=" + getProfileName());
    } else {
      pc.addArg("--user-data-dir=" + getUserDataPath());
      pc.addArg("--shared-data-dir=" + getSharedDataPath());
    }
    pc.addArg("--extensions-dir=" + getPluginsInstallationPath());
    pc.addArg(getOpenPath());
    super.configureToolArgs(pc, processMode, args);
  }

}
