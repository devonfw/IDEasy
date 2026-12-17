package com.devonfw.tools.ide.tool.yarn;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.common.Tag;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.json.JsonMapping;
import com.devonfw.tools.ide.process.ProcessContext;
import com.devonfw.tools.ide.process.ProcessErrorHandling;
import com.devonfw.tools.ide.process.ProcessMode;
import com.devonfw.tools.ide.process.ProcessResult;
import com.devonfw.tools.ide.tool.node.NodeBasedBuildTool;
import com.devonfw.tools.ide.tool.npm.NpmBasedCommandlet;
import com.devonfw.tools.ide.version.VersionIdentifier;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * {@link NpmBasedCommandlet} for <a href="https://yarnpkg.com">yarn</a>.
 */
public class Yarn extends NpmBasedCommandlet implements NodeBasedBuildTool {

  private static final String YARN_LOCK = "yarn.lock";

  private static final ObjectMapper MAPPER = JsonMapping.create();

  /** The default value of the {@code YARN_RELEASE_OPTS} variable used to build and deploy a release. */
  private static final String DEFAULT_RELEASE_OPTS = "publish --non-interactive";

  /**
   * The constructor.
   *
   * @param context the {@link IdeContext}.
   */
  public Yarn(IdeContext context) {

    super(context, "yarn", Set.of(Tag.TYPE_SCRIPT, Tag.BUILD));
  }

  /**
   * Runs yarn's own entry point via the IDEasy-managed node runtime instead of the PATH {@code yarn} launcher, so that corepack installing its own {@code yarn}
   * launcher does not hijack {@code ide yarn}.
   *
   * @param pc the {@link ProcessContext}.
   * @param processMode the {@link ProcessMode}.
   */
  @Override
  protected void configureToolBinary(ProcessContext pc, ProcessMode processMode) {

    Path yarnEntry = resolveYarnEntryPoint();
    if (yarnEntry != null && Files.exists(yarnEntry)) {
      pc.executable(this.context.getPath().findBinaryPathByName("node"));
      pc.addArg(yarnEntry.toString());
    } else {
      super.configureToolBinary(pc, processMode);
    }
  }

  /**
   * @return the {@link Path} to the yarn entry point of the installed yarn package, or {@code null} if the npm global prefix is not available.
   */
  private Path resolveYarnEntryPoint() {

    Path prefix = getInstalledLocation();
    if (prefix == null) {
      return null;
    }
    String packagesFolder = this.context.getSystemInfo().isWindows() ? "node_modules" : "lib/node_modules";
    return prefix.resolve(packagesFolder).resolve("yarn").resolve("bin").resolve("yarn.js");
  }

  /**
   * @param directory the {@link Path} to the folder to check.
   * @return {@code true} if the given folder is reserved for yarn, {@code false} otherwise.
   */
  public static boolean isReserved(Path directory) {

    if (directory == null) {
      return false;
    }
    Path lockFile = directory.resolve(YARN_LOCK);
    return Files.exists(lockFile);
  }

  @Override
  public VersionIdentifier getProjectVersion(Path projectPath) {

    Path packageJson = projectPath.resolve(PACKAGE_JSON);
    JsonNode version;
    try {
      version = MAPPER.readTree(packageJson.toFile()).get("version");
    } catch (IOException e) {
      throw new CliException("Failed to read " + packageJson, e);
    }
    if ((version == null) || !version.isTextual()) {
      throw new CliException("Could not find 'version' in " + packageJson);
    }
    return VersionIdentifier.ofRequired(version.asText());
  }

  @Override
  public void setProjectVersion(Path projectPath, VersionIdentifier version) {

    runTool(List.of("--cwd", projectPath.toString(), "version", "--new-version", version.toString(), "--no-git-tag-version"));
  }

  @Override
  public ProcessResult buildAndDeploy(List<String> additionalArgs) {

    String options = this.context.getVariables().get("YARN_RELEASE_OPTS");
    if ((options == null) || options.isBlank()) {
      options = DEFAULT_RELEASE_OPTS;
    }
    List<String> args = new ArrayList<>(List.of(options.split("\\s+")));
    args.addAll(additionalArgs);
    return runTool(ProcessMode.DEFAULT, null, ProcessErrorHandling.NONE, args);
  }
}
