package com.devonfw.tools.ide.tool.mvn;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.io.FileAccess;
import com.devonfw.tools.ide.variable.IdeVariables;

/**
 * Test of {@link Mvn}.
 */
class MvnTest extends AbstractIdeContextTest {

  private static final String PROJECT_MVN = "mvn";

  private static final Pattern VARIABLE_PATTERN = Pattern.compile("<([^>]+)>(.*?)</\\1>");

  /**
   * Tests the installation of {@link Mvn}
   *
   * @throws IOException if an I/O error occurs during the installation process
   */
  @Test
  void testMvnInstall() throws IOException {

    // arrange
    IdeTestContext context = newContext(PROJECT_MVN);
    context.setAnswers("testLogin", "testPassword");
    Mvn mvn = context.getCommandletManager().getCommandlet(Mvn.class);

    // act
    mvn.run();

    // assert
    checkInstallation(context);
  }

  /**
   * Tests the execution of {@link Mvn}
   *
   * @throws IOException if an I/O error occurs during the installation process
   */
  @Test
  void testMvnRun() throws IOException {
    // arrange
    IdeTestContext context = newContext(PROJECT_MVN);
    context.setAnswers("testLogin", "testPassword");
    Mvn mvn = context.getCommandletManager().getCommandlet(Mvn.class);
    mvn.arguments.addValue("foo");
    mvn.arguments.addValue("bar");

    // act
    mvn.run();

    // assert
    assertThat(context).logAtInfo().hasMessage("mvn " + "foo bar");
    checkInstallation(context);
  }

  /**
   * Tests if mvn run will use a mvn wrapper file if it was found within a valid cwd containing a pom.xml.
   */
  @Test
  void testMvnRunWithFoundWrapper() {
    // arrange
    IdeTestContext context = newContext(PROJECT_MVN);
    context.setAnswers("testLogin", "testPassword");
    FileAccess fileAccess = context.getFileAccess();
    Mvn mvn = context.getCommandletManager().getCommandlet(Mvn.class);
    Path projectWithoutMvnw = context.getWorkspacePath().resolve("project-without-mvnw");
    fileAccess.mkdirs(projectWithoutMvnw);
    context.setCwd(projectWithoutMvnw, "main", context.getIdeHome());

    mvn.arguments.addValue("foo");
    mvn.arguments.addValue("bar");
    mvn.install();
    // create a pom.xml in a directory with no mvn wrapper file to trigger directory traversal
    fileAccess.touch(projectWithoutMvnw.resolve("pom.xml"));
    // copy the mvn wrapper file into the workspace
    fileAccess.copy(mvn.getToolBinPath().resolve("mvnw"), context.getWorkspacePath());
    // create a pom.xml next to the mvn wrapper file
    fileAccess.touch(context.getWorkspacePath().resolve("pom.xml"));

    // act
    mvn.run();

    // assert
    assertThat(context).logAtDebug().hasMessage("Using wrapper: " + context.getWorkspacePath().resolve("mvnw"));
    assertThat(context).logAtInfo().hasMessage("mvnw " + "foo bar");
  }

  private void checkInstallation(IdeTestContext context) throws IOException {

    assertThat(context.getSoftwarePath().resolve("java/bin/java")).exists();

    assertThat(context.getSoftwarePath().resolve("mvn/.ide.software.version")).exists().hasContent("3.9.7");
    assertThat(context).logAtSuccess().hasMessageContaining("Successfully installed mvn in version 3.9.7");

    Path settingsFile = context.getConfPath().resolve(Mvn.MVN_CONFIG_FOLDER).resolve(Mvn.SETTINGS_FILE);
    assertThat(settingsFile).exists();
    assertFileContent(settingsFile, List.of("${env.M2_REPO}", IdeContext.FOLDER_REPOSITORY, "{testLogin}", "{testPassword}"));

    Path settingsSecurityFile = context.getConfPath().resolve(Mvn.MVN_CONFIG_FOLDER).resolve(Mvn.SETTINGS_SECURITY_FILE);
    assertThat(settingsSecurityFile).exists();
    assertFileContent(settingsSecurityFile, List.of("masterPassword"));
  }

  /**
   * Tests that within an IDEasy project the Maven repository resolves to the project-local {@code conf/mvn/repository} even when the maven configuration
   * folder does not exist yet (e.g. during {@code ide create}, before the maven tool installation populates it).
   * <p>
   * The resolution is layout-based and not gated on the folder already existing, so the path is consistent from the very start of the run.
   */
  @Test
  void testMavenRepositoryPathUsesProjectConfBeforeInstallation() {
    // arrange
    String path = "project/workspaces";
    // act
    IdeTestContext context = newContext(PROJECT_MVN, path, false);
    // assert
    Path mavenRepository = context.getConfPath().resolve(Mvn.MVN_CONFIG_FOLDER).resolve(IdeContext.FOLDER_REPOSITORY);
    assertThat(IdeVariables.M2_REPO.get(context)).isEqualTo(mavenRepository);
  }

  /**
   * Tests that an existing legacy {@code conf/.m2} folder is still preferred over the new {@code conf/mvn} folder for the Maven repository.
   * <p>
   * The resolution by project layout still honors an existing legacy layout, so an IDEasy project that already uses {@code conf/.m2} keeps it.
   */
  @Test
  void testMavenRepositoryPathUsesExistingLegacyConf() {
    // arrange
    IdeTestContext context = newContext(PROJECT_MVN);
    Path legacyConf = context.getConfPath().resolve(Mvn.MVN_CONFIG_LEGACY_FOLDER);
    context.getFileAccess().mkdirs(legacyConf);
    // act + assert
    assertThat(IdeVariables.M2_REPO.get(context)).isEqualTo(legacyConf.resolve(IdeContext.FOLDER_REPOSITORY));
  }

  /**
   * Tests that the Maven repository falls back to {@code USER_HOME/.m2/repository} when running outside an IDEasy project (no IDE_HOME).
   */
  @Test
  void testMavenRepositoryPathFallsBackToUserHome() {
    // arrange / act - no IDE_HOME detected for this context
    IdeTestContext context = IdeTestContext.of();
    // assert
    Path mavenRepository = context.getUserHome().resolve(Mvn.MVN_CONFIG_LEGACY_FOLDER).resolve(IdeContext.FOLDER_REPOSITORY);
    assertThat(IdeVariables.M2_REPO.get(context)).isEqualTo(mavenRepository);
  }

  private void assertFileContent(Path filePath, List<String> expectedValues) throws IOException {

    String content = new String(Files.readAllBytes(filePath));
    Matcher matcher = VARIABLE_PATTERN.matcher(content);
    List<String> values = matcher.results().map(matchResult -> matchResult.group(2)).collect(Collectors.toList());

    assertThat(values).containsExactlyInAnyOrderElementsOf(expectedValues);
  }
}
