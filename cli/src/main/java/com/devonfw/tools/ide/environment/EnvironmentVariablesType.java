package com.devonfw.tools.ide.environment;

//We let checkstyle ignore this, because we need these imports for the javadoc. Checkstyle however will recognize this as unused imports.
//CHECKSTYLE:OFF

import com.devonfw.tools.ide.process.EnvironmentContext;
import com.devonfw.tools.ide.tool.AbstractLocalToolCommandlet;
import com.devonfw.tools.ide.tool.ToolInstallation;
//CHECKSTYLE:ON

/**
 * The type of an instance of {@link EnvironmentVariables}.
 *
 * @see EnvironmentVariables#getType()
 */
public enum EnvironmentVariablesType {

  /** Type of {@link EnvironmentVariables} from the {@link System#getenv() system environment}. */
  SYSTEM,

  /**
   * Type of {@link EnvironmentVariables} from the {@link com.devonfw.tools.ide.context.IdeContext#getUserHome() users HOME directory}.
   */
  USER,

  /**
   * Type of {@link EnvironmentVariables} from the {@link com.devonfw.tools.ide.context.IdeContext#getSettingsPath() settings directory}.
   */
  SETTINGS,

  /**
   * Type of {@link EnvironmentVariables} from the {@link com.devonfw.tools.ide.context.IdeContext#getWorkspacePath() workspace directory}.
   */
  WORKSPACE,

  /**
   * Type of {@link EnvironmentVariables} from the {@link com.devonfw.tools.ide.context.IdeContext#getConfPath() conf directory}. Allows the user to override or
   * customize project specific variables.
   */
  CONF,

  /**
   * Type of {@link EnvironmentVariables} that contains the logic to resolve variables from values with "${«variable»}" syntax.
   *
   * @see EnvironmentVariablesResolved
   */
  RESOLVED,

  /**
   * Type of {@link EnvironmentVariables} from the virtual
   * {@link AbstractLocalToolCommandlet#setEnvironment(EnvironmentContext, ToolInstallation, com.devonfw.tools.ide.tool.ToolInstallRequest) tool environment}.
   */
  TOOL

}
