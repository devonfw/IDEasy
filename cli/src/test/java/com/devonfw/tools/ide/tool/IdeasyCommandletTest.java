package com.devonfw.tools.ide.tool;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;

import com.devonfw.tools.ide.commandlet.UpgradeMode;
import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.environment.EnvironmentVariables;
import com.devonfw.tools.ide.environment.EnvironmentVariablesType;
import com.devonfw.tools.ide.git.GitContext;
import com.devonfw.tools.ide.io.FileAccess;
import com.devonfw.tools.ide.io.FileAccessImpl;
import com.devonfw.tools.ide.migration.v2026.Mig202610001;
import com.devonfw.tools.ide.os.SystemInfo;
import com.devonfw.tools.ide.os.SystemInfoMock;
import com.devonfw.tools.ide.os.WindowsHelper;
import com.devonfw.tools.ide.os.WindowsPathSyntax;
import com.devonfw.tools.ide.variable.IdeVariables;
import com.devonfw.tools.ide.version.VersionIdentifier;


/**
 * Test of {@link IdeasyCommandlet}.
 */
class IdeasyCommandletTest extends AbstractIdeContextTest {

  /** Test of {@link IdeasyCommandlet#removeObsoleteEntryFromWindowsPath(String)}. */
  @Test
  void testRemoveObsoleteEntryFromWindowsPath() {

    assertThat(IdeasyCommandlet.removeObsoleteEntryFromWindowsPath("C:\\projects\\_ide\\bin;C:\\Windows\\System32;C:\\Program Files\\Git\\cmd")).isEqualTo(
        "C:\\Windows\\System32;C:\\Program Files\\Git\\cmd");
    assertThat(IdeasyCommandlet.removeObsoleteEntryFromWindowsPath("C:\\Windows\\System32;C:\\Program Files\\Git\\cmd;C:\\projects\\_ide\\bin")).isEqualTo(
        "C:\\Windows\\System32;C:\\Program Files\\Git\\cmd");
    assertThat(IdeasyCommandlet.removeObsoleteEntryFromWindowsPath("C:\\Windows\\System32;C:\\projects\\_ide\\bin;C:\\Program Files\\Git\\cmd")).isEqualTo(
        "C:\\Windows\\System32;C:\\Program Files\\Git\\cmd");
    String path = "C:\\Windows\\System32;C:\\projects\\_ide\\installation\\bin;C:\\Program Files\\Git\\cmd";
    assertThat(IdeasyCommandlet.removeObsoleteEntryFromWindowsPath(
        "C:\\Windows\\System32;C:\\projects\\_ide\\bin;C:\\projects\\_ide\\installation\\bin;C:\\Program Files\\Git\\cmd")).isEqualTo(path);
    assertThat(IdeasyCommandlet.removeObsoleteEntryFromWindowsPath(path)).isEqualTo(path);
  }

  /**
   * Tests if the installation on windows did not add a 2nd path to IDEasy to the PATH environment variable and instead removed the old one and updated it.
   * See:
   * <a href="https://github.com/devonfw/IDEasy/issues/1559">#1559</a> for reference.
   */
  @Test
  void testInstallDoesNotAddPathEntryTwiceOnWindows() {
    // arrange
    SystemInfo systemInfo = SystemInfoMock.of("windows");
    IdeTestContext context = newContext("install");
    context.setIdeRoot(null);
    context.setSystemInfo(systemInfo);
    context.getStartContext().setForceMode(true);
    WindowsHelper helper = context.getWindowsHelper();
    String originalPath = helper.getUserEnvironmentValue("PATH");
    context.getFileAccess().copy(Path.of("src/main/package/gui"), context.getUserHome().resolve("Downloads/ide-cli"));
    IdeasyCommandlet ideasy = new IdeasyCommandlet(context);
    // act
    ideasy.installIdeasy(context.getUserHome().resolve("Downloads/ide-cli"));
    String newPath = originalPath.replace("C:\\projects\\_ide\\installation\\bin;", "");
    // assert
    assertThat(helper.getUserEnvironmentValue("PATH")).isEqualTo(newPath + ";" + context.getUserHome().resolve("projects/_ide/installation/bin"));
  }

  /**
   * Test of {@link IdeasyCommandlet#installIdeasy(Path)}.
   *
   * @param os to use
   */
  @ParameterizedTest
  @ValueSource(strings = { "windows", "mac", "linux" })
  void testInstallIdeasy(String os) {

    // arrange
    SystemInfo systemInfo = SystemInfoMock.of(os);
    IdeTestContext context = newContext("install");
    context.setIdeRoot(null);
    context.setSystemInfo(systemInfo);
    context.getStartContext().setForceMode(true);
    // Git longpaths is only configured when Git is installed; model that Git is present for this test
    GitContext mockGitContext = Mockito.mock(GitContext.class);
    Mockito.when(mockGitContext.findGit()).thenReturn(Path.of("git"));
    context.setGitContext(mockGitContext);
    WindowsHelper helper = context.getWindowsHelper();
    String originalPath = helper.getUserEnvironmentValue("PATH");
    if (systemInfo.isWindows()) {
      helper.setUserEnvironmentValue("PATH", "C:\\projects\\_ide\\installation\\bin;" + originalPath);
    }
    Path ideRoot = context.getUserHome().resolve("projects");
    String addedRcLines =
        "source \"$IDE_ROOT/_ide/installation/functions\"\n";
    if (!systemInfo.isWindows()) {
      addedRcLines = "export IDE_ROOT=\"" + WindowsPathSyntax.MSYS.format(ideRoot) + "\"\n" + addedRcLines;
    }
    Path idePath = ideRoot.resolve("_ide");
    Path installationPath = idePath.resolve("installation");
    Path releasePath = idePath.resolve("software/maven/ideasy/ideasy/SNAPSHOT");
    Path gitconfigPath = context.getUserHome().resolve(".gitconfig");
    FileAccess fileAccess = new FileAccessImpl(context);
    fileAccess.writeFileContent("", gitconfigPath);
    fileAccess.copy(Path.of("src/main/package/gui"), context.getUserHome().resolve("Downloads/ide-cli"));
    IdeasyCommandlet ideasy = new IdeasyCommandlet(context);
    // act
    ideasy.installIdeasy(context.getUserHome().resolve("Downloads/ide-cli"));
    // assert
    verifyInstallation(installationPath);
    verifyInstallation(releasePath);
    if (systemInfo.isWindows()) {
      assertThat(helper.getUserEnvironmentValue("IDE_ROOT")).isEqualTo(ideRoot.toString());
      String newPath = originalPath.replace("C:\\projects\\_ide\\installation\\bin;", "");
      assertThat(helper.getUserEnvironmentValue("PATH")).isEqualTo(newPath + ";" + context.getUserHome().resolve("projects/_ide/installation/bin"));
      assertThat(context.getUserHome().resolve(".gitconfig")).hasContent("[core]\nlongpaths = true");
    }
    assertThat(context.getUserHome().resolve(".bashrc")).hasContent(addedRcLines);
    assertThat(context.getUserHome().resolve(".zshrc")).hasContent("#already exists\n"
        + "autoload -U +X bashcompinit && bashcompinit\n"
        + "alias devon=\"source ~/.devon/devon\"\n"
        + "devon\n"
        + "source ~/.devon/autocomplete\n"
        + addedRcLines);
    verifyDesktopShortcut(context, systemInfo, installationPath);
  }

  private void verifyDesktopShortcut(IdeTestContext context, SystemInfo systemInfo, Path installationPath) {

    if (systemInfo.isLinux()) {
      Path desktopFile = context.getUserHome().resolve(".local/share/applications/ideasy-gui.desktop");
      assertThat(desktopFile).exists();
      assertThat(desktopFile).content()
          .contains("Exec=" + installationPath.resolve("bin/ideasy") + " gui")
          .contains("Icon=" + installationPath.resolve("gui/icon.png"));
    } else if (systemInfo.isMac()) {
      Path commandFile = context.getUserHome().resolve("Applications/IDEasy.command");
      assertThat(commandFile).exists();
      assertThat(commandFile).content()
          .contains(installationPath.resolve("bin/ideasy").toString())
          .contains("gui");
    } else if (systemInfo.isWindows()) {
      Assumptions.assumeTrue(System.getProperty("os.name", "").toLowerCase().startsWith("win"),
          "Skipped: .lnk creation requires PowerShell, which is only available on Windows");
      assertThat(context.getUserHome().resolve("Desktop/IDEasy.lnk")).exists();
      assertThat(context.getUserHome().resolve(
          "AppData/Roaming/Microsoft/Windows/Start Menu/Programs/IDEasy.lnk")).exists();
    }
  }

  /**
   * Tests that the GUI shortcuts on Windows are only created if enabled via {@link IdeVariables#IDEASY_CREATE_DESKTOP_SHORTCUT} and
   * {@link IdeVariables#IDEASY_CREATE_STARTMENU_SHORTCUT} that are passed from the checkboxes of the MSI installer.
   *
   * @param createDesktopShortcut whether the desktop shortcut checkbox is checked.
   * @param createStartMenuShortcut whether the Start Menu shortcut checkbox is checked.
   */
  @ParameterizedTest
  @CsvSource({ "true, true", "false, true", "true, false", "false, false" })
  void testInstallIdeasyWithShortcutSelectionOnWindows(boolean createDesktopShortcut, boolean createStartMenuShortcut) {

    // arrange
    SystemInfo systemInfo = SystemInfoMock.of("windows");
    IdeTestContext context = newContext("install");
    context.setIdeRoot(null);
    context.setSystemInfo(systemInfo);
    context.getStartContext().setForceMode(true);
    EnvironmentVariables variables = context.getVariables().getByType(EnvironmentVariablesType.CONF);
    variables.set(IdeVariables.IDEASY_CREATE_DESKTOP_SHORTCUT.getName(), Boolean.toString(createDesktopShortcut));
    variables.set(IdeVariables.IDEASY_CREATE_STARTMENU_SHORTCUT.getName(), Boolean.toString(createStartMenuShortcut));
    Path gitconfigPath = context.getUserHome().resolve(".gitconfig");
    FileAccess fileAccess = new FileAccessImpl(context);
    fileAccess.writeFileContent("", gitconfigPath);
    fileAccess.copy(Path.of("src/main/package/gui"), context.getUserHome().resolve("Downloads/ide-cli"));
    IdeasyCommandlet ideasy = new IdeasyCommandlet(context);
    // act
    ideasy.installIdeasy(context.getUserHome().resolve("Downloads/ide-cli"));
    // assert
    Assumptions.assumeTrue(System.getProperty("os.name", "").toLowerCase().startsWith("win"),
        "Skipped: .lnk creation requires PowerShell, which is only available on Windows");
    assertThat(Files.exists(context.getUserHome().resolve("Desktop/IDEasy.lnk"))).as("desktop shortcut exists")
        .isEqualTo(createDesktopShortcut);
    assertThat(Files.exists(context.getUserHome().resolve("AppData/Roaming/Microsoft/Windows/Start Menu/Programs/IDEasy.lnk")))
        .as("Start Menu shortcut exists").isEqualTo(createStartMenuShortcut);
  }

  /**
   * Test that {@link IdeasyCommandlet#installIdeasy(Path)} updates {@link IdeContext#getIdeRoot()} to the derived installation target when {@code IDE_ROOT} is
   * not set in the environment (as is the case during a fresh MSI installation). This ensures downstream code reading {@link IdeContext#getIdeRoot()} during
   * the same install run gets a consistent value. See <a href="https://github.com/devonfw/IDEasy/issues/1517">#1517</a> for reference.
   */
  @Test
  void testInstallIdeasyUpdatesIdeRoot() {

    // arrange
    SystemInfo systemInfo = SystemInfoMock.of("windows");
    IdeTestContext context = newContext("install");
    context.setIdeRoot(null);
    context.setSystemInfo(systemInfo);
    context.getStartContext().setForceMode(true);
    Path gitconfigPath = context.getUserHome().resolve(".gitconfig");
    FileAccess fileAccess = new FileAccessImpl(context);
    fileAccess.writeFileContent("", gitconfigPath);
    fileAccess.copy(Path.of("src/main/package/gui"), context.getUserHome().resolve("Downloads/ide-cli"));
    Path ideRoot = context.getUserHome().resolve("projects");
    IdeasyCommandlet ideasy = new IdeasyCommandlet(context);
    assertThat(context.getIdeRoot()).as("IDE_ROOT is not set before install").isNull();
    // act
    ideasy.installIdeasy(context.getUserHome().resolve("Downloads/ide-cli"));
    // assert
    assertThat(context.getIdeRoot()).isEqualTo(ideRoot);
  }

  /**
   * Test of {@link IdeasyCommandlet#configureWindowsTerminalGitBash()}, also when {@code IDE_ROOT} is not yet set, as is the case during MSI installation.
   *
   * @param ideRootSet whether {@code IDE_ROOT} is set on the context.
   */
  @ParameterizedTest
  @ValueSource(booleans = { true, false })
  void testConfigureWindowsTerminalGitBash(boolean ideRootSet) {

    // arrange
    SystemInfo systemInfo = SystemInfoMock.of("windows");
    IdeTestContext context = newContext("install");
    context.setSystemInfo(systemInfo);
    if (!ideRootSet) {
      context.setIdeRoot(null);
    }
    IdeasyCommandlet ideasy = new IdeasyCommandlet(context);

    // act
    ideasy.configureWindowsTerminalGitBash();

    // assert
    Path settingsPath = ideasy.getWindowsTerminalSettingsPath();
    assertThat(settingsPath).exists();
    assertThat(settingsPath).content().contains("\"name\" : \"Git Bash\"");
    assertThat(settingsPath).content().contains("\"guid\" : \"{2ece5bfe-50ed-5f3a-ab87-5cd4baafed2b}\"");
  }

  /**
   * Tests if the installation on windows did not add a second `longpaths = true` entry to the `.gitconfig` file when installing IDEasy multiple times. See:
   * <a href="https://github.com/devonfw/IDEasy/issues/1823">#1823</a> for reference.
   */
  @Test
  void testInstallIdeasyTwiceDoesNotDuplicateGitLongpaths() {
    // arrange
    SystemInfo systemInfo = SystemInfoMock.of("windows");
    IdeTestContext context = newContext("install");
    context.setIdeRoot(null);
    context.setSystemInfo(systemInfo);
    context.getStartContext().setForceMode(true);
    // Git longpaths is only configured when Git is installed; model that Git is present for this test
    GitContext mockGitContext = Mockito.mock(GitContext.class);
    Mockito.when(mockGitContext.findGit()).thenReturn(Path.of("git"));
    context.setGitContext(mockGitContext);
    Path gitconfigPath = context.getUserHome().resolve(".gitconfig");
    context.getFileAccess().copy(Path.of("src/main/package/gui"), context.getUserHome().resolve("Downloads/ide-cli"));
    IdeasyCommandlet ideasy = new IdeasyCommandlet(context);
    // act
    ideasy.installIdeasy(context.getUserHome().resolve("Downloads/ide-cli"));
    ideasy.installIdeasy(context.getUserHome().resolve("Downloads/ide-cli"));
    // assert
    assertThat(gitconfigPath).content().contains("[core]");
    assertThat(gitconfigPath).content().containsOnlyOnce("longpaths = true");
    assertThat(gitconfigPath).content().doesNotContain("longpaths = false");
  }

  /**
   * Test that the icon migration regenerates the desktop shortcut on upgrade, so existing installations keep a valid icon path (see #2567).
   */
  @Test
  void testIconMigrationRefreshesDesktopShortcut() throws Exception {

    // arrange
    SystemInfo systemInfo = SystemInfoMock.of("linux");
    IdeTestContext context = newContext("install");
    context.setSystemInfo(systemInfo);
    context.setIdeRoot(context.getUserHome().resolve("projects"));
    Path installationPath = context.getIdeInstallationPath();

    // simulate a stale shortcut (or none) from a previous version
    Path desktopFile = context.getUserHome().resolve(".local/share/applications/ideasy-gui.desktop");
    context.getFileAccess().mkdirs(desktopFile.getParent());
    context.getFileAccess().writeFileContent("stale icon path", desktopFile);

    // provide the template the refresh step reads from the (new) installation
    Path template = Path.of("src/main/package/gui/linux/ideasy-gui.desktop");
    Path templateTarget = installationPath.resolve("gui/linux/ideasy-gui.desktop");
    context.getFileAccess().mkdirs(templateTarget.getParent());
    context.getFileAccess().writeFileContent(Files.readString(template), templateTarget);

    Mig202610001 migration = new Mig202610001();

    // act
    migration.run(context);

    // assert
    assertThat(desktopFile).content()
        .contains("Exec=" + installationPath.resolve("bin/ideasy") + " gui")
        .contains("Icon=" + installationPath.resolve("gui/icon.png"));
  }

  /**
   * Test that the icon migration on Windows only refreshes GUI shortcuts that already exist. A missing shortcut may be the choice of the user made via the
   * checkboxes of the MSI installer. That choice is not persisted, so the migration must not create the shortcut.
   *
   * @param desktopShortcutExists whether the desktop shortcut exists before the migration.
   * @param startMenuShortcutExists whether the Start Menu shortcut exists before the migration.
   */
  @ParameterizedTest
  @CsvSource({ "true, true", "true, false", "false, true", "false, false" })
  void testIconMigrationOnlyRefreshesExistingShortcutsOnWindows(boolean desktopShortcutExists, boolean startMenuShortcutExists) {

    // arrange
    IdeTestContext context = newContext("install");
    context.setSystemInfo(SystemInfoMock.of("windows"));
    context.setIdeRoot(context.getUserHome().resolve("projects"));
    Path desktopShortcut = context.getUserHome().resolve("Desktop/IDEasy.lnk");
    Path startMenuShortcut = context.getUserHome().resolve("AppData/Roaming/Microsoft/Windows/Start Menu/Programs/IDEasy.lnk");
    createStaleShortcut(context, desktopShortcut, desktopShortcutExists);
    createStaleShortcut(context, startMenuShortcut, startMenuShortcutExists);
    Mig202610001 migration = new Mig202610001();

    // act
    migration.run(context);

    // assert
    verifyShortcutRefreshed(context, desktopShortcut, desktopShortcutExists);
    verifyShortcutRefreshed(context, startMenuShortcut, startMenuShortcutExists);
  }

  private void createStaleShortcut(IdeTestContext context, Path shortcut, boolean exists) {

    if (exists) {
      context.getFileAccess().mkdirs(shortcut.getParent());
      context.getFileAccess().writeFileContent("stale", shortcut);
    }
  }

  private void verifyShortcutRefreshed(IdeTestContext context, Path shortcut, boolean expected) {

    assertThat(Files.exists(shortcut)).as("shortcut exists: %s", shortcut).isEqualTo(expected);
    // matches the outcome of both success and failure, as PowerShell is only available on real Windows systems
    String message = "shortcut at " + shortcut;
    if (expected) {
      assertThat(context).log().hasMessageContaining(message);
    } else {
      assertThat(context).log().hasNoMessageContaining(message);
    }
  }

  /**
   * Test of {@link IdeasyCommandlet#checkIfUpdateIsAvailable()} with same snapshot versions.
   */
  @Test
  void testCheckIfUpdateIsAvailableWithSameSnapshotVersions() {

    // arrange
    IdeTestContext context = newContext("install");
    context.getStartContext().setOfflineMode(false);
    IdeasyCommandlet ideasy = new IdeasyCommandlet(context) {
      @Override
      protected EditionAndVersion computeInstalledEditionAndVersion() {
        return new EditionAndVersion("ideasy", VersionIdentifier.ofRequired("2025.04.002-04_17_02-SNAPSHOT"));
      }

      @Override
      public VersionIdentifier getLatestVersion() {
        return VersionIdentifier.ofRequired("2025.04.002-20250417.024201-5");
      }
    };

    // act
    boolean updateAvailable = ideasy.checkIfUpdateIsAvailable();

    // assert
    assertThat(updateAvailable).isFalse();
    assertThat(context).logAtSuccess().hasMessage("You are using the latest snapshot version of IDEasy and no update is available.");
  }

  /**
   * Test of {@link IdeasyCommandlet#checkIfUpdateIsAvailable()} with different snapshot versions.
   */
  @Test
  void testCheckIfUpdateIsAvailableWithDifferentSnapshotVersions() {

    // arrange
    IdeTestContext context = newContext("install");
    context.getStartContext().setOfflineMode(false);
    IdeasyCommandlet ideasy = new IdeasyCommandlet(context) {
      @Override
      protected EditionAndVersion computeInstalledEditionAndVersion() {
        return new EditionAndVersion("ideasy", VersionIdentifier.ofRequired("2025.04.002-04_17_02-SNAPSHOT"));
      }

      @Override
      public VersionIdentifier getLatestVersion() {
        return VersionIdentifier.ofRequired("2026.05.001-20260519.032313-17");
      }
    };

    // act
    boolean updateAvailable = ideasy.checkIfUpdateIsAvailable();

    // assert
    assertThat(updateAvailable).isTrue();
    assertThat(context).logAtInteraction()
        .hasMessageContaining("version 2026.05.001-20260519.032313-17 is available. Please run the following command to upgrade to the latest version:\n"
            + "ide upgrade");
  }

  /**
   * Tests that upgrading is skipped when the installed and latest snapshot versions represent the same build.
   */
  @Test
  void testUpgradeDoesNothingWhenInstalledIsLatestSnapshotBuild() {

    // arrange
    String installedVersion = "2026.11.001-11_04_08-SNAPSHOT";
    String latestVersion = "2026.11.001-20261104.085951-7";
    IdeTestContext context = newContext("install");
    context.getStartContext().setForceMode(true);
    IdeasyCommandlet ideasy = new IdeasyCommandlet(context, UpgradeMode.SNAPSHOT) {
      @Override
      protected EditionAndVersion computeInstalledEditionAndVersion() {
        return new EditionAndVersion("ideasy", VersionIdentifier.ofRequired(installedVersion));
      }
    };
    VersionIdentifier latestVersionId = VersionIdentifier.ofRequired(latestVersion);

    // act
    ToolInstallRequest request = new ToolInstallRequest(false);
    request.setRequested(new ToolEditionAndVersion(new ToolEdition("ideasy", "ideasy"), latestVersionId));
    ToolInstallation installation = ideasy.install(request);

    // assert
    assertThat(installation.newInstallation()).isFalse();
    assertThat(context).logAtSuccess().hasMessage("You are using the latest snapshot version of IDEasy and no update is available.");
    // in particular the misleading "new version installed" message must not appear
    assertThat(context).logAtSuccess().hasNoMessageContaining("Successfully installed " + IdeasyCommandlet.TOOL_NAME + " in version");
  }

  private void verifyInstallation(Path installationPath) {

    assertThat(installationPath).isDirectory();
    assertThat(installationPath.resolve("bin/ideasy.exe")).hasContent("ideasy.exe mock");
    assertThat(installationPath.resolve("bin/ide.bat")).hasContent("ide.bat mock");
    assertThat(installationPath.resolve("internal/eclipse-import.groovy")).hasContent("eclipse-import.groovy mock");
    assertThat(installationPath.resolve("system")).isDirectory();
    assertThat(installationPath.resolve("functions")).hasContent("functions mock");
    assertThat(installationPath.resolve("IDEasy.pdf")).hasContent("IDEasy.pdf mock");
    assertThat(installationPath.resolve("setup")).hasContent("setup mock");
    assertThat(installationPath.resolve("setup.bat")).hasContent("setup.bat mock");
    assertThat(installationPath.resolve(IdeContext.FILE_SOFTWARE_VERSION)).hasContent("SNAPSHOT");
  }

}
