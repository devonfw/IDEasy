package com.devonfw.tools.ide.version;

/**
 * {@link Enum} to influence how a version identifier is parsed. Unfortunately tool vendors do not always follow best-practices and there is no official
 * standard for version numbers. As a result the version "1.0b1" can mean different things in different ool contexts: For one tool it identifies the first
 * <em>beta</em> pre-release for the upcoming "1.0" version (unstable version) while for another tool the same version string could mean that this is the
 * official "1.0" version with <em>build</em> number 1 (stable version). As a result we have contradicting information about
 * {@link VersionIdentifier#isStable()} here and can only solve it by providing this enum as a hint to the
 * {@link VersionIdentifier#ofRequired(String) parsing}.
 */
public enum VersionParseMode {

  /** The default mode (keep BETA_OR_BUILD as further unspecified and treat as stable). */
  DEFAULT,

  /** Mode to map {@link VersionPhase#BETA_OR_BUILD} to {@link VersionPhase#BETA}. */
  BETA() {
    @Override
    public VersionPhase remap(VersionPhase phase) {

      if (phase == VersionPhase.BETA_OR_BUILD) {
        return VersionPhase.BETA;
      }
      return super.remap(phase);
    }
  },

  /** Mode to map {@link VersionPhase#BETA_OR_BUILD} to {@link VersionPhase#BUILD}. */
  BUILD() {
    @Override
    public VersionPhase remap(VersionPhase phase) {

      if (phase == VersionPhase.BETA_OR_BUILD) {
        return VersionPhase.BUILD;
      }
      return super.remap(phase);
    }
  },
  ;

  /**
   * @param phase the original {@link VersionPhase}.
   * @return the mapped {@link VersionPhase} to use.
   */
  public VersionPhase remap(VersionPhase phase) {
    return phase;
  }
}
