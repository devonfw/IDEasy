package com.devonfw.tools.ide.commandlet.check.ecosystem;

import java.nio.file.Path;
import java.util.Set;

/**
 * The JavaScript programming language ecosystem.
 */
public final class JavaScriptEcosystem extends ProgrammingLanguage {

  public JavaScriptEcosystem() {
    super(Set.of("node_modules/"));
  }

  @Override
  public String getName() {
    return "JavaScript";
  }

  @Override
  public boolean detects(Path file) {
    return file.getFileName().toString().endsWith(".js");
  }
}
