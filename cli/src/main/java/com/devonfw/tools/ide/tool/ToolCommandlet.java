package com.devonfw.tools.ide.tool;

import com.devonfw.tools.ide.commandlet.Commandlet;
import com.devonfw.tools.ide.common.Tags;
import com.devonfw.tools.ide.version.VersionIdentifier;
import com.devonfw.tools.ide.version.VersionParseMode;

/**
 * {@link Commandlet} for a tool managed by IDEasy.
 */
public interface ToolCommandlet extends Commandlet, Tags {

  /**
   * @return the {@link VersionParseMode} to use for versions of this tool.
   * @see VersionIdentifier#ofRequired(String, VersionParseMode)
   */
  default VersionParseMode getVersionParseMode() {

    return VersionParseMode.DEFAULT;
  }

}
