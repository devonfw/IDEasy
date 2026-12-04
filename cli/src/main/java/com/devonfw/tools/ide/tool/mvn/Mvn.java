package com.devonfw.tools.ide.tool.mvn;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.git.GitContext;
import com.devonfw.tools.ide.io.FileAccess;
import com.devonfw.tools.ide.process.ProcessContext;
import com.devonfw.tools.ide.process.ProcessErrorHandling;
import com.devonfw.tools.ide.process.ProcessMode;
import com.devonfw.tools.ide.process.ProcessResult;
import com.devonfw.tools.ide.step.Step;
import com.devonfw.tools.ide.tool.AbstractToolCommandlet;
import com.devonfw.tools.ide.tool.BuildTool;
import com.devonfw.tools.ide.tool.BuildToolHelper;
import com.devonfw.tools.ide.tool.ToolInstallRequest;
import com.devonfw.tools.ide.variable.IdeVariables;
import com.devonfw.tools.ide.variable.VariableSyntax;
import com.devonfw.tools.ide.version.VersionIdentifier;


/**
 * {@link AbstractToolCommandlet} for <a href="https://maven.apache.org/">maven</a>.
 */
public class Mvn extends MavenCommandlet implements BuildTool {

  private static final Logger LOG = LoggerFactory.getLogger(Mvn.class);

  /** The maven property (in {@code .mvn/maven.config}) that holds the ci-friendly project version. */
  private static final String REVISION_FLAG = "-Drevision=";

  /** The default value of the {@code MVN_RELEASE_OPTS} variable used to build and deploy a release. */
  private static final String DEFAULT_RELEASE_OPTS = "clean deploy -Dchangelist= -Pdeploy";

  /** The name of the mvn folder. */
  public static final String MVN_CONFIG_FOLDER = "mvn";

  /** The name of the m2 repository. */
  public static final String MVN_CONFIG_LEGACY_FOLDER = ".m2";

  /** The name of the settings-security.xml */
  public static final String SETTINGS_SECURITY_FILE = "settings-security.xml";

  /** The mvn wrapper file name. */
  public static final String MVN_WRAPPER_FILENAME = "mvnw";

  /** The pom.xml file name. */
  public static final String POM_XML = "pom.xml";

  /** The name of the file settings.xml. */
  public static final String SETTINGS_FILE = "settings.xml";

  private static final String DOCUMENTATION_PAGE_CONF = "https://github.com/devonfw/IDEasy/blob/main/documentation/conf.adoc";

  private static final String ERROR_SETTINGS_FILE_MESSAGE =
      "Failed to create settings file at: {}. For further details see:\n" + DOCUMENTATION_PAGE_CONF;

  private static final String ERROR_SETTINGS_SECURITY_FILE_MESSAGE =
      "Failed to create settings security file at: {}. For further details see:\n" + DOCUMENTATION_PAGE_CONF;

  private static final VariableSyntax VARIABLE_SYNTAX = VariableSyntax.SQUARE;

  /**
   * The constructor.
   *
   * @param context the {@link IdeContext}.
   */
  public Mvn(IdeContext context) {

    super(context, "mvn");
  }


  @Override
  protected void configureToolBinary(ProcessContext pc, ProcessMode processMode) {
    Path mvn = Path.of(getBinaryName());
    Path wrapper = BuildToolHelper.findWrapper(this, this.context.getCwd(), MVN_WRAPPER_FILENAME);
    pc.executable(Objects.requireNonNullElse(wrapper, mvn));
  }

  @Override
  protected void postInstallOnNewInstallation(ToolInstallRequest request) {

    super.postInstallOnNewInstallation(request);
    // locate templates...
    Path templatesConfMvnFolder = getMavenTemplatesFolder();
    if (templatesConfMvnFolder == null) {
      return;
    }
    // locate real config...
    boolean legacy = templatesConfMvnFolder.getFileName().toString().equals(MVN_CONFIG_LEGACY_FOLDER);
    Path mvnConfigPath = getMavenConfFolder(legacy);

    Path settingsSecurityFile = mvnConfigPath.resolve(SETTINGS_SECURITY_FILE);
    createSettingsSecurityFile(settingsSecurityFile);

    Path settingsFile = mvnConfigPath.resolve(SETTINGS_FILE);
    createSettingsFile(settingsFile, templatesConfMvnFolder.resolve(SETTINGS_FILE), settingsSecurityFile);
  }

  private void createSettingsSecurityFile(Path settingsSecurityFile) {

    if (Files.exists(settingsSecurityFile)) {
      return; // file already exists, nothing to do...
    }
    Step step = this.context.newStep("Create mvn settings security file at " + settingsSecurityFile);
    step.run(() -> doCreateSettingsSecurityFileStep(settingsSecurityFile, step));
  }

  private void doCreateSettingsSecurityFileStep(Path settingsSecurityFile, Step step) {

    SecureRandom secureRandom = new SecureRandom();
    byte[] randomBytes = new byte[20];

    secureRandom.nextBytes(randomBytes);
    String base64String = Base64.getEncoder().encodeToString(randomBytes);

    String encryptedMasterPassword = retrievePassword("--encrypt-master-password", base64String);

    String settingsSecurityXml =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" + "<settingsSecurity>\n" + "  <master>" + encryptedMasterPassword + "</master>\n"
            + "</settingsSecurity>";
    try {
      this.context.getFileAccess().writeFileContent(settingsSecurityXml, settingsSecurityFile, true);
    } catch (Exception e) {
      step.error(e, ERROR_SETTINGS_SECURITY_FILE_MESSAGE, settingsSecurityFile);
    }
  }

  private void createSettingsFile(Path settingsFile, Path settingsTemplateFile, Path settingsSecurityFile) {

    if (Files.exists(settingsFile)) {
      return;
    }
    if (!Files.exists(settingsTemplateFile)) {
      LOG.warn("Missing maven settings template at {}. ", settingsTemplateFile);
      return;
    }
    Step step = this.context.newStep("Create mvn settings file at " + settingsFile);
    step.run(() -> doCreateSettingsFile(settingsFile, settingsTemplateFile, settingsSecurityFile, step));
  }

  private void doCreateSettingsFile(Path settingsFile, Path settingsTemplateFile, Path settingsSecurityFile, Step step) {

    try {
      FileAccess fileAccess = this.context.getFileAccess();
      String content = fileAccess.readFileContent(settingsTemplateFile);
      GitContext gitContext = this.context.getGitContext();
      String gitSettingsUrl = gitContext.retrieveGitUrl(this.context.getSettingsPath());
      if (gitSettingsUrl == null) {
        LOG.warn("Failed to determine git remote URL for settings folder.");
      } else if (!gitSettingsUrl.equals(GitContext.DEFAULT_SETTINGS_GIT_URL) && Files.exists(settingsSecurityFile)) {
        Set<String> variables = findVariables(content);
        for (String variable : variables) {
          String secret = getEncryptedPassword(variable);
          content = content.replace(VARIABLE_SYNTAX.create(variable), secret);
        }
      }
      fileAccess.writeFileContent(content, settingsFile, true);
      step.success();
    } catch (Exception e) {
      step.error(e, ERROR_SETTINGS_FILE_MESSAGE, settingsFile);
    }
  }

  private String getEncryptedPassword(String variable) {

    String input = this.context.askForInput("Please enter secret value for variable " + variable + ":");
    String encryptedPassword = retrievePassword("--encrypt-password", input);
    LOG.info("Encrypted as {}", encryptedPassword);

    return encryptedPassword;
  }

  /**
   * Encrypts the given secret with maven. Installs maven and creates the {@link #SETTINGS_SECURITY_FILE} with the master password if not yet present.
   *
   * @param secret the plain text secret (e.g. a password) to encrypt.
   * @return the encrypted secret that can be used e.g. in the {@link #SETTINGS_FILE}.
   */
  public String encryptPassword(String secret) {

    install();
    createSettingsSecurityFile(getMavenConfFolder(false).resolve(SETTINGS_SECURITY_FILE));
    return retrievePassword("--encrypt-password", secret);
  }

  private String retrievePassword(String option, String input) {

    ProcessResult result;
    if (option.equals("--encrypt-master-password")) {
      result = runTool(this.context.newProcess(), ProcessMode.DEFAULT_CAPTURE, List.of(option, input));
    } else {
      result = runTool(this.context.newProcess(), ProcessMode.DEFAULT_CAPTURE, List.of(option, input,
          getSettingsSecurityProperty()));
    }
    return result.getSingleOutput(null);
  }

  private Set<String> findVariables(String content) {

    Set<String> variables = new LinkedHashSet<>();
    Matcher matcher = VARIABLE_SYNTAX.getPattern().matcher(content);
    while (matcher.find()) {
      String variableName = VARIABLE_SYNTAX.getVariable(matcher);
      variables.add(variableName);
    }
    return variables;
  }

  @Override
  public String getToolHelpArguments() {

    return "-h";
  }

  /**
   * @return the {@link Path} to the folder with the maven configuration templates.
   */
  public Path getMavenTemplatesFolder() {

    Path templatesFolder = this.context.getSettingsTemplatePath();
    if (templatesFolder == null) {
      return null;
    }
    Path templatesConfFolder = templatesFolder.resolve(IdeContext.FOLDER_CONF);
    Path templatesConfMvnFolder = templatesConfFolder.resolve(MVN_CONFIG_FOLDER);
    if (!Files.isDirectory(templatesConfMvnFolder)) {
      Path templatesConfMvnLegacyFolder = templatesConfFolder.resolve(MVN_CONFIG_LEGACY_FOLDER);
      if (!Files.isDirectory(templatesConfMvnLegacyFolder)) {
        LOG.warn("No maven templates found neither in {} nor in {} - configuration broken", templatesConfMvnFolder,
            templatesConfMvnLegacyFolder);
        return null;
      }
      templatesConfMvnFolder = templatesConfMvnLegacyFolder;
    }
    return templatesConfMvnFolder;
  }

  /**
   * @param legacy - {@code true} to enforce legacy fallback creation, {@code false} otherwise.
   * @return the {@link Path} to the maven configuration folder (where "settings.xml" can be found).
   */
  public Path getMavenConfFolder(boolean legacy) {

    Path mvnConfigFolder = resolveMavenConfFolder(legacy);
    this.context.getFileAccess().mkdirs(mvnConfigFolder);
    return mvnConfigFolder;
  }

  /**
   * Helper method to resolve maven config folder without creating directories.
   *
   * @param legacy - {@code true} to prefer devonfw-ide legacy folder when neither exists, {@code false} to prefer new folder.
   * @return the {@link Path} to the maven configuration folder that should be used.
   */
  private Path resolveMavenConfFolder(boolean legacy) {
    Path confPath = this.context.getConfPath();
    Path mvnConfigFolder = confPath.resolve(MVN_CONFIG_FOLDER);
    if (!Files.isDirectory(mvnConfigFolder)) {
      Path mvnConfigLegacyFolder = confPath.resolve(Mvn.MVN_CONFIG_LEGACY_FOLDER);
      if (Files.isDirectory(mvnConfigLegacyFolder)) {
        mvnConfigFolder = mvnConfigLegacyFolder;
      } else {
        if (legacy) {
          mvnConfigFolder = mvnConfigLegacyFolder;
        }
        // Note: directories are created by the caller if needed
      }
    }
    return mvnConfigFolder;
  }

  /**
   * @return the {@link Path} pointing to the maven configuration directory (where "settings.xml" or "settings-security.xml" are located).
   *     The resolution is layout-based and not gated on the folder already existing, so it returns {@code conf/mvn} (or an existing legacy
   *     {@code conf/.m2}) by project layout (which may not exist yet) or {@code USER_HOME/.m2} outside of an IDEasy project.
   */
  public Path getMavenConfigurationFolder() {

    Path confPath = this.context.getConfPath();
    // fallback to USER_HOME/.m2 folder if called outside an IDEasy project (i.e. without an IDE_HOME)
    if (confPath == null) {
      return this.context.getUserHome().resolve(MVN_CONFIG_LEGACY_FOLDER);
    }
    // resolve by layout (independent of whether the folder already exists, "legacy" = false prefers the new "conf/mvn" folder) so that M2_REPO is consistent
    // from the very start of an "ide create" / "ide update" run, before the maven tool installation populates the configuration folder
    return resolveMavenConfFolder(false);
  }

  /**
   * @return the maven arguments (MVN_ARGS).
   */
  public String getMavenArgs() {
    Path mavenConfFolder = getMavenConfFolder(false);
    Path mvnSettingsFile = mavenConfFolder.resolve(Mvn.SETTINGS_FILE);
    Path settingsSecurityFile = mavenConfFolder.resolve(SETTINGS_SECURITY_FILE);
    boolean settingsFileExists = Files.exists(mvnSettingsFile);
    boolean securityFileExists = Files.exists(settingsSecurityFile);
    if (!settingsFileExists && !securityFileExists) {
      return ""; // this clears the MAVEN_ARGS
    }
    StringBuilder sb = new StringBuilder();
    if (settingsFileExists) {
      sb.append("-s ");
      sb.append(mvnSettingsFile);
    }
    if (securityFileExists) {
      if (!sb.isEmpty()) {
        sb.append(" ");
      }
      sb.append(getSettingsSecurityProperty());
    }
    return sb.toString();
  }

  private String getSettingsSecurityProperty() {
    return "-Dsettings.security=" + this.getMavenConfigurationFolder().resolve(SETTINGS_SECURITY_FILE).toString().replace("\\", "\\\\");
  }

  /**
   * @return the {@link Path} to the local maven repository.
   */
  public Path getLocalRepository() {
    return IdeVariables.M2_REPO.get(this.context);
  }

  /**
   * @param artifact the {@link MvnArtifact}.
   */
  public void downloadArtifact(MvnArtifact artifact) {

    this.context.newStep("Download artifact " + artifact).run(() -> {
      runTool(List.of("dependency:get", "-Dartifact=" + artifact.getKey()));
    });
  }

  /**
   * @param artifact the {@link MvnArtifact}.
   * @return the {@link Path} to the {@link MvnArtifact} that was downloaded if not already present.
   */
  public Path getOrDownloadArtifact(MvnArtifact artifact) {

    Path artifactPath = getLocalRepository().resolve(artifact.getPath());
    if (!Files.exists(artifactPath)) {
      downloadArtifact(artifact);
      assert (Files.exists(artifactPath));
    }
    return artifactPath;
  }

  @Override
  public Path findBuildDescriptor(Path directory) {

    Path buildDescriptor = directory.resolve(POM_XML);
    if (Files.exists(buildDescriptor)) {
      return buildDescriptor;
    }
    return null;
  }

  @Override
  public VersionIdentifier getProjectVersion(Path projectPath) {

    Path mavenConfig = getMavenConfig(projectPath);
    String content = this.context.getFileAccess().readFileContent(mavenConfig);
    for (String token : content.split("\\s+")) {
      if (token.startsWith(REVISION_FLAG)) {
        return VersionIdentifier.ofRequired(token.substring(REVISION_FLAG.length()));
      }
    }
    throw new CliException("Could not find '" + REVISION_FLAG + "' in " + mavenConfig);
  }

  @Override
  public void setProjectVersion(Path projectPath, VersionIdentifier version) {

    Path mavenConfig = getMavenConfig(projectPath);
    String content = this.context.getFileAccess().readFileContent(mavenConfig);
    if (!content.contains(REVISION_FLAG)) {
      throw new CliException("Could not find '" + REVISION_FLAG + "' in " + mavenConfig);
    }
    content = content.replaceAll(REVISION_FLAG + "\\S+", REVISION_FLAG + version);
    this.context.getFileAccess().writeFileContent(content, mavenConfig);
  }

  @Override
  public ProcessResult buildAndDeploy(List<String> additionalArgs) {

    String options = this.context.getVariables().get("MVN_RELEASE_OPTS");
    if ((options == null) || options.isBlank()) {
      options = DEFAULT_RELEASE_OPTS;
    }
    List<String> args = new ArrayList<>(List.of(options.split("\\s+")));
    args.addAll(additionalArgs);
    return runTool(ProcessMode.DEFAULT, null, ProcessErrorHandling.NONE, args);
  }

  private Path getMavenConfig(Path projectPath) {

    Path mavenConfig = projectPath.resolve(".mvn").resolve("maven.config");
    if (!Files.exists(mavenConfig)) {
      throw new CliException("Could not find the maven configuration at " + mavenConfig);
    }
    return mavenConfig;
  }
}
