package com.devonfw.tools.ide.tool.node;

import java.nio.file.Files;
import java.nio.file.Path;

import com.devonfw.tools.ide.tool.BuildTool;
import com.devonfw.tools.ide.tool.yarn.Yarn;

/**
 * Extends {@link BuildTool} for node.js based tools like {@link com.devonfw.tools.ide.tool.npm.Npm} or {@link Yarn}.
 */
public interface NodeBasedBuildTool extends BuildTool {

  /** File name of the {@link #findBuildDescriptor(Path) build descriptor} of a node based project (npm/yarn). */
  String PACKAGE_JSON = "package.json";

  @Override
  default Path findBuildDescriptor(Path directory) {

    boolean reservedForYarn = Yarn.isReserved(directory);
    if (reservedForYarn != (this instanceof Yarn)) {
      return null;
    }
    Path buildDescriptor = directory.resolve(PACKAGE_JSON);
    if (Files.exists(buildDescriptor)) {
      return buildDescriptor;
    }
    return null;
  }

}
