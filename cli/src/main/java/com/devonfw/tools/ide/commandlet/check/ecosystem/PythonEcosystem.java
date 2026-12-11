package com.devonfw.tools.ide.commandlet.check.ecosystem;

import java.nio.file.Path;
import java.util.Set;

/**
 * The Python programming language ecosystem.
 */
public final class PythonEcosystem extends ProgrammingLanguage {

  public PythonEcosystem() {
    super(Set.of("__pycache__/", "*.pyc", "*.pyo"));
  }

  @Override
  public String getName() {
    return "Python";
  }

  @Override
  public boolean detects(Path file) {
    return file.getFileName().toString().endsWith(".py");
  }
}
