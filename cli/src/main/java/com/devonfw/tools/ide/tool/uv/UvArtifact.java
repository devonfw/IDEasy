package com.devonfw.tools.ide.tool.uv;

import java.util.Objects;

import com.devonfw.tools.ide.tool.repository.SoftwareArtifact;
import com.devonfw.tools.ide.version.VersionParseMode;

/**
 * Simple type representing a uv tool artifact resolved from PyPI.
 */
public final class UvArtifact extends SoftwareArtifact {

  private final String name;

  /**
   * The constructor.
   *
   * @param name the {@link #getName() name}.
   * @param version the {@link #getVersion() version}.
   * @param versionParseMode the {@link #getVersionParseMode() version parse mode}.
   */
  public UvArtifact(String name, String version, VersionParseMode versionParseMode) {
    super(version, versionParseMode);
    this.name = requireNotEmpty(name, "name");
  }

  /**
   * @return the package name in PyPi.
   */
  public String getName() {
    return this.name;
  }

  @Override
  protected String computeKey() {
    return this.name + "@" + this.version;
  }

  @Override
  public boolean equals(Object obj) {
    if (obj == this) {
      return true;
    } else if (obj instanceof UvArtifact other) {
      return this.name.equals(other.name) && this.version.equals(other.version);
    }
    return false;
  }

  @Override
  public int hashCode() {
    return Objects.hash(this.name, this.version);
  }
}
