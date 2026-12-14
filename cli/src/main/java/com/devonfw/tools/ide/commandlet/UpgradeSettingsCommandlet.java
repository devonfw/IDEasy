package com.devonfw.tools.ide.commandlet;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.environment.EnvironmentVariables;
import com.devonfw.tools.ide.environment.EnvironmentVariablesPropertiesFile;
import com.devonfw.tools.ide.environment.EnvironmentVariablesType;
import com.devonfw.tools.ide.environment.VariableLine;
import com.devonfw.tools.ide.io.FileAccess;
import com.devonfw.tools.ide.log.IdeLogLevel;
import com.devonfw.tools.ide.merge.DirectoryMerger;
import com.devonfw.tools.ide.tool.custom.CustomTools;
import com.devonfw.tools.ide.tool.custom.CustomToolsMapper;
import com.devonfw.tools.ide.tool.ide.IdeaBasedIdeToolCommandlet;
import com.devonfw.tools.ide.tool.mvn.Mvn;
import com.devonfw.tools.ide.variable.IdeVariables;
import com.devonfw.tools.ide.variable.VariableDefinition;

/**
 * {@link AbstractCommandlet} to upgrade settings after a migration from devonfw-ide to IDEasy.
 */
public class UpgradeSettingsCommandlet extends AbstractCommandlet {

  private static final Logger LOG = LoggerFactory.getLogger(UpgradeSettingsCommandlet.class);

  /**
   * A property name with this prefix is migrated by stripping the prefix (e.g. {@code plugin_url} becomes {@code url}).
   */
  private static final String LEGACY_PLUGIN_PREFIX = "plugin_";

  /**
   * The constructor.
   *
   * @param context the {@link IdeContext}.
   */
  public UpgradeSettingsCommandlet(IdeContext context) {

    super(context);
    addKeyword(getName());
  }

  @Override
  public String getName() {

    return "upgrade-settings";
  }

  @Override
  protected void doRun() {
    updateLegacyFolders();
    updateProperties();
    removeObsoleteWorkspaceTemplates();
    updateWorkspaceTemplates();
    updateLegacyKeys();
  }

  private void updateLegacyKeys() {
    LOG.info("Updating legacy keys if present...");

    Path settingsPath = context.getSettingsPath();
    context.getFileAccess().listChildrenMapped(settingsPath, toolDir -> {
      Path pluginsDir = toolDir.resolve(IdeContext.FOLDER_PLUGINS);
      if (context.getFileAccess().isExpectedFolder(pluginsDir)) {
        context.getFileAccess().listChildrenMapped(pluginsDir, pluginFile -> {
          if (Files.isRegularFile(pluginFile) && pluginFile.getFileName().toString().endsWith(IdeContext.EXT_PROPERTIES)) {
            updatePluginPropertiesFile(pluginFile);
          }
          return null;
        });
      }
      return null;
    });
  }

  private void updatePluginPropertiesFile(Path propertiesFilePath) {
    EnvironmentVariablesPropertiesFile environmentVariables = new EnvironmentVariablesPropertiesFile(null, EnvironmentVariablesType.CONF,
        propertiesFilePath, this.context);
    List<String> legacyNames = environmentVariables.collectVariables().stream().map(VariableLine::getName).filter(name -> name != null
        && name.startsWith(LEGACY_PLUGIN_PREFIX)).toList();
    for (String legacyName : legacyNames) {
      String name = legacyName.substring(LEGACY_PLUGIN_PREFIX.length());
      if (environmentVariables.getFlat(name) == null) {
        environmentVariables.rename(legacyName, name);
      }
    }
    environmentVariables.save();
  }

  private void updateLegacyFolders() {
    LOG.info("Updating legacy folders if present...");
    Path settingsPath = context.getSettingsPath();
    updateLegacyFolder(settingsPath, IdeContext.FOLDER_LEGACY_REPOSITORIES, IdeContext.FOLDER_REPOSITORIES);
    updateLegacyFolder(settingsPath, IdeContext.FOLDER_LEGACY_TEMPLATES, IdeContext.FOLDER_TEMPLATES);
    updateLegacyFolder(settingsPath.resolve(IdeContext.FOLDER_TEMPLATES).resolve(IdeContext.FOLDER_CONF), Mvn.MVN_CONFIG_LEGACY_FOLDER, Mvn.MVN_CONFIG_FOLDER);
  }

  private void updateLegacyFolder(Path folder, String legacyName, String newName) {
    FileAccess fileAccess = this.context.getFileAccess();
    Path legacyFolder = folder.resolve(legacyName);
    Path newFolder = folder.resolve(newName);
    if (fileAccess.isExpectedFolder(legacyFolder)) {
      try {
        if (!Files.exists(newFolder)) {
          fileAccess.move(legacyFolder, newFolder, StandardCopyOption.REPLACE_EXISTING);
          IdeLogLevel.SUCCESS.log(LOG, "Successfully renamed folder '{}' to '{}' in {}.", legacyName, newName, folder);
        }
      } catch (IllegalStateException e) {
        LOG.error("Error renaming folder {} to {} in {}", legacyName, newName, folder, e);
      }
    }
  }

  /**
   * Removes the {@link #findObsoleteWorkspaceTemplates() obsolete workspace templates} from the settings.
   */
  private void removeObsoleteWorkspaceTemplates() {
    LOG.info("Removing obsolete workspace templates if present...");
    FileAccess fileAccess = this.context.getFileAccess();
    for (Path template : findObsoleteWorkspaceTemplates()) {
      fileAccess.delete(template);
      IdeLogLevel.SUCCESS.log(LOG, "Removed obsolete template {} since IDEasy now generates this file itself.", template);
    }
  }

  /**
   * @return the {@link List} of obsolete workspace templates that exist in the settings and are removed by this commandlet. These are the properties
   *     templates of the JetBrains IDEs (e.g. {@code intellij/workspace/update/idea.properties}) since IDEasy now generates these files itself outside of the
   *     workspace (see #2531).
   */
  public List<Path> findObsoleteWorkspaceTemplates() {
    List<Path> templates = new ArrayList<>();
    Path settingsPath = this.context.getSettingsPath();
    for (AbstractCommandlet commandlet : this.context.getCommandletManager().getCommandlets()) {
      if (commandlet instanceof IdeaBasedIdeToolCommandlet ide) {
        Path templatesFolder = settingsPath.resolve(ide.getName()).resolve(IdeContext.FOLDER_WORKSPACE);
        for (String folder : List.of(IdeContext.FOLDER_SETUP, IdeContext.FOLDER_UPDATE)) {
          Path template = templatesFolder.resolve(folder).resolve(ide.getConfigurationFileName());
          if (Files.exists(template)) {
            templates.add(template);
          }
        }
      }
    }
    return templates;
  }

  private void updateWorkspaceTemplates() {
    LOG.info("Updating workspace templates (replace legacy variables and change variable syntax)...");

    FileAccess fileAccess = this.context.getFileAccess();
    DirectoryMerger merger = this.context.getWorkspaceMerger();
    Path settingsDir = this.context.getSettingsPath();
    Path workspaceDir = settingsDir.resolve(IdeContext.FOLDER_WORKSPACE);
    if (fileAccess.isExpectedFolder(workspaceDir)) {
      merger.upgrade(workspaceDir);
    }
    fileAccess.listChildrenMapped(settingsDir, child -> {
      Path childWorkspaceDir = child.resolve(IdeContext.FOLDER_WORKSPACE);
      if (fileAccess.isExpectedFolder(childWorkspaceDir)) {
        merger.upgrade(childWorkspaceDir);
      }
      return null;
    });
  }

  private void updateProperties() {
    // updates DEVON_IDE_CUSTOM_TOOLS to new ide-custom-tools.json
    String devonCustomTools = IdeVariables.DEVON_IDE_CUSTOM_TOOLS.get(this.context);
    if (devonCustomTools != null) {
      CustomTools customTools = CustomToolsMapper.parseCustomToolsFromLegacyConfig(devonCustomTools);
      if (customTools != null) {
        CustomToolsMapper.get().saveJsonToFolder(customTools, this.context.getSettingsPath());
      }
    }

    // update properties (devon.properties -> ide.properties, convert legacy properties)
    EnvironmentVariables environmentVariables = context.getVariables();
    while (environmentVariables != null) {
      if (environmentVariables instanceof EnvironmentVariablesPropertiesFile environmentVariablesProperties) {
        updateProperties(environmentVariablesProperties);
      }
      environmentVariables = environmentVariables.getParent();
    }
    Path templatesPath = this.context.getSettingsTemplatePath();
    if (templatesPath == null) {
      return;
    }

    Path templatePropertiesDir = templatesPath.resolve(IdeContext.FOLDER_CONF);
    if (Files.exists(templatePropertiesDir)) {
      EnvironmentVariablesPropertiesFile environmentVariablesProperties = new EnvironmentVariablesPropertiesFile(null, EnvironmentVariablesType.CONF,
          templatePropertiesDir, null, this.context);
      updateProperties(environmentVariablesProperties);
    }
  }

  private void updateProperties(EnvironmentVariablesPropertiesFile environmentVariables) {
    Path propertiesFilePath = environmentVariables.getPropertiesFilePath();
    if (environmentVariables.getLegacyConfiguration() != null) {
      if (environmentVariables.getType() == EnvironmentVariablesType.SETTINGS) {
        // adds disabled legacySupportEnabled variable if missing in ide.properties
        environmentVariables.set(IdeVariables.IDE_VARIABLE_SYNTAX_LEGACY_SUPPORT_ENABLED.getName(), "false", false);
      }
      environmentVariables.remove(IdeVariables.DEVON_IDE_CUSTOM_TOOLS.getName());
      for (VariableDefinition<?> var : IdeVariables.VARIABLES) {
        String legacyName = var.getLegacyName();
        if (legacyName != null) {
          String value = environmentVariables.get(legacyName);
          if (value != null) {
            String name = var.getName();
            String newValue = environmentVariables.get(name);
            if (newValue == null) {
              environmentVariables.set(name, value, environmentVariables.isExported(name));
            }
          }
          environmentVariables.remove(legacyName);
        }
      }
      updatePropertiesLegacyEdition(environmentVariables, "INTELLIJ_EDITION_TYPE", "INTELLIJ_EDITION", this::mapLegacyIntellijEdition);
      updatePropertiesLegacyEdition(environmentVariables, "ECLIPSE_EDITION_TYPE", "ECLIPSE_EDITION", this::mapLegacyEclipseEdition);
      cleanupLegacyProperties();
      environmentVariables.save();
      this.context.getFileAccess().backup(environmentVariables.getLegacyPropertiesFilePath());
    }
  }

  private String mapLegacyIntellijEdition(String legacyEdition) {

    return switch (legacyEdition) {
      case "U" -> "ultimate";
      case "C" -> "intellij";
      default -> {
        LOG.warn("Undefined legacy edition {}", legacyEdition);
        yield "intellij";
      }
    };
  }

  private String mapLegacyEclipseEdition(String legacyEdition) {

    return switch (legacyEdition) {
      case "java" -> "eclipse";
      case "jee" -> "jee";
      case "cpp" -> "cpp";
      default -> {
        LOG.warn("Undefined legacy edition {}", legacyEdition);
        yield "eclipse";
      }
    };
  }

  private static void updatePropertiesLegacyEdition(EnvironmentVariablesPropertiesFile environmentVariables, String legacyEditionVariable,
      String newEditionVariable, Function<String, String> editionMapper) {

    String legacyEdition = environmentVariables.get(legacyEditionVariable);
    if (legacyEdition != null) {
      String newEdition = environmentVariables.get(newEditionVariable);
      if (newEdition == null) {
        environmentVariables.set(newEditionVariable, editionMapper.apply(legacyEdition), false);
      }
      environmentVariables.remove(legacyEditionVariable);
    }
  }

  private void cleanupLegacyProperties() {
    LOG.info("Cleaning up legacy properties...");

    Path settingsPath = context.getSettingsPath();
    Path repositoriesPath = settingsPath.resolve(IdeContext.FOLDER_REPOSITORIES);

    FileAccess fileAccess = this.context.getFileAccess();
    if (fileAccess.isExpectedFolder(repositoriesPath)) {
      fileAccess.listChildrenMapped(repositoriesPath, child -> {
        try {
          if (Files.isRegularFile(child) && child.getFileName().toString().endsWith(".properties")) {
            updateRepositoryPropertiesFile(child);
          }
        } catch (IOException e) {
          throw new RuntimeException(e);
        }
        return null;
      });
    }
  }

  private void updateRepositoryPropertiesFile(Path filePath) throws IOException {
    List<String> lines = Files.readAllLines(filePath);
    boolean updated = false;

    for (int i = 0; i < lines.size(); i++) {
      String line = lines.get(i).trim();
      if (line.startsWith("git.url=") || line.startsWith("git-url")) {
        String gitUrl = line.substring(line.indexOf("=") + 1).trim();
        lines.set(i, "git_url=" + gitUrl);
        updated = true;
        continue;
      }
      if (line.startsWith("eclipse=import")) {
        lines.set(i, "import=eclipse");
        updated = true;
      }
    }
    if (updated) {
      try {
        Files.write(filePath, lines, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
        IdeLogLevel.SUCCESS.log(LOG, "Successfully updated repository configuration file {}", filePath);
      } catch (IOException e) {
        LOG.error("Failed to write updated repository configuration file {}", filePath);
        throw e;
      }
    }
  }
}
