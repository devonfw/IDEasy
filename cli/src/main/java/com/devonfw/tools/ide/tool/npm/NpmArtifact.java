package com.devonfw.tools.ide.tool.npm;

import java.util.Objects;

import com.devonfw.tools.ide.tool.repository.SoftwareArtifact;
import com.devonfw.tools.ide.version.VersionParseMode;

/**
 * Simple type representing a npm artifact.
 */
public final class NpmArtifact extends SoftwareArtifact {

  private final String name;

  /**
   * The constructor.
   *
   * @param name the {@link #getName() name}.
   * @param version the {@link #getVersion() version}.
   * @param versionParseMode the {@link #getVersionParseMode() version parse mode}.
   */
  public NpmArtifact(String name, String version, VersionParseMode versionParseMode) {
    super(version, versionParseMode);
    this.name = requireNotEmpty(name, "name");
  }

  /**
   * @return the package name (e.g. "corepack" or "@angular/cli").
   */
  public String getName() {
    return this.name;
  }

  /**
   * @param newVersion the new value of {@link #getVersion()}.
   * @return a new {@link NpmArtifact} with the given version.
   */
  public NpmArtifact withVersion(String newVersion) {

    if (this.version.equals(newVersion)) {
      return this;
    }
    return new NpmArtifact(this.name, newVersion, this.versionParseMode);
  }

  /**
   * @param newVersionParseMode the new value of {@link #getVersionParseMode()}.
   * @return a new {@link NpmArtifact} with the given {@link VersionParseMode}.
   */
  public NpmArtifact withVersionParseMode(VersionParseMode newVersionParseMode) {

    if (this.versionParseMode == newVersionParseMode) {
      return this;
    }
    return new NpmArtifact(this.name, this.version, newVersionParseMode);
  }

  @Override
  protected String computeKey() {

    return this.name + '@' + this.version;
  }

  @Override
  public int hashCode() {
    return Objects.hash(this.name, this.version);
  }

  @Override
  public boolean equals(Object obj) {
    if (obj == this) {
      return true;
    } else if (obj instanceof NpmArtifact other) {
      return this.name.equals(other.name) && this.version.equals(other.version);
    }
    return false;
  }

}
