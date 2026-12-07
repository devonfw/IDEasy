package com.devonfw.tools.ide.process;

/**
 * Scope of an environment variable.
 * <p>
 * The scope controls whether a variable is (a) exported to the user's shell via {@code ide env} (and thereby inherited by the IDEasy process and all
 * {@link ProcessContext process contexts}) and (b) set in {@link ProcessContext} process environments. External code should always decide based on
 * {@link #isExport()} and {@link #isEnvironmentOnly()} instead of comparing enum constants directly so that the introduction of a new constant cannot be
 * overlooked.
 */
public enum VariableScope {

  /**
   * Variable is local to the environment: it is <b>not</b> exported to the shell (and thus not inherited by child processes) and is <b>not</b> set in the
   * {@link ProcessContext} process environment either - the scope only makes the intent explicit that the variable is tool-internal.
   */
  LOCAL(false, false),

  /**
   * Variable is exported to the shell (and inherited by the IDEasy process and its child processes) and additionally set in the
   * {@link ProcessContext} process environment.
   */
  EXPORT(true, false),

  /**
   * Variable is exported to the shell (and inherited by the IDEasy process and its child processes) but is <b>not</b> set in {@link ProcessContext} process
   * environments. Instead it is explicitly <b>removed</b> from them, because it is already present via inheritance from the exported shell environment.
   * <p>
   * This is the right scope for variables that are only meaningful for specific tools (e.g. {@code npm_config_prefix}): they are exported so that the tool
   * works from the user's console, but they must not leak into the processes of <b>other</b> tools that inherit the IDEasy environment (see issue #2544).
   */
  EXPORT_ENV_ONLY(true, true);

  /** Indicates whether the variable is exported to the shell. */
  private final boolean isExport;

  /** Indicates whether the variable is environment-only (removed from {@link ProcessContext} environments instead of being set). */
  private final boolean isEnvironmentOnly;

  /**
   * The constructor.
   *
   * @param isExport the value for {@link #isExport()}.
   * @param isEnvironmentOnly the value for {@link #isEnvironmentOnly()}.
   */
  VariableScope(boolean isExport, boolean isEnvironmentOnly) {

    this.isExport = isExport;
    this.isEnvironmentOnly = isEnvironmentOnly;
  }

  /**
   * @return {@code true} if the variable is exported to the user's shell (and thereby inherited by the IDEasy process and all
   *     {@link ProcessContext process contexts}), {@code false} otherwise.
   */
  public boolean isExport() {

    return this.isExport;
  }

  /**
   * @return {@code true} if the variable is environment-only, i.e. it must not be set in {@link ProcessContext} process environments but removed there
   *     (since the inherited shell value would leak into processes of unrelated tools), {@code false} otherwise.
   */
  public boolean isEnvironmentOnly() {

    return this.isEnvironmentOnly;
  }
}
