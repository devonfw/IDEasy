package com.devonfw.tools.ide.commandlet;

import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.devonfw.tools.ide.cli.CliAbortException;
import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.environment.EnvironmentVariablesType;
import com.devonfw.tools.ide.git.FixtureGitContextMock;
import com.devonfw.tools.ide.git.repository.RepositoryCommandlet;
import com.devonfw.tools.ide.io.FileAccess;

/**
 * Test of {@link RepositoryCommandlet}.
 */
class RepositoryCommandletTest extends AbstractIdeContextTest {

  private static final String PROPERTIES_FILE = "test.properties";
  private static final String TEST_WORKSPACE = "test-workspace";
  private static final String TEST_BRANCH = "test-branch";
  private static final String TEST_REPO = "test-repo";
  private static final String TEST_GIT_REPO = "test-git-repo";

  /**
   * Creates default test properties for repository configuration.
   *
   * @return the {@link Properties} with default test values.
   */
  private Properties createDefaultProperties() {

    Properties properties = new Properties();
    properties.setProperty("path", TEST_REPO);
    properties.setProperty("workingsets", "test");
    properties.setProperty("workspace", TEST_WORKSPACE);
    properties.setProperty("git_url", "https://github.com/devonfw/" + TEST_GIT_REPO + ".git");
    properties.setProperty("git_branch", TEST_BRANCH);
    properties.setProperty("build_path", ".");
    properties.setProperty("build_cmd", "");
    properties.setProperty("active", "false");
    return properties;
  }

  private void saveProperties(IdeTestContext context, Properties properties) {

    saveProperties(context, properties, PROPERTIES_FILE);
  }

  private void saveProperties(IdeTestContext context, Properties properties, String filename) {

    Path repositoryTestProperties = context.getSettingsPath().resolve(IdeContext.FOLDER_REPOSITORIES).resolve(filename);
    FileAccess fileAccess = context.getFileAccess();
    fileAccess.mkdirs(repositoryTestProperties.getParent());
    fileAccess.writeProperties(properties, repositoryTestProperties);
  }

  @Test
  void testSetupSpecificRepository() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    Properties properties = createDefaultProperties();
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    saveProperties(context, properties);
    rc.repository.setValueAsString("test", context);
    // act
    rc.run();
    // assert
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(TEST_WORKSPACE).resolve(TEST_REPO)).isDirectory();
    assertThat(context).logAtSuccess().hasMessage("Successfully ended step 'Setup of repository test'.");
  }

  @Test
  void testNewlyClonedRepositoryIsCheckedWithoutFailingSetup(@TempDir Path repositorySource) {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    context.setGitContext(new FixtureGitContextMock(context, repositorySource));
    Properties properties = createDefaultProperties();
    properties.setProperty("active", "true");
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    saveProperties(context, properties);

    // act
    rc.run();

    // assert
    Path repositoryPath = context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(TEST_WORKSPACE).resolve(TEST_REPO);
    assertThat(repositoryPath.resolve(".gitignore")).doesNotExist();
    assertThat(context).logAtWarning().hasMessageContaining("No .gitignore found in repository root.");
    assertThat(context).logAtSuccess().hasMessage("Successfully ended step 'Setup of repository test'.");
  }

  @Test
  void testSetupAllRepositoriesInactive() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    Properties properties = createDefaultProperties();
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    saveProperties(context, properties);
    // act
    rc.run();
    // assert
    assertThat(context).logAtInfo().hasMessage("Skipping repository test because it is not active, use --force-repositories to setup all repositories ...");
  }

  @Test
  void testInactiveRepositoryIsNotResolved() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    Properties properties = createDefaultProperties();
    properties.setProperty("git_url", "https://github.com/$[UNDEFINED_VARIABLE]/" + TEST_GIT_REPO + ".git");
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    saveProperties(context, properties);
    // act
    rc.run();
    // assert
    assertThat(context).logAtInfo().hasMessage("Skipping repository test because it is not active, use --force-repositories to setup all repositories ...");
    // an inactive repository must not be resolved at all so that an expression like @ask-variable never asks the user for a repository that is skipped
    assertThat(context).logAtWarning().hasNoMessageContaining("Undefined variable $[UNDEFINED_VARIABLE]");
  }

  @Test
  void testActiveExpressionIsEvaluatedOnlyOnce() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    Properties properties = createDefaultProperties();
    // an expression with an empty variable name always asks and is never persisted, so a second evaluation would ask again
    properties.setProperty("active", "@ask-variable('', 'Setup this repository?')");
    // exactly one answer is available: if the property is evaluated twice, readLine fails with "End of answers reached!"
    context.setAnswers("true");
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    saveProperties(context, properties);
    // act
    rc.run();
    // assert
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(TEST_WORKSPACE).resolve(TEST_REPO)).isDirectory();
  }

  @Test
  void testInvalidExpressionDoesNotPreventOtherRepositories() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    Properties broken = createDefaultProperties();
    broken.setProperty("active", "true");
    broken.setProperty("path", "broken-repo");
    // @ask-variable requires at least one argument, so resolving this git_url throws a CliException
    broken.setProperty("git_url", "https://github.com/@ask-variable()/broken.git");
    saveProperties(context, broken, "broken.properties");
    Properties good = createDefaultProperties();
    good.setProperty("active", "true");
    saveProperties(context, good);
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    // act
    rc.run();
    // assert
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(TEST_WORKSPACE).resolve(TEST_REPO)).isDirectory();
    assertThat(context).logAtError().hasMessageContaining("Missing required argument #0 for parameter variableName");
  }

  @Test
  void testAbortIsNotIgnoredWhenSettingUpAllRepositories() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    // in batch mode without force mode a question cannot be asked, so evaluating the active flag aborts
    context.getStartContext().setBatchMode(true);
    Properties properties = createDefaultProperties();
    properties.setProperty("active", "@ask-variable('', 'Setup this repository?')");
    saveProperties(context, properties);
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    // act & assert
    assertThatThrownBy(rc::run).isInstanceOf(CliAbortException.class);
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(TEST_WORKSPACE).resolve(TEST_REPO)).doesNotExist();
  }

  @Test
  void testCircularVariableDoesNotPreventOtherRepositories() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    context.getVariables().getByType(EnvironmentVariablesType.CONF).set("REPO_A", "$[REPO_B]");
    context.getVariables().getByType(EnvironmentVariablesType.CONF).set("REPO_B", "$[REPO_A]");
    Properties broken = createDefaultProperties();
    broken.setProperty("active", "true");
    broken.setProperty("path", "broken-repo");
    // the two variables reference each other, so resolving this git_url exceeds the maximum recursion
    broken.setProperty("git_url", "https://github.com/$[REPO_A]/broken.git");
    saveProperties(context, broken, "broken.properties");
    Properties good = createDefaultProperties();
    good.setProperty("active", "true");
    saveProperties(context, good);
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    // act
    rc.run();
    // assert
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(TEST_WORKSPACE).resolve(TEST_REPO)).isDirectory();
    assertThat(context).logAtError().hasMessageContaining("Reached maximum recursion");
  }

  @Test
  void testSetupSpecificRepositoryWithoutPath() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    Properties properties = createDefaultProperties();
    properties.setProperty("path", "");
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    saveProperties(context, properties);
    rc.repository.setValueAsString(PROPERTIES_FILE, context);
    // act
    rc.run();
    // assert
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(TEST_WORKSPACE).resolve("test")).isDirectory();
  }

  @Test
  void testSetupSpecificRepositoryFailsWithoutGitUrl() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    Properties properties = createDefaultProperties();
    properties.setProperty("git_url", "");
    Path repositoryTestProperties = context.getSettingsPath().resolve(IdeContext.FOLDER_REPOSITORIES).resolve(PROPERTIES_FILE);
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    saveProperties(context, properties);
    rc.repository.setValueAsString(PROPERTIES_FILE, context);
    // act
    rc.run();
    // assert
    assertThat(context).logAtError()
        .hasMessage(
            "The properties file " + repositoryTestProperties + " is invalid because the required property git_url is not present. Ignoring this file.");
  }

  @Test
  void testRunNoRepositoriesOrProjectsFolderFound() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    Path repositoriesPath = context.getSettingsPath().resolve(IdeContext.FOLDER_REPOSITORIES);
    context.getFileAccess().delete(repositoriesPath);
    // act
    rc.run();
    // assert
    assertThat(context).logAtWarning().hasMessage("Cannot find folder 'repositories' nor 'projects' in your settings.");
  }

  @Test
  void testSetupSpecificRepositoryWithForceOption() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    Properties properties = createDefaultProperties();
    context.getStartContext().setForceRepositories(true);
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    saveProperties(context, properties);
    rc.repository.setValueAsString("test", context);
    rc.repository.setValue(null, 0); //Overwrite the repository path to check if repositories should be forced

    // act
    rc.run();

    // assert
    assertThat(context).log().hasMessage("Setup of repository test is forced, hence proceeding ...");
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(TEST_WORKSPACE).resolve(TEST_REPO)).isDirectory();
    assertThat(context).logAtSuccess().hasMessage("Successfully ended step 'Setup of repository test'.");
  }

  @Test
  void testSetupRepositoryWithMultipleWorkspaces() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    Properties properties = createDefaultProperties();
    String workspace1 = "workspace1";
    String workspace2 = "workspace2";
    properties.setProperty("workspaces", workspace1 + "," + workspace2);
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    saveProperties(context, properties);
    rc.repository.setValueAsString("test", context);

    // act
    rc.run();

    // assert
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(workspace1).resolve(TEST_REPO)).isDirectory();
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(workspace2).resolve(TEST_REPO)).isDirectory();
    assertThat(context).logAtSuccess().hasMessage("Successfully ended step 'Setup of repository test'.");
  }

  @Test
  void testSetupRepositoryWithAllWorkspacesAndLinks() {

    // arrange
    String expectedSkillContent = "# dummy for testing link feature with AI use-case\n";
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    context.setGitContext(new FixtureGitContextMock(context, context.getIdeHome().getParent().resolve("repository/ai-repo")));
    Properties properties = createDefaultProperties();
    String workspace1 = "workspace1";
    String workspace2 = "workspace2";
    properties.setProperty("workspaces", workspace1 + "," + workspace2);
    properties.setProperty("active", "true");
    saveProperties(context, properties);
    Properties propertiesAllWorkspacesAndLinks = createDefaultProperties();
    propertiesAllWorkspacesAndLinks.remove("path");
    propertiesAllWorkspacesAndLinks.setProperty("git_url", "https://github.com/devonfw/ai-repo.git");
    propertiesAllWorkspacesAndLinks.setProperty("workspaces", "*");
    propertiesAllWorkspacesAndLinks.setProperty("link", ".github,.claude/powers=skills");
    propertiesAllWorkspacesAndLinks.setProperty("active", "true");
    saveProperties(context, propertiesAllWorkspacesAndLinks, "ai.properties");
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);

    // act
    rc.run();

    // assert
    assertThat(context.getWorkspacePath(workspace1).resolve(TEST_REPO)).isDirectory();
    assertThat(context.getWorkspacePath(workspace2).resolve(TEST_REPO)).isDirectory();
    for (String workspace : List.of("main", "foo-test", workspace1, workspace2)) {
      assertThat(context.getWorkspacePath(workspace1).resolve(".github/skills/skill.md")).hasContent(expectedSkillContent);
      assertThat(context.getWorkspacePath(workspace1).resolve(".claude/powers/skill.md")).hasContent(expectedSkillContent);
    }
    assertThat(context).logAtSuccess().hasMessage("Successfully ended step 'Setup of repository test'.");
    assertThat(context).logAtSuccess().hasMessage("Successfully ended step 'Setup of repository ai'.");
  }

  @Test
  void testSetupVirtualSettingsRepositoryWithoutGitUrlWithLinks() {

    // arrange
    String expectedSkillContent = "# dummy for testing virtual settings repository link feature\n";
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    FileAccess fileAccess = context.getFileAccess();
    Path settingsAiPath = context.getSettingsPath().resolve("ai");
    fileAccess.mkdirs(settingsAiPath);
    fileAccess.writeFileContent(expectedSkillContent, settingsAiPath.resolve("skill.md"));

    Properties properties = new Properties();
    properties.setProperty("workspaces", IdeContext.WORKSPACE_MAIN);
    properties.setProperty("link", ".github=ai");
    saveProperties(context, properties, "settings.properties");

    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);

    // act
    rc.run();

    // assert
    assertThat(context.getWorkspacePath(IdeContext.WORKSPACE_MAIN).resolve(".github/skill.md")).hasContent(expectedSkillContent);
    assertThat(context).logAtSuccess().hasMessage("Successfully ended step 'Setup of repository settings'.");
  }

  @Test
  void testSetupRepositoryWithMultipleWorkspacesWithSpaces() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    Properties properties = createDefaultProperties();
    String workspace1 = "workspace1";
    String workspace2 = "workspace2";
    String workspace3 = "workspace3";
    properties.setProperty("workspaces", workspace1 + " , " + workspace2 + ", " + workspace3);
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    saveProperties(context, properties);
    rc.repository.setValueAsString("test", context);

    // act
    rc.run();

    // assert
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(workspace1).resolve(TEST_REPO)).isDirectory();
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(workspace2).resolve(TEST_REPO)).isDirectory();
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(workspace3).resolve(TEST_REPO)).isDirectory();
    assertThat(context).logAtSuccess().hasMessage("Successfully ended step 'Setup of repository test'.");
  }

  @Test
  void testSetupRepositoryWithEmptyWorkspaceDefaultsToMain() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    Properties properties = createDefaultProperties();
    properties.setProperty("workspace", "");
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    saveProperties(context, properties);
    rc.repository.setValueAsString("test", context);

    // act
    rc.run();

    // assert
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(IdeContext.WORKSPACE_MAIN).resolve(TEST_REPO)).isDirectory();
    assertThat(context).logAtSuccess().hasMessage("Successfully ended step 'Setup of repository test'.");
  }

  @Test
  void testSetupRepositoryWithoutActiveProperty() {

    // arrange
    IdeTestContext context = newContext(IdeContext.FOLDER_REPOSITORY);
    Properties properties = createDefaultProperties();
    properties.remove("active"); // Remove the active property to test default behavior
    RepositoryCommandlet rc = context.getCommandletManager().getCommandlet(RepositoryCommandlet.class);
    saveProperties(context, properties);
    rc.repository.setValueAsString("test", context);
    // act
    rc.run();
    // assert - repository should be set up as if active=true was specified
    assertThat(context.getIdeHome().resolve(IdeContext.FOLDER_WORKSPACES).resolve(TEST_WORKSPACE).resolve(TEST_REPO)).isDirectory();
    assertThat(context).logAtSuccess().hasMessage("Successfully ended step 'Setup of repository test'.");
  }
}
