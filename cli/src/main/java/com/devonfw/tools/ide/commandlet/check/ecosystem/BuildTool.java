package com.devonfw.tools.ide.commandlet.check.ecosystem;

import java.util.Set;

/**
 * An ecosystem representing a build tool.
 */
public abstract class BuildTool extends Ecosystem {

  /**
   * @param gitignorePatterns the patterns recommended for this build tool.
   */
  protected BuildTool(Set<String> gitignorePatterns) {
    super(gitignorePatterns);
  }
}
