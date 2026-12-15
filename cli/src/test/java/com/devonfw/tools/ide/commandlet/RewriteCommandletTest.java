package com.devonfw.tools.ide.commandlet;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.cli.CliArguments;
import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.completion.CompletionCandidate;
import com.devonfw.tools.ide.completion.CompletionCandidateCollector;
import com.devonfw.tools.ide.completion.CompletionCandidateCollectorDefault;
import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.tool.openrewrite.RecipeManager;
import com.devonfw.tools.ide.tool.openrewrite.RecipeWrapper;
import com.devonfw.tools.ide.validation.ValidationResult;

/**
 * Tests for {@link RewriteCommandlet}.
 */
class RewriteCommandletTest extends AbstractIdeContextTest {

  private static final String AUTO_FORMAT_PROPERTIES = """
      recipe.id=org.openrewrite.java.format.AutoFormat
      recipe.description=Format Java code.
      recipe.url=https://docs.openrewrite.org/recipes/java/format/autoformat
      rewrite.skipJavaParsingTests=true
      """;

  private static final String BLANK_LINES_PROPERTIES = """
      recipe.id=org.openrewrite.java.format.BlankLines
      recipe.description=Add and/or remove blank lines.
      """;

  /**
   * Writes the recipe configuration into the context's {@code ide-settings} settings folder.
   *
   * @param context the {@link IdeTestContext}.
   */
  private void writeRecipeConfig(IdeTestContext context) {
    Path dir = context.getSettingsPath().resolve("openrewrite");
    context.getFileAccess().writeFileContent(AUTO_FORMAT_PROPERTIES, dir.resolve("AutoFormat.properties"), true);
    context.getFileAccess().writeFileContent(BLANK_LINES_PROPERTIES, dir.resolve("BlankLines.properties"), true);
  }

  /**
   * Tests that the RewriteCommandlet is registered and accessible via the commandlet manager.
   */
  @Test
  void testCommandletExists() {
    IdeTestContext context = newContext("basic");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    assertThat(commandlet).isNotNull();
    assertThat(commandlet.getName()).isEqualTo("rewrite");
  }

  /**
   * Tests that the RewriteCommandlet requires an IDEasy project context (settings folder).
   */
  @Test
  void testIdeHomeRequired() {
    IdeTestContext context = newContext("basic");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    assertThat(commandlet.isIdeHomeRequired()).isTrue();
  }

  /**
   * Tests that {@link RewriteCommandlet#doRun()} throws a {@link CliException} when no settings folder is
   * available at all, e.g. on a fresh install that has not pulled the settings folder yet.
   */
  @Test
  void testDoRunThrowsWhenNoRecipeConfig() {
    IdeTestContext context = newContext("basic");
    context.setSettingsPath(null);
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    commandlet.command.setValue("AutoFormat");
    assertThatThrownBy(commandlet::doRun).isInstanceOf(CliException.class).hasMessageContaining("No OpenRewrite recipes configured")
        .hasMessageContaining("no ide-settings settings folder is available");
  }

  /**
   * Tests that a settings folder that IS present but holds no {@code *.properties} file does NOT get the
   * "run 'ide update'" hint, which would be the wrong fix for a folder that already exists. The message
   * still names the folder, and says that no properties file was found in it.
   */
  @Test
  void testDoRunSaysNoPropertiesFileForEmptyRecipeDir() {
    IdeTestContext context = newContext("basic");
    context.getFileAccess().mkdirs(context.getSettingsPath().resolve("openrewrite"));
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    commandlet.command.setValue("AutoFormat");
    Path recipeDir = context.getSettingsPath().resolve("openrewrite");
    assertThatThrownBy(commandlet::doRun).isInstanceOf(CliException.class).hasMessageContaining("No OpenRewrite recipes configured")
        .hasMessageContaining(recipeDir.toString()).hasMessageContaining("no *.properties file was found there");
  }

  /**
   * Tests that a valid short recipe name passes validation and an unknown name is rejected.
   */
  @Test
  void testRecipeNameValidation() {
    IdeTestContext context = newContext("release");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    writeRecipeConfig(context);

    commandlet.command.setValue("AutoFormat");
    assertThat(commandlet.command.validate().isValid()).isTrue();

    commandlet.command.setValue("DOES_NOT_EXIST");
    assertThat(commandlet.command.validate().isValid()).isFalse();
    assertThat(commandlet.command.validate().getErrorMessage()).contains("Unknown recipe");
  }

  /**
   * Tests that the official LONG recipe id also passes validation, so a user who copies an id from the
   * OpenRewrite documentation can run it immediately.
   */
  @Test
  void testLongRecipeIdPassesValidation() {
    IdeTestContext context = newContext("release");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    writeRecipeConfig(context);

    commandlet.command.setValue("org.openrewrite.java.format.AutoFormat");
    assertThat(commandlet.command.validate().isValid()).isTrue();
  }

  /**
   * Tests the completion round trip: only the SHORT name is offered (never the long id), and the
   * completed value passes validation.
   */
  @Test
  void testCompletionOffersShortNamesOnly() {
    IdeTestContext context = newContext("release");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    writeRecipeConfig(context);

    String[] argsArray = { "rewrite", "Auto" };
    Set<String> alreadyProvided = new HashSet<>(List.of("rewrite"));
    CompletionCandidateCollector collector = new CompletionCandidateCollectorDefault(context, alreadyProvided);
    CliArguments args = CliArguments.ofCompletion(argsArray);
    List<CompletionCandidate> candidates = context.complete(args, collector, false);

    assertThat(candidates.stream().map(CompletionCandidate::text)).containsExactly("AutoFormat");

    String completedName = candidates.get(0).text();
    commandlet.command.setValue(completedName);
    assertThat(commandlet.command.validate().isValid()).isTrue();
  }

  /**
   * Tests that when the recipe configuration is absent the validation passes (no "Unknown recipe"
   * error) so that {@link RewriteCommandlet#doRun()} can report the helpful "No OpenRewrite recipes
   * configured" hint instead.
   */
  @Test
  void testValidationPassesWithoutRecipeConfig() {
    IdeTestContext context = newContext("basic");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    commandlet.command.setValue("AutoFormat");

    ValidationResult result = commandlet.command.validate();
    assertThat(result.isValid()).isTrue();
    assertThat(result.getErrorMessage()).isNull();
  }

  /**
   * Tests that {@link RewriteCommandlet#doRun()} throws a {@link CliException} for a recipe name that is
   * not present in the settings configuration.
   */
  @Test
  void testDoRunThrowsForUnknownRecipe() {
    IdeTestContext context = newContext("basic");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    writeRecipeConfig(context);
    commandlet.command.setValue("DOES_NOT_EXIST");
    assertThatThrownBy(commandlet::doRun).isInstanceOf(CliException.class).hasMessageContaining("Unknown recipe");
  }

  /**
   * Tests that {@link RewriteCommandlet#buildRunArgs(boolean, RecipeWrapper, Path)} builds the dry-run
   * command: the {@code -f} flag with the project root, the {@code rewrite:dryRun} goal, the recipe id
   * forwarded as {@code rewrite.activeRecipes}, and one {@code -D} argument per remaining property
   * (sorted by key for a stable command line).
   */
  @Test
  void testBuildRunArgsDryRun() {
    IdeTestContext context = newContext("release");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    Path projectRoot = context.getWorkspacePath();
    RecipeWrapper wrapper = new RecipeWrapper("org.openrewrite.java.format.AutoFormat", "Format Java code.",
        "https://docs.openrewrite.org/recipes/java/format/autoformat",
        Map.of("rewrite.exportDatatables", "true", "rewrite.skipJavaParsingTests", "true"));

    List<String> args = commandlet.buildRunArgs(true, wrapper, projectRoot);

    assertThat(args).containsExactly("-f", projectRoot.toString(), "org.openrewrite.maven:rewrite-maven-plugin:dryRun",
        "-Drewrite.activeRecipes=org.openrewrite.java.format.AutoFormat", "-Drewrite.exportDatatables=true",
        "-Drewrite.skipJavaParsingTests=true");
  }

  /**
   * Tests that {@link RewriteCommandlet#buildRunArgs(boolean, RecipeWrapper, Path)} builds the run command
   * with the fully-qualified {@code rewrite:run} goal when the user confirmed applying the change.
   */
  @Test
  void testBuildRunArgsRun() {
    IdeTestContext context = newContext("release");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    Path projectRoot = context.getWorkspacePath();
    RecipeWrapper wrapper = new RecipeWrapper("org.openrewrite.java.format.AutoFormat", "Format Java code.",
        "https://docs.openrewrite.org/recipes/java/format/autoformat", Map.of());

    List<String> args = commandlet.buildRunArgs(false, wrapper, projectRoot);

    assertThat(args).containsExactly("-f", projectRoot.toString(), "org.openrewrite.maven:rewrite-maven-plugin:run",
        "-Drewrite.activeRecipes=org.openrewrite.java.format.AutoFormat");
  }

  /**
   * Tests the full path from a real recipe properties file to the Maven command line: the file is read by
   * the {@link com.devonfw.tools.ide.tool.openrewrite.RecipeManager} and its {@code recipe.id} becomes
   * {@code -Drewrite.activeRecipes}, while the reserved {@code recipe.*} keys are NOT forwarded as
   * {@code -D} options of their own.
   */
  @Test
  void testBuildRunArgsFromLoadedRecipeFile() {
    IdeTestContext context = newContext("release");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    writeRecipeConfig(context);
    RecipeManager recipeManager = new RecipeManager(() -> context.getSettingsPath().resolve("openrewrite"),
        context.getFileAccess());
    RecipeWrapper wrapper = recipeManager.getRecipe("AutoFormat");
    Path projectRoot = context.getWorkspacePath();

    List<String> args = commandlet.buildRunArgs(false, wrapper, projectRoot);

    assertThat(args).containsExactly("-f", projectRoot.toString(), "org.openrewrite.maven:rewrite-maven-plugin:run",
        "-Drewrite.activeRecipes=org.openrewrite.java.format.AutoFormat", "-Drewrite.skipJavaParsingTests=true");
  }

  /**
   * Tests that {@link RewriteCommandlet#buildRunArgs(boolean, RecipeWrapper, Path)} emits NO
   * {@code rewrite.activeRecipes} argument when the recipe file does not define {@code recipe.id}, so a
   * recipe that passes the recipe via its own {@code rewrite.activeRecipes} property is not overwritten.
   */
  @Test
  void testBuildRunArgsWithoutRecipeId() {
    IdeTestContext context = newContext("release");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    Path projectRoot = context.getWorkspacePath();
    RecipeWrapper wrapper = new RecipeWrapper(null, "Format Java code.", null,
        Map.of("rewrite.activeRecipes", "org.openrewrite.java.format.AutoFormat"));

    List<String> args = commandlet.buildRunArgs(false, wrapper, projectRoot);

    assertThat(args).containsExactly("-f", projectRoot.toString(), "org.openrewrite.maven:rewrite-maven-plugin:run",
        "-Drewrite.activeRecipes=org.openrewrite.java.format.AutoFormat");
  }

  /**
   * Tests that {@link RewriteCommandlet#buildRunArgs(boolean, RecipeWrapper, Path)} builds the run command
   * without any {@code -D} argument when the recipe carries neither an id nor properties.
   */
  @Test
  void testBuildRunArgsWithoutIdAndProperties() {
    IdeTestContext context = newContext("release");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    Path projectRoot = context.getWorkspacePath();
    RecipeWrapper wrapper = new RecipeWrapper(null, "Format Java code.", null, Map.of());

    List<String> args = commandlet.buildRunArgs(false, wrapper, projectRoot);

    assertThat(args).containsExactly("-f", projectRoot.toString(), "org.openrewrite.maven:rewrite-maven-plugin:run");
  }

  /**
   * Tests that {@link RewriteCommandlet#findProjectRoot()} locates the nearest pom.xml when the current
   * working directory contains one.
   */
  @Test
  void testFindProjectRootFindsPomInCurrentDirectory() {
    IdeTestContext context = newContext("release");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    // mvn directory contains pom.xml
    Path mvnDir = context.getWorkspacePath().resolve("mvn");
    context.setCwd(mvnDir, "main", context.getIdeHome());
    Path projectRoot = commandlet.findProjectRoot();
    assertThat(projectRoot).isEqualTo(mvnDir);
  }

  /**
   * Tests that {@link RewriteCommandlet#findProjectRoot()} walks up the directory tree to find the nearest
   * pom.xml.
   */
  @Test
  void testFindProjectRootWalksUpDirectoryTree() {
    IdeTestContext context = newContext("release");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    // empty directory does NOT contain pom.xml - should walk up to find it
    Path emptyDir = context.getWorkspacePath().resolve("empty");
    context.setCwd(emptyDir, "main", context.getIdeHome());
    Path projectRoot = commandlet.findProjectRoot();
    // Should find the pom.xml in the parent workspaces/main directory or above
    assertThat(projectRoot.resolve("pom.xml")).exists();
  }

  /**
   * Tests that {@link RewriteCommandlet#findProjectRoot()} throws when cwd is not set.
   */
  @Test
  void testFindProjectRootThrowsWhenNoCwd() {
    IdeTestContext context = newContext("basic");
    RewriteCommandlet commandlet = context.getCommandletManager().getCommandlet(RewriteCommandlet.class);
    context.setCwd(null, "main", context.getIdeHome());
    assertThatThrownBy(commandlet::findProjectRoot).isInstanceOf(CliException.class).hasMessageContaining("current working directory");
  }
}
