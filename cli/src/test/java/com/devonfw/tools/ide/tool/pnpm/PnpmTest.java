package com.devonfw.tools.ide.tool.pnpm;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.commandlet.AbstractCommandlet;
import com.devonfw.tools.ide.common.Tag;
import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.CapturingProcessContextMock;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.environment.EnvironmentVariablesType;
import com.devonfw.tools.ide.os.SystemInfo;
import com.devonfw.tools.ide.os.SystemInfoImpl;
import com.devonfw.tools.ide.os.SystemInfoMock;
import com.devonfw.tools.ide.process.ProcessMode;
import com.devonfw.tools.ide.tool.ToolInstallRequest;
import com.devonfw.tools.ide.tool.ToolInstallation;
import com.devonfw.tools.ide.version.VersionIdentifier;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;

/**
 * Test of {@link Pnpm}.
 */
@WireMockTest
class PnpmTest extends AbstractIdeContextTest {

  private static final String PROJECT_PNPM = "pnpm";

  private static final String PNPM_VERSION = "11.0.0";

  /**
   * Provides every platform pnpm is published for (see {@code PnpmUrlUpdater} which generates the corresponding {@code «os»_«arch».urls} files), so we can
   * verify that the platform-specific download URL is selected and the tool installs on each of them.
   *
   * @return a {@link Stream} of {@link Arguments}, one per supported platform (a display label and the matching {@link SystemInfo}).
   */
  static Stream<Arguments> platforms() {

    return Stream.of(
        Arguments.of("linux-x64", SystemInfoMock.LINUX_X64),
        // no LINUX_ARM64 constant in SystemInfoMock, so construct the mock inline
        Arguments.of("linux-arm64", new SystemInfoImpl("Linux", "6.8.0-generic", "arm64")),
        Arguments.of("mac-x64", SystemInfoMock.MAC_X64),
        Arguments.of("mac-arm64", SystemInfoMock.MAC_ARM64),
        Arguments.of("windows-x64", SystemInfoMock.WINDOWS_X64),
        Arguments.of("windows-arm64", SystemInfoMock.WINDOWS_ARM64));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("platforms")
  void testPnpmInstallSucceedsOnAllPlatformsViaHttpDownload(String platform, SystemInfo systemInfo, WireMockRuntimeInfo wireMockRuntimeInfo) {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM, wireMockRuntimeInfo);
    context.setSystemInfo(systemInfo);
    Pnpm pnpm = new Pnpm(context);

    // act
    pnpm.install();

    // assert
    assertInstalled(context);
  }

  @Test
  void testPnpmRunInstallsAndPassesArguments(WireMockRuntimeInfo wireMockRuntimeInfo) {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM, wireMockRuntimeInfo);
    Pnpm pnpm = new Pnpm(context);
    pnpm.arguments.addValue("--version");

    // act
    pnpm.run();

    // assert
    assertInstalled(context);
    assertThat(context).logAtInfo().hasMessage("pnpm --version");
  }

  @Test
  void testPnpmIsRegisteredAsCommandlet() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM);

    // act
    AbstractCommandlet commandlet = context.getCommandletManager().getCommandlet("pnpm");

    // assert
    assertThat(commandlet).isInstanceOf(Pnpm.class);
    assertThat(commandlet.getName()).isEqualTo("pnpm");
    assertThat(((Pnpm) commandlet).getTags()).contains(Tag.TYPE_SCRIPT, Tag.BUILD);
  }

  @Test
  void testPnpmPreservesArguments() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM, (String) null, false);
    Pnpm pnpm = new Pnpm(context);
    CapturingProcessContextMock process = new CapturingProcessContextMock(context);

    // act
    pnpm.runTool(process, ProcessMode.DEFAULT, List.of("add", "left-pad"));

    // assert
    assertThat(process.getExecutedCommands()).containsExactly("pnpm add left-pad");
  }

  @Test
  void testPnpmUsesConfiguredVersionFromEnvironment() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM, (String) null, false);
    context.getVariables().getByType(EnvironmentVariablesType.CONF).set("PNPM_VERSION", PNPM_VERSION);
    Pnpm pnpm = new Pnpm(context);

    // act
    VersionIdentifier version = pnpm.getConfiguredVersion();

    // assert
    assertThat(version).isEqualTo(VersionIdentifier.ofRequired(PNPM_VERSION));
  }

  @Test
  void testPnpmUsesConfiguredVersionFromPackageManagerField() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM, (String) null, true);
    Path projectPath = context.getWorkspacePath();
    context.getFileAccess().writeFileContent("""
        {
          "packageManager": "pnpm@11.0.0"
        }
        """, projectPath.resolve("package.json"));
    Pnpm pnpm = new Pnpm(context);

    // act
    VersionIdentifier version = pnpm.getConfiguredVersion();

    // assert
    assertThat(version).isEqualTo(VersionIdentifier.ofRequired(PNPM_VERSION));
  }

  @Test
  void testPnpmUsesLatestVersionWhenNothingIsConfigured() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM, (String) null, false);
    Pnpm pnpm = new Pnpm(context);

    // act
    VersionIdentifier version = pnpm.getConfiguredVersion();

    // assert
    assertThat(version).isEqualTo(VersionIdentifier.LATEST);
  }

  @Test
  void testIsReservedRecognizesPnpmLockFile() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM, (String) null, true);
    Path projectPath = context.getWorkspacePath();

    // act + assert
    assertThat(Pnpm.isReserved(projectPath)).isFalse();
    context.getFileAccess().writeFileContent("lockfileVersion: '9.0'", projectPath.resolve("pnpm-lock.yaml"));
    assertThat(Pnpm.isReserved(projectPath)).isTrue();
  }

  @ParameterizedTest
  @MethodSource("invalidPackageManagerValues")
  void testPnpmVersionDetectionIgnoresInvalidPackageManagerValues(String packageManager) {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM, (String) null, true);
    Path projectPath = context.getWorkspacePath();
    context.getFileAccess().writeFileContent("{\"packageManager\": \"" + packageManager + "\"}", projectPath.resolve("package.json"));
    Pnpm pnpm = new Pnpm(context);

    // act
    VersionIdentifier version = pnpm.getProjectVersion(projectPath);

    // assert
    assertThat(version).isNull();
  }

  private static Stream<String> invalidPackageManagerValues() {

    return Stream.of("npm@10.0.0", "yarn@4.0.0", "pnpm", "pnpm@", "pnpm@not-a-version");
  }

  @Test
  void testPnpmVersionDetectionWithoutPackageManagerField() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM, (String) null, true);
    Path projectPath = context.getWorkspacePath();
    context.getFileAccess().writeFileContent("""
        {
          "name": "my-project",
          "version": "1.0.0"
        }
        """, projectPath.resolve("package.json"));
    Pnpm pnpm = new Pnpm(context);

    // act
    VersionIdentifier version = pnpm.getProjectVersion(projectPath);

    // assert
    assertThat(version).isNull();
  }

  @Test
  void testPnpmVersionDetectionWithBrokenPackageJson() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM, (String) null, true);
    Path projectPath = context.getWorkspacePath();
    context.getFileAccess().writeFileContent("{broken json", projectPath.resolve("package.json"));
    Pnpm pnpm = new Pnpm(context);

    // act + assert
    assertThatExceptionOfType(CliException.class).isThrownBy(() -> pnpm.getProjectVersion(projectPath));
  }

  @Test
  void testPnpmVersionDetectionAcceptsPackageManagerFieldWithIntegrityHash() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM, (String) null, true);
    Path projectPath = context.getWorkspacePath();
    context.getFileAccess().writeFileContent("{\"packageManager\": \"pnpm@11.0.0+sha512.abc\"}", projectPath.resolve("package.json"));
    Pnpm pnpm = new Pnpm(context);

    // act
    VersionIdentifier version = pnpm.getProjectVersion(projectPath);

    // assert
    assertThat(version).isEqualTo(VersionIdentifier.ofRequired(PNPM_VERSION));
  }

  @Test
  void testPnpmVersionDetectionKeepsValidVersionBelowMinimumForFallback() {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM, (String) null, true);
    Path projectPath = context.getWorkspacePath();
    context.getFileAccess().writeFileContent("{\"packageManager\": \"pnpm@10.24.0\"}", projectPath.resolve("package.json"));
    Pnpm pnpm = new Pnpm(context);

    // act
    VersionIdentifier version = pnpm.getProjectVersion(projectPath);

    // assert
    // the valid version is kept even though it is below the minimum supported version (11.0.0): no ide-urls entry will
    // resolve for it, so the installation will fail with an explicit error instead of silently installing a different version.
    assertThat(version).isEqualTo(VersionIdentifier.ofRequired("10.24.0"));
  }

  @Test
  void testPnpmInstallUsesVersionFromPackageManagerField(WireMockRuntimeInfo wireMockRuntimeInfo) {

    // arrange
    IdeTestContext context = newContext(PROJECT_PNPM, wireMockRuntimeInfo);
    Path projectPath = context.getWorkspacePath();
    context.getFileAccess().writeFileContent("{\"packageManager\": \"pnpm@11.0.0\"}", projectPath.resolve("package.json"));
    Pnpm pnpm = new Pnpm(context);

    // act
    ToolInstallation installation = pnpm.install(new ToolInstallRequest(true));

    // assert
    assertThat(installation.resolvedVersion()).isEqualTo(VersionIdentifier.ofRequired(PNPM_VERSION));
    assertThat(context.getSoftwarePath().resolve("pnpm/.ide.software.version")).exists().hasContent(PNPM_VERSION);
  }

  private void assertInstalled(IdeTestContext context) {

    assertThat(context.getSoftwarePath().resolve("pnpm/.ide.software.version")).exists().hasContent(PNPM_VERSION);
    assertThat(context).logAtSuccess().hasMessageContaining("Successfully installed pnpm in version " + PNPM_VERSION);
  }
}
