package com.devonfw.tools.ide.commandlet.check.ecosystem;

import java.nio.file.Path;
import java.util.Set;

/**
 * Describes a technology that can be detected in a repository.
 */
public abstract class Ecosystem {

  private final Set<String> gitignorePatterns;

  /**
   * @param gitignorePatterns the immutable patterns recommended for this ecosystem.
   */
  protected Ecosystem(Set<String> gitignorePatterns) {
    this.gitignorePatterns = Set.copyOf(gitignorePatterns);
  }

  /**
   * @return the name of this ecosystem.
   */
  public abstract String getName();

  /**
   * @param file the repository file to check.
   * @return {@code true} if this ecosystem is indicated by the given file.
   */
  public abstract boolean detects(Path file);

  /**
   * @return the Git ignore patterns recommended for this ecosystem.
   */
  public final Set<String> getGitignorePatterns() {
    return this.gitignorePatterns;
  }
}
