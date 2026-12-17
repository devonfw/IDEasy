package com.devonfw.tools.ide.commandlet.check.ecosystem;

import java.nio.file.Path;
import java.util.Set;

/**
 * The Java programming language ecosystem.
 */
public final class JavaEcosystem extends ProgrammingLanguage {

  public JavaEcosystem() {
    super(Set.of("*.class", "*.jar", "*.hprof", "*.war", "*.ear"));
  }

  @Override
  public String getName() {
    return "Java";
  }

  @Override
  public boolean detects(Path file) {
    return file.getFileName().toString().endsWith(".java");
  }
}
