package com.devonfw.tools.ide.tool.openrewrite;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.io.FileAccess;

/**
 * Manages the loading and lookup of OpenRewrite {@link RecipeWrapper} configurations from the
 * {@code openrewrite/} folder of the {@code ide-settings} settings folder. Each recipe is one
 * {@code *.properties} file whose filename (without extension) is the recipe's short name.
 * <p>
 * The location of the settings folder is resolved lazily (on first query) via the given
 * {@link Supplier}, because the commandlet is constructed before the {@code IdeContext} has resolved
 * its settings folder. Loading is also tolerant: a missing settings folder (e.g. a fresh install that
 * has not pulled the settings folder yet) yields an empty set rather than an error, so the commandlet
 * can be constructed for {@code ide help} and auto-completion without a settings folder present.
 */
public class RecipeManager {

  private static final Logger LOG = LoggerFactory.getLogger(RecipeManager.class);

  /** The key holding the official OpenRewrite recipe id. */
  private static final String KEY_ID = "recipe.id";

  /** The key holding the recipe description shown to the user. */
  private static final String KEY_DESCRIPTION = "recipe.description";

  /** The key holding the reference URL of the recipe. */
  private static final String KEY_URL = "recipe.url";

  private final Supplier<Path> configDirProvider;

  private final FileAccess fileAccess;

  private Map<String, RecipeWrapper> recipes = Collections.emptyMap();

  /** Secondary index from the long {@code recipe.id} to the short name, used for lookup by long id. */
  private Map<String, String> longIds = Collections.emptyMap();

  private boolean loaded;

  /**
   * The constructor.
   *
   * @param configDirProvider the {@link Supplier} resolving the {@link Path} to the {@code openrewrite/}
   *     settings folder on first use, or {@code null} if no settings folder is available.
   * @param fileAccess the {@link FileAccess} used to read the settings folder, as all other settings do.
   */
  public RecipeManager(Supplier<Path> configDirProvider, FileAccess fileAccess) {
    this.configDirProvider = configDirProvider;
    this.fileAccess = fileAccess;
  }

  /**
   * @return the currently resolved {@link Path} to the settings folder, or {@code null} if none.
   */
  private Path resolveConfigDir() {

    return this.configDirProvider == null ? null : this.configDirProvider.get();
  }

  /**
   * Loads all recipe properties files from the configured settings folder (idempotent).
   */
  private synchronized void load() {

    if (this.loaded) {
      return;
    }
    Path configDir = resolveConfigDir();
    this.loaded = true;
    if (configDir == null) {
      return;
    }
    Map<String, RecipeWrapper> byShortName = new LinkedHashMap<>();
    Map<String, String> byLongId = new LinkedHashMap<>();
    // listChildren returns an empty list for a missing directory, and only regular files, so the
    // previously missing directory and the empty directory both end up here as "no recipes"
    List<Path> files = this.fileAccess.listChildren(configDir, RecipeManager::isPropertiesFile).stream()
        .filter(Files::isRegularFile).sorted().toList();
    for (Path file : files) {
      RecipeWrapper wrapper = readRecipe(file);
      String shortName = shortName(file);
      byShortName.put(shortName, wrapper);
      if ((wrapper.id != null) && !wrapper.id.isBlank()) {
        String previous = byLongId.put(wrapper.id, shortName);
        if (previous != null) {
          // two files claiming the same recipe.id would silently make the short name and the long id
          // resolve to different recipes, so warn instead of letting the last one quietly win
          LOG.warn("Recipe id {} is claimed by more than one recipe file: {} and {}. Looking it up by id will run {}.", wrapper.id,
              configDir.resolve(previous + IdeContext.EXT_PROPERTIES), configDir.resolve(shortName + IdeContext.EXT_PROPERTIES), shortName);
        }
      }
    }
    this.recipes = Collections.unmodifiableMap(byShortName);
    this.longIds = Collections.unmodifiableMap(byLongId);
  }

  private static boolean isPropertiesFile(Path file) {

    String filename = file.getFileName().toString();
    return filename.endsWith(IdeContext.EXT_PROPERTIES);
  }

  /**
   * @param file the properties file.
   * @return the short name of the recipe, which is the filename without the {@code .properties} extension.
   */
  private static String shortName(Path file) {

    String filename = file.getFileName().toString();
    return filename.substring(0, filename.length() - IdeContext.EXT_PROPERTIES.length());
  }

  /**
   * Reads a single recipe properties file.
   *
   * @param file the file to read.
   * @return the parsed {@link RecipeWrapper}.
   */
  private RecipeWrapper readRecipe(Path file) {

    Properties properties = new Properties();
    try {
      this.fileAccess.readProperties(file, properties);
    } catch (RuntimeException e) {
      // FileAccess.readProperties reports a malformed unicode escape as the IllegalArgumentException of
      // Properties.load, and an unreadable file as an IllegalStateException, so both must be caught here
      // to name the offending file instead of leaking a raw JDK exception. Do not write the backslash-u
      // form in this comment: Java translates unicode escapes before parsing, so a literal backslash-u
      // followed by non-hex characters is a compile error even inside a comment.
      //
      // Deliberately fail-loud rather than warn-and-skip: the settings folder is distributed via git and
      // shared by everyone, so a single broken file must not silently drop every recipe next to it. The
      // user gets the offending filename here instead of a confusing "recipe not found" later on.
      throw new CliException("Failed to load OpenRewrite recipe " + file + ": " + e.getMessage(), e);
    }
    Map<String, String> passThrough = new LinkedHashMap<>();
    for (String key : properties.stringPropertyNames()) {
      if (!isReservedKey(key)) {
        passThrough.put(key, properties.getProperty(key));
      }
    }
    return new RecipeWrapper(properties.getProperty(KEY_ID), properties.getProperty(KEY_DESCRIPTION),
        properties.getProperty(KEY_URL), passThrough);
  }

  /**
   * @param key the properties key.
   * @return {@code true} if the given key is reserved for recipe metadata rather than being forwarded as a
   *     {@code -D} option, {@code false} otherwise.
   */
  private static boolean isReservedKey(String key) {

    return KEY_ID.equals(key) || KEY_DESCRIPTION.equals(key) || KEY_URL.equals(key);
  }

  /**
   * @return {@code true} if at least one recipe was loaded, {@code false} otherwise: neither a settings
   *     folder nor an existing settings folder without any {@code *.properties} file has a recipe.
   *     {@link #getConfigDir() null vs. non-null} is what tells the two cases apart.
   */
  public boolean isLoaded() {
    load();
    return !this.recipes.isEmpty();
  }

  /**
   * @return the {@link Path} to the configured settings folder, or {@code null} if none was configured.
   */
  public Path getConfigDir() {

    return resolveConfigDir();
  }

  /**
   * @return the short names of the loaded recipes (the filenames), sorted, so that auto-completion
   *     is stable. Long recipe ids are deliberately NOT included.
   */
  public List<String> getRecipeNames() {
    load();
    return List.copyOf(this.recipes.keySet());
  }

  /**
   * Checks whether a recipe with the given name has been loaded. Both the short name (the filename)
   * and the long recipe id are accepted.
   *
   * @param recipeName the short name or the long recipe id.
   * @return {@code true} if a matching recipe was loaded.
   */
  public boolean hasRecipe(String recipeName) {
    load();
    return resolveName(recipeName) != null;
  }

  /**
   * @param recipeName the short name or the long recipe id.
   * @return the {@link RecipeWrapper} for the given name, or {@code null} if not loaded.
   */
  public RecipeWrapper getRecipe(String recipeName) {
    load();
    return this.recipes.get(resolveName(recipeName));
  }

  /**
   * Resolves the given name to a short name, accepting both the short name itself and the long recipe id.
   *
   * @param recipeName the short name or the long recipe id.
   * @return the short name, or {@code null} if unknown.
   */
  private String resolveName(String recipeName) {

    if (this.recipes.containsKey(recipeName)) {
      return recipeName;
    }
    return this.longIds.get(recipeName);
  }
}
