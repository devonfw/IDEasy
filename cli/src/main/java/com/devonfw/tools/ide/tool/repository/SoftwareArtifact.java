package com.devonfw.tools.ide.tool.repository;

import com.devonfw.tools.ide.version.VersionParseMode;

/**
 * Abstract base class for software artifacts like {@link com.devonfw.tools.ide.tool.mvn.MvnArtifact} or {@link com.devonfw.tools.ide.tool.npm.NpmArtifact}.
 */
public abstract class SoftwareArtifact {

  protected final String version;

  protected final VersionParseMode versionParseMode;

  private String key;

  /**
   * The constructor.
   *
   * @param version the {@link #getVersion() version}.
   * @param versionParseMode the {@link VersionParseMode}.
   */
  public SoftwareArtifact(String version, VersionParseMode versionParseMode) {
    super();
    this.version = requireNotEmpty(version, "version");
    this.versionParseMode = versionParseMode;
  }

  /**
   * @return the version.
   * @see com.devonfw.tools.ide.version.VersionIdentifier
   */
  public String getVersion() {
    return this.version;
  }

  /**
   * @return the {@link VersionParseMode}.
   */
  public VersionParseMode getVersionParseMode() {

    return this.versionParseMode;
  }

  /**
   * @return the artifact key as unique identifier.
   */
  public String getKey() {

    if (this.key == null) {
      this.key = computeKey();
    }
    return this.key;
  }

  protected abstract String computeKey();

  @Override
  public String toString() {
    return getKey();
  }

  protected static String requireNotEmpty(String value, String propertyName) {

    if (isEmpty(value)) {
      throw new IllegalArgumentException("Artifact property " + propertyName + " must not be empty.");
    }
    return value;
  }

  private static boolean isEmpty(String value) {

    return ((value == null) || value.isEmpty());
  }

}
