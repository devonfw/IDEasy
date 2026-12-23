package com.devonfw.ide.gui.core.helper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Pins that the app icon is only ever loaded through the guarded {@link FxHelper#addIconToStage(javafx.stage.Stage, String)} helper. Loading {@code new
 * Image(ICON_PATH)} or calling {@code getIcons().add(...)} directly throws an {@link IllegalArgumentException} when the icon is missing from the classpath,
 * which used to crash dialogs (and, via the uncaught-exception handler, risked an endless error-dialog loop). Such unguarded usages must not be introduced
 * again, so this test scans the GUI sources and fails on any hit outside {@link FxHelper}.
 */
public class GuardedIconLoadingTest extends Assertions {

  /** Matches a direct image construction or a direct icon registration, i.e. the two ways the icon could be loaded without the shared guard. */
  private static final Pattern UNGUARDED_ICON_LOADING = Pattern.compile("new\\s+Image\\s*\\(|getIcons\\s*\\(\\s*\\)\\s*\\.\\s*add\\s*\\(");

  /** The only class allowed to contain the unguarded pattern is the shared helper itself. */
  private static final String GUARDED_HELPER = "FxHelper.java";

  /**
   * Scans all Java sources of the GUI module for direct image construction or direct icon registration outside the shared helper.
   */
  @Test
  void testIconIsOnlyLoadedThroughTheGuardedHelper() throws IOException {

    Path guiMainJava = Path.of("src", "main", "java");
    assertThat(guiMainJava).as("GUI main source directory must exist relative to the module folder").isDirectory();
    List<Path> javaSources;
    try (var paths = Files.walk(guiMainJava)) {
      javaSources = paths.filter(path -> path.toString().endsWith(".java")).toList();
    }
    assertThat(javaSources).as("GUI module must contain Java sources to scan").isNotEmpty();

    for (Path source : javaSources) {
      if (source.getFileName().toString().equals(GUARDED_HELPER)) {
        continue;
      }
      String content = Files.readString(source, StandardCharsets.UTF_8);
      assertThat(UNGUARDED_ICON_LOADING.matcher(content).find())
          .as("Icon must only be loaded via FxHelper.addIconToStage, but %s loads it directly", source.getFileName())
          .isFalse();
    }
  }
}
