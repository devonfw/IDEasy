package com.devonfw.tools.ide.tool.openrewrite;

import java.nio.file.Files;
import java.nio.file.Path;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.io.FileAccessImpl;

/**
 * Tests for {@link RecipeManager}.
 */
class RecipeManagerTest extends Assertions {

  private static final String AUTO_FORMAT_PROPERTIES = """
      recipe.id=org.openrewrite.java.format.AutoFormat
      recipe.description=Format Java code.
      recipe.url=https://docs.openrewrite.org/recipes/java/format/autoformat
      rewrite.skipJavaParsingTests=true
      """;

  /**
   * Writes one recipe properties file into the given settings directory.
   *
   * @param dir the settings directory to create if needed.
   * @param shortName the short name, which is also the filename.
   * @param content the file content.
   * @throws Exception on I/O errors.
   */
  private static void writeRecipe(Path dir, String shortName, String content) throws Exception {

    Files.createDirectories(dir);
    Files.writeString(dir.resolve(shortName + ".properties"), content);
  }

  /**
   * Tests that a recipe is loaded from its properties file and is found by its short name (the filename).
   *
   * @param tempDir the temporary directory holding the settings folder.
   * @throws Exception on I/O errors.
   */
  @Test
  void testLoadRecipeByShortName(@TempDir Path tempDir) throws Exception {
    writeRecipe(tempDir, "AutoFormat", AUTO_FORMAT_PROPERTIES);
    RecipeManager manager = new RecipeManager(() -> tempDir, new FileAccessImpl(new IdeTestContext()));

    assertThat(manager.isLoaded()).isTrue();
    assertThat(manager.getRecipeNames()).containsExactly("AutoFormat");
    assertThat(manager.hasRecipe("AutoFormat")).isTrue();
    assertThat(manager.hasRecipe("DOES_NOT_EXIST")).isFalse();

    RecipeWrapper wrapper = manager.getRecipe("AutoFormat");
    assertThat(wrapper).isNotNull();
    assertThat(wrapper.id).isEqualTo("org.openrewrite.java.format.AutoFormat");
    assertThat(wrapper.description).isEqualTo("Format Java code.");
    assertThat(wrapper.url).isEqualTo("https://docs.openrewrite.org/recipes/java/format/autoformat");
    assertThat(wrapper.properties).containsEntry("rewrite.skipJavaParsingTests", "true");
    assertThat(manager.getRecipe("DOES_NOT_EXIST")).isNull();
  }

  /**
   * Tests that the reserved keys {@code recipe.id}, {@code recipe.description} and {@code recipe.url} are
   * NOT forwarded as recipe properties.
   *
   * @param tempDir the temporary directory holding the settings folder.
   * @throws Exception on I/O errors.
   */
  @Test
  void testReservedKeysAreStrippedFromProperties(@TempDir Path tempDir) throws Exception {
    writeRecipe(tempDir, "AutoFormat", AUTO_FORMAT_PROPERTIES);
    RecipeManager manager = new RecipeManager(() -> tempDir, new FileAccessImpl(new IdeTestContext()));

    RecipeWrapper wrapper = manager.getRecipe("AutoFormat");
    assertThat(wrapper.properties).doesNotContainKeys("recipe.id", "recipe.description", "recipe.url");
  }

  /**
   * Tests that the LONG recipe id from {@code recipe.id} also resolves, so users may type the official
   * OpenRewrite recipe id instead of the short name.
   *
   * @param tempDir the temporary directory holding the settings folder.
   * @throws Exception on I/O errors.
   */
  @Test
  void testLookupByLongRecipeId(@TempDir Path tempDir) throws Exception {
    writeRecipe(tempDir, "AutoFormat", AUTO_FORMAT_PROPERTIES);
    RecipeManager manager = new RecipeManager(() -> tempDir, new FileAccessImpl(new IdeTestContext()));

    assertThat(manager.hasRecipe("org.openrewrite.java.format.AutoFormat")).isTrue();
    assertThat(manager.getRecipe("org.openrewrite.java.format.AutoFormat")).isSameAs(manager.getRecipe("AutoFormat"));
    // the long id is a lookup alias only and must not show up as a completion candidate
    assertThat(manager.getRecipeNames()).containsExactly("AutoFormat");
  }

  /**
   * Tests that the filename is trusted as the short name: a {@code recipe.id} that does not match
   * the filename is accepted without validation.
   *
   * @param tempDir the temporary directory holding the settings folder.
   * @throws Exception on I/O errors.
   */
  @Test
  void testFilenameIsTrustedNotValidatedAgainstRecipeId(@TempDir Path tempDir) throws Exception {
    writeRecipe(tempDir, "MyOwnName", AUTO_FORMAT_PROPERTIES);
    RecipeManager manager = new RecipeManager(() -> tempDir, new FileAccessImpl(new IdeTestContext()));

    assertThat(manager.isLoaded()).isTrue();
    assertThat(manager.getRecipeNames()).containsExactly("MyOwnName");
    assertThat(manager.getRecipe("MyOwnName").id).isEqualTo("org.openrewrite.java.format.AutoFormat");
  }

  /**
   * Tests that a recipe file WITHOUT {@code recipe.id} is still loaded and reachable by its short name.
   *
   * @param tempDir the temporary directory holding the settings folder.
   * @throws Exception on I/O errors.
   */
  @Test
  void testRecipeWithoutRecipeIdStillLoads(@TempDir Path tempDir) throws Exception {
    writeRecipe(tempDir, "BlankLines", """
        recipe.description=Add and/or remove blank lines.
        rewrite.activeRecipes=org.openrewrite.java.format.BlankLines
        """);
    RecipeManager manager = new RecipeManager(() -> tempDir, new FileAccessImpl(new IdeTestContext()));

    assertThat(manager.isLoaded()).isTrue();
    assertThat(manager.getRecipeNames()).containsExactly("BlankLines");
    RecipeWrapper wrapper = manager.getRecipe("BlankLines");
    assertThat(wrapper.id).isNull();
    assertThat(wrapper.properties).containsEntry("rewrite.activeRecipes", "org.openrewrite.java.format.BlankLines");
  }

  /**
   * Tests that several recipe files are all loaded and that the names are sorted for a stable
   * auto-completion order.
   *
   * @param tempDir the temporary directory holding the settings folder.
   * @throws Exception on I/O errors.
   */
  @Test
  void testMultipleRecipeFilesAreLoadedSorted(@TempDir Path tempDir) throws Exception {
    writeRecipe(tempDir, "Zebra", AUTO_FORMAT_PROPERTIES);
    writeRecipe(tempDir, "AutoFormat", AUTO_FORMAT_PROPERTIES);
    writeRecipe(tempDir, "Mango", AUTO_FORMAT_PROPERTIES);
    RecipeManager manager = new RecipeManager(() -> tempDir, new FileAccessImpl(new IdeTestContext()));

    assertThat(manager.getRecipeNames()).containsExactly("AutoFormat", "Mango", "Zebra");
  }

  /**
   * Tests that when two files declare the same {@code recipe.id} the last loaded one wins for the long-id
   * lookup, mirroring the previous behaviour of the JSON list, while both short names keep resolving to
   * their own file. A duplicate {@code recipe.id} is logged as a warning, since it otherwise makes the
   * short name and the long id silently run two different recipes.
   *
   * @param tempDir the temporary directory holding the settings folder.
   * @throws Exception on I/O errors.
   */
  @Test
  void testDuplicateLongIdLastWins(@TempDir Path tempDir) throws Exception {
    writeRecipe(tempDir, "First", "recipe.id=org.openrewrite.java.format.AutoFormat\nrecipe.description=first\n");
    writeRecipe(tempDir, "Second", "recipe.id=org.openrewrite.java.format.AutoFormat\nrecipe.description=second\n");
    RecipeManager manager = new RecipeManager(() -> tempDir, new FileAccessImpl(new IdeTestContext()));

    assertThat(manager.getRecipe("org.openrewrite.java.format.AutoFormat").description).isEqualTo("second");
    // both short names keep working, and still resolve to their own file
    assertThat(manager.getRecipeNames()).containsExactly("First", "Second");
    assertThat(manager.getRecipe("First").description).isEqualTo("first");
    assertThat(manager.getRecipe("Second").description).isEqualTo("second");
  }

  /**
   * Tests that files that are not {@code .properties} files are ignored.
   *
   * @param tempDir the temporary directory holding the settings folder.
   * @throws Exception on I/O errors.
   */
  @Test
  void testUnknownExtensionIsIgnored(@TempDir Path tempDir) throws Exception {
    writeRecipe(tempDir, "AutoFormat", AUTO_FORMAT_PROPERTIES);
    Files.writeString(tempDir.resolve("README.md"), "not a recipe");
    Files.writeString(tempDir.resolve("notes.txt"), "also not a recipe");
    RecipeManager manager = new RecipeManager(() -> tempDir, new FileAccessImpl(new IdeTestContext()));

    assertThat(manager.getRecipeNames()).containsExactly("AutoFormat");
  }

  /**
   * Tests that a missing settings directory does not throw and yields an empty, not-loaded manager. This
   * is the state of a fresh install that has not pulled the settings folder yet.
   *
   * @param tempDir the temporary directory (no settings folder present).
   */
  @Test
  void testMissingDirectoryDoesNotThrow(@TempDir Path tempDir) {
    Path missing = tempDir.resolve("openrewrite");
    RecipeManager manager = new RecipeManager(() -> missing, new FileAccessImpl(new IdeTestContext()));

    assertThat(manager.isLoaded()).isFalse();
    assertThat(manager.getRecipeNames()).isEmpty();
    assertThat(manager.hasRecipe("AutoFormat")).isFalse();
    assertThat(manager.getRecipe("AutoFormat")).isNull();
  }

  /**
   * Tests that an existing but EMPTY settings directory is not reported as loaded, so that
   * {@code ide rewrite} still shows the "No OpenRewrite recipes configured" hint.
   *
   * @param tempDir the temporary directory (empty settings folder).
   * @throws Exception on I/O errors.
   */
  @Test
  void testEmptyDirectoryIsNotLoaded(@TempDir Path tempDir) throws Exception {
    Files.createDirectories(tempDir);
    RecipeManager manager = new RecipeManager(() -> tempDir, new FileAccessImpl(new IdeTestContext()));

    assertThat(manager.isLoaded()).isFalse();
    assertThat(manager.getRecipeNames()).isEmpty();
  }

  /**
   * Tests that a {@code null} directory supplier yields an empty, not-loaded manager.
   */
  @Test
  void testNullPathDoesNotThrow() {
    RecipeManager manager = new RecipeManager(null, new FileAccessImpl(new IdeTestContext()));

    assertThat(manager.isLoaded()).isFalse();
    assertThat(manager.getRecipeNames()).isEmpty();
  }

  /**
   * Tests that an unparseable properties file is reported as a {@link CliException} naming the offending
   * file AND the reason, so the user can find the broken one among many and know what is wrong with it.
   *
   * @param tempDir the temporary directory holding the settings folder.
   * @throws Exception on I/O errors.
   */
  @Test
  void testMalformedConfigThrowsNamingTheFile(@TempDir Path tempDir) throws Exception {
    writeRecipe(tempDir, "Broken", "recipe.id=Foo\nbad=\\uZZZZ\n");
    RecipeManager manager = new RecipeManager(() -> tempDir, new FileAccessImpl(new IdeTestContext()));

    assertThatThrownBy(manager::isLoaded).isInstanceOf(CliException.class)
        .satisfies(e -> assertThat(e.getMessage()).contains("Broken.properties").contains("Malformed"));
  }

  /**
   * Tests that a settings folder holding no {@code *.properties} file at all is reported like a missing
   * one by {@link RecipeManager#isLoaded()}, so that {@code ide rewrite} shows its hint. The settings
   * folder itself still resolves, which is what tells the two cases apart in that message.
   *
   * @param tempDir the temporary directory holding a settings folder with only a README.
   * @throws Exception on I/O errors.
   */
  @Test
  void testDirectoryWithoutRecipeFilesIsNotLoaded(@TempDir Path tempDir) throws Exception {
    Files.createDirectories(tempDir);
    Files.writeString(tempDir.resolve("README.md"), "not a recipe");
    RecipeManager manager = new RecipeManager(() -> tempDir, new FileAccessImpl(new IdeTestContext()));

    assertThat(manager.isLoaded()).isFalse();
    assertThat(manager.getRecipeNames()).isEmpty();
    assertThat(manager.getConfigDir()).isEqualTo(tempDir);
  }
}
