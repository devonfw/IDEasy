package com.devonfw.tools.ide.tool.pnpm;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.common.Tag;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.json.JsonMapping;
import com.devonfw.tools.ide.tool.AbstractLocalToolCommandlet;
import com.devonfw.tools.ide.version.VersionIdentifier;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * {@link AbstractLocalToolCommandlet} for <a href="https://pnpm.io/">pnpm</a>, a fast, disk-space-efficient package manager for JavaScript and Node.js. pnpm is
 * distributed as a self-contained standalone executable, so no separate Node.js installation is required (compare {@code npm} or {@code yarn} which are based
 * on Node.js). The version of the tool to install is determined from the {@code packageManager} field of the {@code package.json} file of the current project
 * (e.g. {@code pnpm@11.0.0}) if present, otherwise from the {@code PNPM_VERSION} variable, or the latest version otherwise.
 */
public class Pnpm extends AbstractLocalToolCommandlet {

  private static final Logger LOG = LoggerFactory.getLogger(Pnpm.class);

  private static final String PNPM_LOCK = "pnpm-lock.yaml";

  private static final String PACKAGE_JSON = "package.json";

  private static final String PACKAGE_MANAGER_FIELD = "packageManager";

  /** Matches the {@code packageManager} field format {@code pnpm@x.y.z} optionally followed by an integrity hash (e.g. {@code pnpm@11.0.0+sha512...}). */
  private static final Pattern PACKAGE_MANAGER_PATTERN = Pattern.compile("pnpm@(\\d+\\.\\d+\\.\\d+)(\\+\\S+)?");

  private static final ObjectMapper MAPPER = JsonMapping.create();

  /**
   * The constructor.
   *
   * @param context the {@link IdeContext}.
   */
  public Pnpm(IdeContext context) {

    super(context, "pnpm", Set.of(Tag.TYPE_SCRIPT, Tag.BUILD));
  }

  /**
   * @param directory the project directory to check.
   * @return {@code true} if the given {@code directory} contains a {@code pnpm-lock.yaml} file and is therefore reserved for pnpm, {@code false} otherwise.
   */
  public static boolean isReserved(Path directory) {

    if (directory == null) {
      return false;
    }
    Path lockFile = directory.resolve(PNPM_LOCK);
    return Files.exists(lockFile);
  }

  /**
   * Determines the version of pnpm to use for the project at the given {@code projectPath} from the {@code packageManager} field of its {@code package.json}
   * file (e.g. {@code pnpm@11.0.0}).
   *
   * @param projectPath the project directory to evaluate.
   * @return the {@link VersionIdentifier} pinned via the {@code packageManager} field or {@code null} if the field is missing or does not pin a valid pnpm
   *         version.
   * @throws CliException if the {@code package.json} file exists but cannot be read or parsed.
   */
  public VersionIdentifier getProjectVersion(Path projectPath) {

    Path packageJson = projectPath.resolve(PACKAGE_JSON);
    if (!Files.exists(packageJson)) {
      return null;
    }
    JsonNode packageManager;
    try {
      packageManager = MAPPER.readTree(packageJson.toFile()).get(PACKAGE_MANAGER_FIELD);
    } catch (IOException e) {
      throw new CliException("Failed to read " + packageJson, e);
    }
    if ((packageManager == null) || !packageManager.isTextual()) {
      return null;
    }
    Matcher matcher = PACKAGE_MANAGER_PATTERN.matcher(packageManager.asText());
    if (!matcher.matches()) {
      return null;
    }
    return VersionIdentifier.ofOptional(matcher.group(1));
  }

  @Override
  public VersionIdentifier getConfiguredVersion() {

    VersionIdentifier version = super.getConfiguredVersion();
    if (!version.equals(VersionIdentifier.LATEST)) {
      return version;
    }
    Path projectPath = this.context.getWorkspacePath();
    if ((projectPath == null) || !Files.isDirectory(projectPath)) {
      return version;
    }
    try {
      VersionIdentifier packageManagerVersion = getProjectVersion(projectPath);
      if (packageManagerVersion != null) {
        LOG.info("Using version {} of {} pinned via '{}' in {}/{}.", packageManagerVersion, getName(), PACKAGE_MANAGER_FIELD, projectPath, PACKAGE_JSON);
        return packageManagerVersion;
      }
    } catch (CliException e) {
      LOG.warn("Ignoring '{}': {}", PACKAGE_MANAGER_FIELD, e.getMessage());
    }
    return version;
  }

  @Override
  public String getToolHelpArguments() {

    return "--help";
  }
}
