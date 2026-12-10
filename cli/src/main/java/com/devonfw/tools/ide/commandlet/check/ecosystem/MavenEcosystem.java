package com.devonfw.tools.ide.commandlet.check.ecosystem;

import java.nio.file.Path;
import java.util.Set;

/**
 * The Maven build tool ecosystem.
 */
public final class MavenEcosystem extends BuildTool {

  public MavenEcosystem() {
    super(Set.of("target/", "release.properties"));
  }

  @Override
  public String getName() {
    return "Maven";
  }

  @Override
  public boolean detects(Path file) {
    return file.getFileName().toString().equals("pom.xml");
  }
}
