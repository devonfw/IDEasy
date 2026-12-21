package com.devonfw.tools.ide.commandlet.check.ecosystem;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.devonfw.tools.ide.git.GitContext;
import com.devonfw.tools.ide.io.FileAccess;

/**
 * Detects supported ecosystems by scanning files in a repository.
 */
public final class EcosystemDetector {

  private static final List<Ecosystem> SUPPORTED_ECOSYSTEMS = List.of(new JavaEcosystem(), new JavaScriptEcosystem(), new TypeScriptEcosystem(),
      new PythonEcosystem(), new MavenEcosystem());

  private static final Set<String> EXCLUDED_DIRECTORIES = SUPPORTED_ECOSYSTEMS.stream()
      .flatMap(ecosystem -> ecosystem.getGitignorePatterns().stream())
      .filter(pattern -> pattern.endsWith("/"))
      .map(pattern -> pattern.substring(0, pattern.length() - 1))
      .collect(Collectors.toUnmodifiableSet());

  private EcosystemDetector() {
  }

  /**
   * @param repositoryRoot the root of the repository to scan.
   * @param fileAccess the file access abstraction used to list files.
   * @return the ecosystems detected in the repository.
   */
  public static Set<Ecosystem> detect(Path repositoryRoot, FileAccess fileAccess) {

    Set<Ecosystem> detected = new HashSet<>();
    scan(repositoryRoot, fileAccess, detected);
    return detected;
  }

  private static void scan(Path directory, FileAccess fileAccess, Set<Ecosystem> detected) {

    for (Path child : fileAccess.listChildren(directory, path -> true)) {
      if (detected.containsAll(SUPPORTED_ECOSYSTEMS)) {
        return;
      }
      if (Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS)) {
        String childName = child.getFileName().toString();
        if (!childName.equals(GitContext.GIT_FOLDER) && !childName.startsWith(".") && !EXCLUDED_DIRECTORIES.contains(childName)) {
          scan(child, fileAccess, detected);
        }
      } else if (Files.isRegularFile(child, LinkOption.NOFOLLOW_LINKS)) {
        for (Ecosystem ecosystem : SUPPORTED_ECOSYSTEMS) {
          if (ecosystem.detects(child)) {
            detected.add(ecosystem);
          }
        }
      }
    }
  }
}
