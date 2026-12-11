package com.devonfw.tools.ide.tool;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.common.Tag;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.io.FileAccess;
import com.devonfw.tools.ide.log.IdeLogLevel;
import com.devonfw.tools.ide.os.WindowsAppInstallation;
import com.devonfw.tools.ide.os.WindowsHelper;
import com.devonfw.tools.ide.process.ProcessContext;
import com.devonfw.tools.ide.process.ProcessErrorHandling;
import com.devonfw.tools.ide.process.ProcessMode;
import com.devonfw.tools.ide.process.ProcessResult;
import com.devonfw.tools.ide.step.Step;
import com.devonfw.tools.ide.tool.repository.ToolRepository;
import com.devonfw.tools.ide.util.FilenameUtil;
import com.devonfw.tools.ide.version.GenericVersionRange;
import com.devonfw.tools.ide.version.VersionIdentifier;

/**
 * {@link AbstractToolCommandlet} that is installed globally.
 */
public abstract class GlobalToolCommandlet extends AbstractToolCommandlet {

  private static final Logger LOG = LoggerFactory.getLogger(GlobalToolCommandlet.class);

  private static final String MAC_APPLICATIONS_FOLDER_NAME = "Applications";

  private static final Path MAC_SYSTEM_APPLICATIONS_DIR = Path.of("/" + MAC_APPLICATIONS_FOLDER_NAME);

  private static final String SUDO = "sudo";

  /**
   * The constructor.
   *
   * @param context the {@link IdeContext}.
   * @param tool the {@link #getName() tool name}.
   * @param tags the {@link #getTags() tags} classifying the tool. Should be created via {@link Set#of(Object) Set.of} method.
   */
  public GlobalToolCommandlet(IdeContext context, String tool, Set<Tag> tags) {

    super(context, tool, tags);
  }

  /**
   * Performs the installation or uninstallation of the {@link #getName() tool} via a package manager.
   *
   * @param silent {@code true} if called recursively to suppress verbose logging, {@code false} otherwise.
   * @param commandStrings commandStrings The package manager command strings to execute.
   * @param action the {@link NativePackageAction} that is performed - only used for logging.
   * @return {@code true} if installation or uninstallation succeeds with any of the package manager commands, {@code false} otherwise.
   */
  protected boolean runWithPackageManager(boolean silent, NativePackageAction action, String... commandStrings) {

    List<PackageManagerCommand> pmCommands = Arrays.stream(commandStrings).map(PackageManagerCommand::of).toList();
    return runWithPackageManager(silent, pmCommands, action);
  }

  /**
   * Performs the installation or uninstallation of the {@link #getName() tool} via a package manager.
   *
   * @param silent {@code true} if called recursively to suppress verbose logging, {@code false} otherwise.
   * @param pmCommands A list of {@link PackageManagerCommand} to be used for installation or uninstallation.
   * @param action the {@link NativePackageAction} that is performed - only used for logging.
   * @return {@code true} if installation or uninstallation succeeds with any of the package manager commands, {@code false} otherwise.
   */
  protected boolean runWithPackageManager(boolean silent, List<PackageManagerCommand> pmCommands, NativePackageAction action) {

    for (PackageManagerCommand pmCommand : pmCommands) {
      NativePackageManager packageManager = pmCommand.packageManager();
      if (!isPackageManagerAvailable(packageManager)) {
        LOG.debug("{} is not installed", packageManager);
        continue; // Skip to the next package manager command
      }

      if (executePackageManagerCommand(pmCommand, silent, action)) {
        return true; // Success
      }
    }
    return false; // None of the package manager commands were successful
  }

  private void logCommands(List<String> commands, boolean needSudo) {

    IdeLogLevel level = IdeLogLevel.INTERACTION;
    level.log(LOG, "We need to run the following command(s):");
    for (String command : commands) {
      level.log(LOG, command);
    }
    if (needSudo) {
      level.log(LOG, "This will require root permissions!");
    }
  }

  /**
   * Executes the provided package manager command.
   *
   * @param pmCommand The {@link PackageManagerCommand} containing the commands to execute.
   * @param silent {@code true} if called recursively to suppress verbose logging, {@code false} otherwise.
   * @param action the {@link NativePackageAction} tht is performed - only used for logging.
   * @return {@code true} if the package manager commands execute successfully, {@code false} otherwise.
   */
  private boolean executePackageManagerCommand(PackageManagerCommand pmCommand, boolean silent, NativePackageAction action) {

    String bashPath = this.context.findBashRequired().toString();
    logCommands(pmCommand.commands(), pmCommand.packageManager().isNeedSudo());
    for (String command : pmCommand.commands()) {
      ProcessContext pc = this.context.newProcess().errorHandling(ProcessErrorHandling.LOG_WARNING).executable(bashPath)
          .addArgs("-c", command);
      pc.removeEnvVar("npm_config_prefix");
      int exitCode = pc.run();
      if (exitCode != 0) {
        LOG.warn("{} command did not execute successfully", command);
        return false;
      }
    }

    if (!silent) {
      IdeLogLevel.SUCCESS.log(LOG, "Successfully {} {}", action.getAction(), this.tool);
    }
    return true;
  }

  @Override
  protected boolean isExtract() {

    // for global tools we usually download installers and do not want to extract them (e.g. installer.msi file shall
    // not be extracted)
    return false;
  }

  @Override
  protected ToolInstallation doInstall(ToolInstallRequest request) {

    VersionIdentifier resolvedVersion = request.getRequested().getResolvedVersion();
    if (this.context.getSystemInfo().isLinux()) {
      // on Linux global tools are typically installed via the package manager of the OS
      // if a global tool implements getNativePackages() to return at least one NativePackage, then we will install this way.
      List<PackageManagerCommand> commands = getInstallPackageManagerCommands(resolvedVersion);
      if (!commands.isEmpty()) {
        boolean newInstallation = runWithPackageManager(request.isSilent(), commands, NativePackageAction.INSTALL);

        VersionIdentifier installedVersion = getInstalledVersion();
        Path rootDir = getInstallationPath(getConfiguredEdition(), installedVersion);

        return createToolInstallation(rootDir, installedVersion, newInstallation, request.getProcessContext(),
            request.isAdditionalInstallation());
      }
    }

    ToolEdition toolEdition = getToolWithConfiguredEdition();
    Path installationPath = getInstallationPath(toolEdition.edition(), resolvedVersion);
    // if force mode is enabled, go through with the installation even if the tool is already installed
    if ((installationPath != null) && !this.context.isForceMode()) {
      return toolAlreadyInstalled(request);
    }
    String edition = toolEdition.edition();
    ToolRepository toolRepository = this.context.getDefaultToolRepository();
    resolvedVersion = cveCheck(request);
    // download and install the global tool
    FileAccess fileAccess = this.context.getFileAccess();
    Path target = toolRepository.download(this.tool, edition, resolvedVersion, this);
    ProcessContext pc;
    boolean macDmg = isMacDmg(target);
    if (macDmg) {
      installMacDmg(target);
      pc = request.getProcessContext();
      IdeLogLevel.SUCCESS.log(LOG, "Successfully installed {} in version {}", this.tool, resolvedVersion);
    } else {
      Path executable = target;
      Path tmpDir = null;
      boolean extract = isExtract();
      if (extract) {
        tmpDir = fileAccess.createTempDir(getName());
        Path downloadBinaryPath = tmpDir.resolve(target.getFileName());
        fileAccess.extract(target, downloadBinaryPath);
        executable = fileAccess.findFirst(downloadBinaryPath, Files::isExecutable, false);
      }
      pc = this.context.newProcess().errorHandling(ProcessErrorHandling.LOG_WARNING).executable(executable);
      int exitCode = pc.run(ProcessMode.BACKGROUND_SILENT).getExitCode();
      if (tmpDir != null) {
        fileAccess.delete(tmpDir);
      }
      if (exitCode != 0) {
        throw new CliException("Installation process for " + this.tool + " in version " + resolvedVersion + " failed with exit code " + exitCode + "!");
      }
      IdeLogLevel.SUCCESS.log(LOG, "Installation process for {} in version {} has started", this.tool, resolvedVersion);
    }
    Step step = request.getStep();
    if (step != null) {
      step.success(true);
    }
    installationPath = getInstallationPath(toolEdition.edition(), resolvedVersion);
    if (installationPath == null) {
      return new ToolInstallation(null, null, null, resolvedVersion, true, true);
    }
    return createToolInstallation(installationPath, resolvedVersion, true, pc, false);
  }

  void installMacDmg(Path downloadedToolFile) {

    FileAccess fileAccess = this.context.getFileAccess();
    Path tmpDir = fileAccess.createTempDir(getName());
    try {
      fileAccess.extractDmg(downloadedToolFile, tmpDir);
      Path sourceApp = getMacOsHelper().findAppDir(tmpDir);
      if (sourceApp == null) {
        throw new CliException("Failed to install " + this.tool + " from " + downloadedToolFile + " because no MacOS *.app was found.");
      }
      Path targetApp = getMacApplicationsPath().resolve(sourceApp.getFileName().toString());
      List<List<String>> commands = new ArrayList<>();
      if (Files.exists(targetApp, LinkOption.NOFOLLOW_LINKS)) {
        commands.add(List.of("/bin/rm", "-rf", targetApp.toString()));
      }
      commands.add(List.of("/bin/mv", sourceApp.toString(), targetApp.toString()));
      runPrivilegedCommands(commands);
    } finally {
      fileAccess.delete(tmpDir);
    }
  }

  private void runPrivilegedCommands(List<List<String>> commands) {

    logCommands(commands.stream().map(this::toSudoCommandLine).toList(), true);
    for (List<String> command : commands) {
      int exitCode = this.context.newProcess().errorHandling(ProcessErrorHandling.LOG_WARNING).executable(SUDO).addArgs(command).run();
      if (exitCode != 0) {
        throw new CliException("Privileged command failed with exit code " + exitCode + ": " + toSudoCommandLine(command));
      }
    }
  }

  private String toSudoCommandLine(List<String> command) {

    return SUDO + " " + String.join(" ", command);
  }

  private boolean isMacDmg(Path file) {

    if (!this.context.getSystemInfo().isMac()) {
      return false;
    }
    String extension = FilenameUtil.getExtension(file.toString());
    return "dmg".equals(extension);
  }

  /**
   * @return the macOS applications folder where global {@code .dmg} tools are installed.
   */
  protected Path getMacApplicationsPath() {

    return MAC_SYSTEM_APPLICATIONS_DIR;
  }

  @Override
  protected VersionIdentifier resolveVersionForInstall(String edition, GenericVersionRange version) {

    if (this.context.getSystemInfo().isLinux() && !getNativePackages().isEmpty()) {
      if (version instanceof VersionIdentifier versionIdentifier && !versionIdentifier.isPattern()) {
        return versionIdentifier;
      }

      return null;
    }

    return super.resolveVersionForInstall(edition, version);
  }

  /**
   * @return the {@link List} of {@link NativePackage}s this tool consists of on Linux - one per supported {@link NativePackageManager}. Override this method
   *     instead of {@link #getInstallPackageManagerCommands} so that the commands for installation and uninstallation can both be derived from this
   *     declaration. If empty, no package manager installation will be triggered on Linux.
   */
  protected List<NativePackage> getNativePackages() {
    return List.of();
  }

  /**
   * @return the {@link List} of {@link PackageManagerCommand}s to use on Linux to install this tool. If empty, no package manager installation will be
   *     triggered on Linux.
   */
  protected List<PackageManagerCommand> getInstallPackageManagerCommands(VersionIdentifier resolvedVersion) {
    String version = (resolvedVersion == null) ? null : resolvedVersion.toString();
    return getNativePackages().stream().map(nativePackage -> nativePackage.install(version)).toList();
  }

  /**
   * @return the {@link List} of {@link PackageManagerCommand}s to use on Linux to uninstall this tool. If empty, no package manager uninstallation will be
   *     triggered on Linux.
   */
  protected List<PackageManagerCommand> getUninstallPackageManagerCommands() {
    return getNativePackages().stream().map(NativePackage::uninstall).toList();
  }

  /**
   * @param packageManager the {@link NativePackageManager} to check.
   * @return {@code true} if the given {@link NativePackageManager} is available on the current system, {@code false} otherwise.
   */
  protected boolean isPackageManagerAvailable(NativePackageManager packageManager) {
    Path binary = Path.of(packageManager.getBinaryName());
    Path binaryPath = this.context.getPath().findBinary(binary);
    return (binaryPath != binary) && Files.exists(binaryPath);
  }

  /**
   * @param nativePackage the {@link NativePackage} to query.
   * @return the raw version reported by the {@link NativePackageManager} or {@code null} if the package is not installed.
   */
  protected String queryNativePackageVersion(NativePackage nativePackage) {
    List<String> command = nativePackage.getVersionQueryCommand();
    String[] args = command.subList(1, command.size()).toArray(String[]::new);
    ProcessResult result = this.context.newProcess().errorHandling(ProcessErrorHandling.NONE).executable(command.getFirst()).addArgs(args)
        .run(ProcessMode.DEFAULT_CAPTURE);
    if (!result.isSuccessful()) {
      return null;
    }
    return nativePackage.getPackageManager().parseVersionQueryOutput(result.getSingleOutput(IdeLogLevel.DEBUG));
  }

  /**
   * @return the {@link VersionIdentifier} of this tool as reported by the OS native package manager it was installed with or {@code null} if this tool is not
   *     installed via any of its {@link #getNativePackages() native packages}.
   */
  protected VersionIdentifier getNativePackageVersion() {
    return getNativePackageVersion(getNativePackages());
  }

  /**
   * @param nativePackages the {@link NativePackage}s to query, e.g. the ones of an edition that is not the configured one.
   * @return the {@link VersionIdentifier} of the first of the given {@link NativePackage}s that is installed via its {@link NativePackageManager} or
   *     {@code null} if none of them is installed.
   */
  protected VersionIdentifier getNativePackageVersion(List<NativePackage> nativePackages) {
    for (NativePackage nativePackage : nativePackages) {
      if (!isPackageManagerAvailable(nativePackage.getPackageManager())) {
        continue;
      }
      String version = queryNativePackageVersion(nativePackage);
      if ((version != null) && !version.isBlank()) {
        return VersionIdentifier.ofRequired(version.trim(), getVersionParseMode());
      }
    }
    return null;
  }

  /**
   * @return the names of the editions this {@link #getName() tool} is known to have, in the order in which they are probed to resolve the installed edition and
   *     version. The default returns a single entry with the tool name. Override for tools with multiple editions (e.g. Docker with {@code docker} and
   *     {@code rancher}). The returned editions should match the keys of {@link #getWindowsRegistryAppNames()} so that the same editions are used on all
   *     operating systems.
   */
  protected List<String> getEditionNames() {

    return List.of(this.tool);
  }

  /**
   * Resolves the installed version of the given {@link #getEditionNames() edition} on the current operating system. On Linux and macOS this is the hook that
   * {@link #computeInstalledEditionAndVersion()} uses to determine the edition and version (Windows reads the version from the registry via
   * {@link #getWindowsRegistryAppNames()} instead).
   *
   * @param edition the edition to resolve the installed version of.
   * @return the {@link VersionIdentifier} of the installed {@code edition} as reported by the OS-specific source (native package manager on Linux, app bundle
   *     on macOS) or {@code null} if that edition is not installed. The default resolves the version of this tool's single edition via its
   *     {@link #getNativePackages() native packages}. Override for tools with multiple editions that resolve each edition differently.
   */
  protected VersionIdentifier getInstalledVersionForEdition(String edition) {

    return getNativePackageVersion();
  }

  /**
   * @return the app name to look for in the Windows registry
   */
  public String getWindowsRegistryAppName() {

    return this.tool;
  }

  /**
   * @return a {@link Map} that maps edition names to the app name to look for in the Windows registry. Default returns a single entry with
   *     {@code tool -> tool}. Override for tools with multiple editions on Windows.
   */
  public Map<String, String> getWindowsRegistryAppNames() {

    return Map.of(this.tool, getWindowsRegistryAppName());
  }

  private String getInstalledWindowsRegistryAppName() {

    String installedEdition = getInstalledEdition();
    String appName = (installedEdition == null) ? null : getWindowsRegistryAppNames().get(installedEdition);
    return (appName == null) ? getWindowsRegistryAppName() : appName;
  }

  @Override
  protected EditionAndVersion computeInstalledEditionAndVersion() {

    // resolve edition and version together: probe each known edition in order and report the first one that is actually
    // installed. The edition comes from the editions list (not a placeholder) and only the version source differs per OS:
    // Windows reads the version from the registry (keyed by edition in getWindowsRegistryAppNames()), Linux and macOS
    // resolve it via getInstalledVersionForEdition(edition).
    boolean isWindows = this.context.getSystemInfo().isWindows();
    for (String edition : getEditionNames()) {
      VersionIdentifier version;
      if (isWindows) {
        String appName = getWindowsRegistryAppNames().get(edition);
        assert appName != null : "getEditionNames() and getWindowsRegistryAppNames() must stay consistent: edition "
            + edition + " has no Windows registry app name";
        if (appName == null) {
          LOG.warn("Skipping edition {} on Windows: no Windows registry app name declared in getWindowsRegistryAppNames().", edition);
          continue;
        }
        WindowsAppInstallation installation = WindowsHelper.get(this.context).getAppInstallationFromRegistry(appName);
        version = (installation != null) ? VersionIdentifier.ofRequired(installation.version(), getVersionParseMode()) : null;
      } else {
        // on Linux global tools are typically installed via the package manager of the OS; on macOS the edition is
        // resolved from the app bundle. In both cases getInstalledVersionForEdition() provides the version.
        version = getInstalledVersionForEdition(edition);
      }
      if (version != null) {
        return new EditionAndVersion(edition, version);
      }
    }
    return null;
  }

  @Override
  protected Path getInstallationPath(String edition, VersionIdentifier resolvedVersion) {

    Path toolBinary = Path.of(getBinaryName());
    Path binaryPath = this.context.getPath().findBinary(toolBinary);
    if ((binaryPath == toolBinary) || !Files.exists(binaryPath)) {
      if (this.context.getSystemInfo().isMac()) {
        return getMacApplicationInstallationPath();
      }
      return null;
    }
    Path binPath = binaryPath.getParent();
    if (binPath == null) {
      return null;
    }
    return this.context.getFileAccess().getBinParentPath(binPath);
  }

  private Path getMacApplicationInstallationPath() {

    Path appPath = findMacApplicationBundle();
    if (appPath == null) {
      return null;
    }
    String binaryName = getBinaryName();
    Path linkDir = getMacOsHelper().findLinkDir(appPath, binaryName);
    if (Files.isExecutable(linkDir.resolve(binaryName))) {
      this.context.getPath().setPath(getName(), linkDir);
    }
    return appPath;
  }

  @Override
  public void uninstall() {
    if (this.context.getSystemInfo().isWindows()) {
      WindowsHelper.get(this.context).uninstallApplication(getInstalledWindowsRegistryAppName());
    } else if (this.context.getSystemInfo().isLinux() && !getNativePackages().isEmpty()) {
      runWithPackageManager(false, getUninstallPackageManagerCommands(), NativePackageAction.UNINSTALL);
    } else if (this.context.getSystemInfo().isMac()) {
      uninstallMac();
    } else {
      LOG.error("Couldn't uninstall {} on this OS. Please uninstall manually.", this.getName());
    }
  }

  /**
   * Uninstalls this tool on macOS. Unlike Linux, macOS has no single standardized package manager, so we try the best-effort options in order and finally fall
   * back to giving the user actionable guidance if nothing could be done automatically.
   */
  private void uninstallMac() {
    if (runWithPackageManager(false, getUninstallPackageManagerCommands(), NativePackageAction.UNINSTALL)) {
      return;
    }
    Path appBundle = findMacApplicationBundle();
    if ((appBundle != null) && deleteMacApplicationBundle(appBundle)) {
      IdeLogLevel.SUCCESS.log(LOG, "Successfully uninstalled {} by removing {}", this.tool, appBundle);
      return;
    }
    String brewHint = "";
    if (isPackageManagerAvailable(NativePackageManager.BREW_CASK)) {
      brewHint = " or via Homebrew (e.g. 'brew uninstall " + this.tool + "' or 'brew uninstall --cask " + this.tool + "')";
    }
    LOG.error("Couldn't automatically uninstall {} on macOS. Please uninstall it manually, e.g. by moving it from the Applications folder to the Trash{}.",
        this.getName(), brewHint);
  }

  /**
   * @param appBundle the *.app bundle to delete.
   * @return {@code true} if {@code appBundle} was successfully deleted, {@code false} if deletion failed - e.g. because since macOS Monterey the Applications
   *     folder is protected and a regular process may not be allowed to delete from it. Callers must not assume this always succeeds and should fall back to
   *     manual-uninstall guidance if it returns {@code false} rather than letting the exception propagate.
   */
  private boolean deleteMacApplicationBundle(Path appBundle) {
    try {
      this.context.getFileAccess().delete(appBundle);
      return true;
    } catch (IllegalStateException e) {
      LOG.warn("Could not automatically remove {}: {}", appBundle, e.getMessage(), e);
      return false;
    }
  }

  /**
   * @return the {@link Path} to the *.app bundle of this tool as found in one of the well-known macOS application folders, or {@code null} if
   *     {@link #getMacApplicationName(String) unknown} or not found there. The {@link #getMacUserApplicationsPath() Applications folder of the user} is
   *     preferred since IDEasy installs there.
   */
  protected Path findMacApplicationBundle() {
    return findMacApplicationBundle(getInstalledEdition());
  }

  /**
   * @param edition the edition of this tool whose application bundle to find or {@code null} if unknown. Use this variant instead of
   *     {@link #findMacApplicationBundle()} when computing the {@link #getInstalledEdition() installed edition} to avoid infinite recursion.
   * @return the {@link Path} to the *.app bundle of the given edition or {@code null} if {@link #getMacApplicationName(String) unknown} or not found.
   */
  protected Path findMacApplicationBundle(String edition) {
    String appName = getMacApplicationName(edition);
    if (appName == null) {
      return null;
    }
    String bundleFileName = appName + ".app";
    List<Path> applicationsDirs = List.of(getMacUserApplicationsPath(), getMacApplicationsPath());
    for (Path applicationsDir : applicationsDirs) {
      Path candidate = applicationsDir.resolve(bundleFileName);
      if (Files.isDirectory(candidate)) {
        return candidate;
      }
    }
    return null;
  }

  /**
   * @return the {@link Path} to the Applications folder in the home directory of the user (writable without admin permissions).
   */
  protected Path getMacUserApplicationsPath() {
    return this.context.getUserHome().resolve(MAC_APPLICATIONS_FOLDER_NAME);
  }

  /**
   * @return the name (without the ".app" suffix) of this tool's application bundle as it appears in the macOS Applications folder, or {@code null} if unknown
   *     so that {@link #uninstall() uninstall} cannot try to automatically remove it and instead gives the user manual guidance. Override this in subclasses
   *     that know their application bundle name (which may differ from {@link #getName() the tool name}, e.g. "Docker" for the tool "docker").
   */
  public String getMacApplicationName() {
    return null;
  }

  /**
   * @param edition the {@link #getInstalledEdition() installed edition} or {@code null} if unknown.
   * @return the name (without the ".app" suffix) of the application bundle of the given edition. By default this is {@link #getMacApplicationName()}. Override
   *     for tools with multiple editions that use different application bundles on macOS.
   */
  public String getMacApplicationName(String edition) {
    return getMacApplicationName();
  }
}
