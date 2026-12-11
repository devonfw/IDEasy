package com.devonfw.tools.ide.tool.androidstudio;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.log.IdeLogEntry;
import com.devonfw.tools.ide.log.IdeLogLevel;
import com.devonfw.tools.ide.os.SystemInfo;
import com.devonfw.tools.ide.os.SystemInfoMock;
import com.devonfw.tools.ide.tool.ToolInstallRequest;
import com.devonfw.tools.ide.tool.ToolInstallation;
import com.devonfw.tools.ide.tool.claude.RecordingEnvironmentContext;
import com.devonfw.tools.ide.version.VersionIdentifier;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;

/**
 * Test of {@link AndroidStudio}.
 */
@WireMockTest
class AndroidStudioTest extends AbstractIdeContextTest {

  private static final String ANDROID_STUDIO = "android-studio";
  private static final String MOCKED_PLUGIN_JAR = "mocked-plugin.jar";

  private IdeTestContext context;

  @BeforeEach
  void setUpContext(WireMockRuntimeInfo wmRuntimeInfo) {
    this.context = newContext(ANDROID_STUDIO, wmRuntimeInfo);
  }

  /**
   * Tests if {@link AndroidStudio Android Studio IDE} can be installed.
   *
   * @param os String of the OS to use.
   * @param wmRuntimeInfo wireMock server on a random port
   */
  @ParameterizedTest
  @ValueSource(strings = { "windows", "mac", "linux" })
  void testAndroidStudioInstall(String os, WireMockRuntimeInfo wmRuntimeInfo) throws IOException {
    // arrange
    setupMockedPlugin(wmRuntimeInfo);
    SystemInfo systemInfo = SystemInfoMock.of(os);
    this.context.setSystemInfo(systemInfo);
    AndroidStudio commandlet = new AndroidStudio(this.context);

    // act
    commandlet.install();

    // assert
    checkInstallation(this.context);
  }

  /**
   * Tests if {@link AndroidStudio Android Studio IDE} can be run.
   *
   * @param os String of the OS to use.
   * @param wmRuntimeInfo wireMock server on a random port
   */
  @ParameterizedTest
  @ValueSource(strings = { "windows", "mac", "linux" })
  void testAndroidStudioRun(String os, WireMockRuntimeInfo wmRuntimeInfo) throws IOException {
    // arrange
    setupMockedPlugin(wmRuntimeInfo);
    SystemInfo systemInfo = SystemInfoMock.of(os);
    this.context.setSystemInfo(systemInfo);
    AndroidStudio commandlet = new AndroidStudio(this.context);

    // act
    commandlet.run();

    // assert
    checkInstallation(this.context);
    assertThat(commandlet.getToolBinPath().resolve("android-studio-test")).hasContent(
        ANDROID_STUDIO + " " + this.context.getSystemInfo().getOs() + " " + this.context.getWorkspacePath());
  }

  /**
   * Tests if the custom jvm options of the ide variable ANDROID_STUDIO_VM_ARGS have been set.
   */
  @ParameterizedTest
  @ValueSource(strings = { "windows", "mac", "linux" })
  void testAndroidStudioRunWithCustomJvmOptions(String os) {
    // arrange
    SystemInfo systemInfo = SystemInfoMock.of(os);
    context.setSystemInfo(systemInfo);
    AndroidStudio androidStudio = context.getCommandletManager().getCommandlet(AndroidStudio.class);

    // act
    androidStudio.run();

    // assert
    Path studioVmOptions = context.getIdeHome().resolve(IdeContext.FOLDER_DOT_IDE).resolve("android-studio").resolve(context.getWorkspaceName())
        .resolve(".studio.vmoptions");
    assertThat(studioVmOptions)
        .exists()
        .hasContent("""
            -Xms256m
            -Xmx4096m
            -XX:ReservedCodeCacheSize=256m
            -ea
            -Dsun.io.useCanonCaches=true
            -Didea.plugins.path=""" + context.getPluginsPath().resolve("android-studio").resolve("2024.1").toAbsolutePath());
  }

  /**
   * Tests if the environment variable {@code STUDIO_PROPERTIES} is set to the path of the {@code studio.properties} file that IDEasy generates outside of the
   * workspace (see #2531).
   */
  @Test
  void testSetEnvironmentSetsStudioProperties() {

    // arrange
    AndroidStudio commandlet = new AndroidStudio(this.context);
    Path dummy = this.context.getSoftwarePath().resolve("android-studio");
    ToolInstallation installation = new ToolInstallation(dummy, dummy, dummy, VersionIdentifier.ofRequired("2024.1.1.1"), false);
    RecordingEnvironmentContext environmentContext = new RecordingEnvironmentContext();

    // act
    commandlet.setEnvironment(environmentContext, installation, new ToolInstallRequest(false));

    // assert
    Path studioProperties = this.context.getIdeHome().resolve(IdeContext.FOLDER_DOT_IDE).resolve("android-studio").resolve(this.context.getWorkspaceName())
        .resolve("studio.properties");
    assertThat(environmentContext.set).containsEntry("STUDIO_PROPERTIES", studioProperties.toString());
  }

  private void checkInstallation(IdeTestContext context) {
    // commandlet - android-studio
    AndroidStudio commandlet = context.getCommandletManager().getCommandlet(AndroidStudio.class);
    assertThat(commandlet.getInstalledVersion().toString()).isEqualTo("2024.1.1.1");
    assertThat(context).log().hasEntries(new IdeLogEntry(IdeLogLevel.SUCCESS, "Successfully ended step 'Install plugin MockedPlugin (1/1)'.", true), //
        new IdeLogEntry(IdeLogLevel.SUCCESS, "Successfully installed android-studio in version 2024.1.1.1", true));
    assertThat(commandlet.getPluginsInstallationPath().resolve("mockedPlugin").resolve("dev").resolve("MockedClass.class")).exists();
  }

  private void setupMockedPlugin(WireMockRuntimeInfo wmRuntimeInfo) throws IOException {

    String content = "plugin_id=mockedPlugin\nplugin_active=true\nplugin_url=" + wmRuntimeInfo.getHttpBaseUrl() + "/mockedPlugin";
    Files.writeString(this.context.getSettingsPath().resolve("android-studio").resolve("plugins").resolve("MockedPlugin.properties"),
        content);

    Path mockedPlugin = this.context.getIdeRoot().resolve(IdeContext.FOLDER_REPOSITORY).resolve(MOCKED_PLUGIN_JAR);
    byte[] contentBytes = Files.readAllBytes(mockedPlugin);
    int contentLength = contentBytes.length;

    stubFor(any(urlEqualTo("/mockedPlugin")).willReturn(
        aResponse().withStatus(200).withHeader("Content-Type", "application/java-archive").withHeader("Content-Length", String.valueOf(contentLength))
            .withBody(contentBytes)));
  }
}
