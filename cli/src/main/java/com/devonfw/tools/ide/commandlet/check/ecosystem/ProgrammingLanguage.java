package com.devonfw.tools.ide.commandlet.check.ecosystem;

import java.util.Set;

/**
 * An ecosystem representing a programming language.
 */
public abstract class ProgrammingLanguage extends Ecosystem {

  /**
   * @param gitignorePatterns the patterns recommended for this programming language.
   */
  protected ProgrammingLanguage(Set<String> gitignorePatterns) {
    super(gitignorePatterns);
  }
}
