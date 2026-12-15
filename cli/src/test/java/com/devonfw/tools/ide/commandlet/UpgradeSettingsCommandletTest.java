package com.devonfw.tools.ide.commandlet;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.tool.custom.CustomTool;
import com.devonfw.tools.ide.tool.custom.CustomTools;
import com.devonfw.tools.ide.tool.custom.CustomToolsMapper;

/**
 * Test of {@link UpgradeSettingsCommandlet} .
 */
class UpgradeSettingsCommandletTest extends AbstractIdeContextTest {

  private static final String PROJECT_UPGRADE_SETTINGS = "upgrade-settings";
  private final IdeTestContext context = newContext(PROJECT_UPGRADE_SETTINGS);
  private static final Path UPGRADE_SETTINGS_PATH = TEST_PROJECTS_COPY.resolve(PROJECT_UPGRADE_SETTINGS).resolve("project");

  /**
   * Test of {@link UpgradeSettingsCommandlet}.
   */
  @Test
  void testUpdateSettings() {
    // arrange
    UpgradeSettingsCommandlet upgradeSettingsCommandlet = new UpgradeSettingsCommandlet(context);
    // act
    upgradeSettingsCommandlet.run();
    // assert
    verifyUpdateLegacyFolders();
    verifyUpdateProperties();
    verifyUpdateWorkspaceTemplates();
  }

  /**
   * Tests that {@link UpgradeSettingsCommandlet} removes the obsolete JetBrains properties templates (e.g. {@code idea.properties}) from the settings since
   * IDEasy now generates these files itself outside of the workspace (see #2531).
   */
  @Test
  void testRemovesObsoleteJetBrainsPropertiesTemplates() {

    // arrange
    UpgradeSettingsCommandlet upgradeSettingsCommandlet = new UpgradeSettingsCommandlet(this.context);
    Path settings = UPGRADE_SETTINGS_PATH.resolve(IdeContext.FOLDER_SETTINGS);

    // act
    upgradeSettingsCommandlet.run();

    // assert
    assertThat(settings.resolve("intellij/workspace/update/idea.properties")).doesNotExist();
    assertThat(settings.resolve("android-studio/workspace/setup/studio.properties")).doesNotExist();
    assertThat(settings.resolve("pycharm/workspace/update/pycharm.properties")).doesNotExist();
    // other templates next to them are kept
    assertThat(settings.resolve("intellij/workspace/update/user.properties")).exists();
  }

  /**
   * Tests upgrading settings without a templates or legacy devon folder.
   *
   * @throws IOException if deleting the test directories fails.
   */
  @Test
  void testUpdateSettingsWithoutTemplates() throws IOException {
    // arrange
    Path settingsPath = UPGRADE_SETTINGS_PATH.resolve(IdeContext.FOLDER_SETTINGS);

    deleteDirectory(settingsPath.resolve("templates"));
    deleteDirectory(settingsPath.resolve("devon"));

    UpgradeSettingsCommandlet upgradeSettingsCommandlet = new UpgradeSettingsCommandlet(context);
    Path workspaceTemplate = settingsPath.resolve("workspace/testVariableSyntax.txt");

    // act
    upgradeSettingsCommandlet.run();

    // assert
    assertThat(workspaceTemplate).exists().content()
        .contains("$[IDE_HOME]")
        .contains("$[MVN_VERSION]")
        .doesNotContain("${IDE_HOME}")
        .doesNotContain("${MVN_VERSION}");

    assertThat(settingsPath.resolve("ide.properties")).exists().content()
        .contains("IDE_VARIABLE_SYNTAX_LEGACY_SUPPORT_ENABLED=false");

    assertThat(settingsPath.resolve(CustomToolsMapper.get().getStandardFilename())).exists();
  }

  private void deleteDirectory(Path directory) throws IOException {
    if (Files.notExists(directory)) {
      return;
    }

    try (var paths = Files.walk(directory)) {
      for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
        Files.delete(path);
      }
    }
  }

  private void verifyUpdateProperties() {
    assertThat(UPGRADE_SETTINGS_PATH.resolve("home/.ide/ide.properties")).exists();

    assertThat(UPGRADE_SETTINGS_PATH.resolve("settings/ide.properties"))
        .exists()
        .content()
        .contains("INTELLIJ_EDITION=ultimate")
        .doesNotContain("INTELLIJ_EDITION_TYPE")
        .contains("IDE_VARIABLE_SYNTAX_LEGACY_SUPPORT_ENABLED=false");

    assertThat(UPGRADE_SETTINGS_PATH.resolve("workspaces/main/ide.properties")).exists();

    // assert that file content was changed
    assertThat(UPGRADE_SETTINGS_PATH.resolve("conf/ide.properties"))
        .exists()
        .content()
        .contains("MVN_VERSION=test");

    // devon.properties have been deleted (moved to backup)
    assertThat(UPGRADE_SETTINGS_PATH.resolve("home/devon.properties")).doesNotExist();
    assertThat(UPGRADE_SETTINGS_PATH.resolve("settings/devon.properties")).doesNotExist();
    assertThat(UPGRADE_SETTINGS_PATH.resolve("workspaces/main/devon.properties")).doesNotExist();
    assertThat(UPGRADE_SETTINGS_PATH.resolve("conf/devon.properties")).doesNotExist();
    verifyCustomToolsJson();
  }

  private void verifyCustomToolsJson() {
    // arrange
    UpgradeSettingsCommandlet upgradeSettingsCommandlet = new UpgradeSettingsCommandlet(context);
    CustomToolsMapper mapper = CustomToolsMapper.get();
    // act
    upgradeSettingsCommandlet.run();
    // assert

    Path customToolsJsonFile = UPGRADE_SETTINGS_PATH.resolve("settings").resolve(mapper.getStandardFilename());
    // assert that ide-custom-tools.json exists
    assertThat(customToolsJsonFile).exists();
    CustomTools customTools = mapper.loadJson(customToolsJsonFile);
    //assert that ide-custom-tools.json has the correct content
    assertThat(customTools.url()).isEqualTo("https://host.tld/projects/my-project");
    assertThat(customTools.tools()).containsExactly(new CustomTool("jboss-eap", "7.1.4.GA", true, true, null),
        new CustomTool("firefox", "70.0.1", false, false, null));
  }

  private void verifyUpdateLegacyFolders() {
    assertThat(UPGRADE_SETTINGS_PATH.resolve("settings/repositories/IDEasy.properties")).exists();
    assertThat(UPGRADE_SETTINGS_PATH.resolve("settings/templates/conf/ide.properties")).exists();
    assertThat(UPGRADE_SETTINGS_PATH.resolve("settings/templates/conf/mvn/settings.xml")).exists();
  }

  private void verifyUpdateWorkspaceTemplates() {
    // arrange
    UpgradeSettingsCommandlet upgradeSettingsCommandlet = new UpgradeSettingsCommandlet(context);
    // act
    upgradeSettingsCommandlet.run();
    //assert
    assertThat(UPGRADE_SETTINGS_PATH.resolve("settings/workspace/testVariableSyntax.txt")).exists().content().contains("$[IDE_HOME]").contains("$[MVN_VERSION]")
        .contains("$[IDE_HOME]/conf/mvn/settings.xml").doesNotContain("${IDE_HOME}").doesNotContain("${MVN_VERSION}");

    Path jsonWorkspaceTemplate = UPGRADE_SETTINGS_PATH.resolve(
        "settings/vscode/workspace/update/.vscode/settings.json");

    assertThat(jsonWorkspaceTemplate).exists().content()
        .contains("/*")
        .contains("* Keep the configured JDK in sync")
        .contains("* with the IDEasy Java installation.")
        .contains("*/")
        .contains("$[IDE_HOME]/software/java")
        .contains("// enable automatic formatting")
        .contains("\"editor.formatOnSave\"")
        .doesNotContain("${IDE_HOME}");

    verifyLoggingOfXmlFiles();
  }

  private void verifyLoggingOfXmlFiles() {
    Path workspace = UPGRADE_SETTINGS_PATH.resolve(IdeContext.FOLDER_SETTINGS).resolve("intellij").resolve(IdeContext.FOLDER_WORKSPACE).resolve("TestXml.xml")
        .toAbsolutePath();
    //assert
    assertThat(context).logAtWarning().hasMessage(
        "The XML file " + workspace + " does not contain the XML merge namespace and seems outdated. For details see:\n"
            + "https://github.com/devonfw/IDEasy/blob/main/documentation/configurator.adoc#xml-merger");
  }
}
