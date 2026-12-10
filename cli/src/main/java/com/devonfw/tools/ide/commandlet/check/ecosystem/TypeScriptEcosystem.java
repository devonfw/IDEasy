package com.devonfw.tools.ide.commandlet.check.ecosystem;

import java.nio.file.Path;
import java.util.Set;

/**
 * The TypeScript programming language ecosystem.
 */
public final class TypeScriptEcosystem extends ProgrammingLanguage {

  public TypeScriptEcosystem() {
    super(Set.of("node_modules/"));
  }

  @Override
  public String getName() {
    return "TypeScript";
  }

  @Override
  public boolean detects(Path file) {
    return file.getFileName().toString().endsWith(".ts");
  }
}
