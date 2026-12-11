package com.devonfw.tools.ide.url.updater;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.context.IdeContextConsole;
import com.devonfw.tools.ide.url.model.folder.UrlRepository;
import com.devonfw.tools.ide.url.model.folder.UrlVersion;
import com.devonfw.tools.ide.url.model.report.UrlFinalReport;
import com.devonfw.tools.ide.url.tool.agy.AgyUrlUpdater;
import com.devonfw.tools.ide.url.tool.androidstudio.AndroidStudioUrlUpdater;
import com.devonfw.tools.ide.url.tool.aws.AwsUrlUpdater;
import com.devonfw.tools.ide.url.tool.az.AzureUrlUpdater;
import com.devonfw.tools.ide.url.tool.claude.ClaudeUrlUpdater;
import com.devonfw.tools.ide.url.tool.codex.CodexUrlUpdater;
import com.devonfw.tools.ide.url.tool.copilot.CopilotUrlUpdater;
import com.devonfw.tools.ide.url.tool.corepack.CorepackUrlUpdater;
import com.devonfw.tools.ide.url.tool.dart.DartUrlUpdater;
import com.devonfw.tools.ide.url.tool.docker.DockerDesktopUrlUpdater;
import com.devonfw.tools.ide.url.tool.docker.DockerRancherDesktopUrlUpdater;
import com.devonfw.tools.ide.url.tool.dotnet.DotNetUrlUpdater;
import com.devonfw.tools.ide.url.tool.eclipse.EclipseCppUrlUpdater;
import com.devonfw.tools.ide.url.tool.eclipse.EclipseJavaUrlUpdater;
import com.devonfw.tools.ide.url.tool.eclipse.EclipseJeeUrlUpdater;
import com.devonfw.tools.ide.url.tool.flutter.FlutterUrlUpdater;
import com.devonfw.tools.ide.url.tool.gcloganalyzer.GcLogAnalyzerUrlUpdater;
import com.devonfw.tools.ide.url.tool.gcloud.GCloudUrlUpdater;
import com.devonfw.tools.ide.url.tool.gcviewer.GcViewerUrlUpdater;
import com.devonfw.tools.ide.url.tool.gh.GhUrlUpdater;
import com.devonfw.tools.ide.url.tool.git.GitUrlUpdater;
import com.devonfw.tools.ide.url.tool.go.GoUrlUpdater;
import com.devonfw.tools.ide.url.tool.graalvm.GraalVmCommunityUpdater;
import com.devonfw.tools.ide.url.tool.graalvm.GraalVmOracleUrlUpdater;
import com.devonfw.tools.ide.url.tool.gradle.GradleUrlUpdater;
import com.devonfw.tools.ide.url.tool.helidon.HelidonUrlUpdater;
import com.devonfw.tools.ide.url.tool.helm.HelmUrlUpdater;
import com.devonfw.tools.ide.url.tool.inso.InsoUrlUpdater;
import com.devonfw.tools.ide.url.tool.intellij.IntellijUrlUpdater;
import com.devonfw.tools.ide.url.tool.jasypt.JasyptUrlUpdater;
import com.devonfw.tools.ide.url.tool.java.JavaAzulUrlUpdater;
import com.devonfw.tools.ide.url.tool.java.JavaUrlUpdater;
import com.devonfw.tools.ide.url.tool.jenkins.JenkinsUrlUpdater;
import com.devonfw.tools.ide.url.tool.jmc.JmcUrlUpdater;
import com.devonfw.tools.ide.url.tool.jq.JqUrlUpdater;
import com.devonfw.tools.ide.url.tool.kotlinc.KotlincNativeUrlUpdater;
import com.devonfw.tools.ide.url.tool.kotlinc.KotlincUrlUpdater;
import com.devonfw.tools.ide.url.tool.kubelinter.KubeLinterUrlUpdater;
import com.devonfw.tools.ide.url.tool.lazydocker.LazyDockerUrlUpdater;
import com.devonfw.tools.ide.url.tool.mn.MicronautUrlUpdater;
import com.devonfw.tools.ide.url.tool.mvn.MvnUrlUpdater;
import com.devonfw.tools.ide.url.tool.mvnd.MvndUrlUpdater;
import com.devonfw.tools.ide.url.tool.ng.NgUrlUpdater;
import com.devonfw.tools.ide.url.tool.node.NodeUrlUpdater;
import com.devonfw.tools.ide.url.tool.npm.NpmUrlUpdater;
import com.devonfw.tools.ide.url.tool.obsidian.ObsidianUrlUpdater;
import com.devonfw.tools.ide.url.tool.oc.OcUrlUpdater;
import com.devonfw.tools.ide.url.tool.ollama.OllamaUrlUpdater;
import com.devonfw.tools.ide.url.tool.pandoc.PandocUrlUpdater;
import com.devonfw.tools.ide.url.tool.pgadmin.PgAdminUrlUpdater;
import com.devonfw.tools.ide.url.tool.pip.PipUrlUpdater;
import com.devonfw.tools.ide.url.tool.pnpm.PnpmUrlUpdater;
import com.devonfw.tools.ide.url.tool.pycharm.PycharmUrlUpdater;
import com.devonfw.tools.ide.url.tool.quarkus.QuarkusUrlUpdater;
import com.devonfw.tools.ide.url.tool.ruby.RubyJdxUrlUpdater;
import com.devonfw.tools.ide.url.tool.ruby.RubyUrlUpdater;
import com.devonfw.tools.ide.url.tool.rust.RustUrlUpdater;
import com.devonfw.tools.ide.url.tool.scalacli.ScalaCliUrlUpdater;
import com.devonfw.tools.ide.url.tool.snyk.SnykUrlUpdater;
import com.devonfw.tools.ide.url.tool.soapui.SoapUiUrlUpdater;
import com.devonfw.tools.ide.url.tool.sonar.SonarUrlUpdater;
import com.devonfw.tools.ide.url.tool.squirrelsql.SquirrelSqlUrlUpdater;
import com.devonfw.tools.ide.url.tool.terraform.TerraformUrlUpdater;
import com.devonfw.tools.ide.url.tool.tomcat.TomcatUrlUpdater;
import com.devonfw.tools.ide.url.tool.uv.UvUrlUpdater;
import com.devonfw.tools.ide.url.tool.vscode.VsCodeUrlUpdater;
import com.devonfw.tools.ide.url.tool.vscode.VsCodiumUrlUpdater;
import com.devonfw.tools.ide.url.updater.status.UrlStatusFile;

/**
 * The {@code UpdateManager} class manages the update process for various tools by using a list of {@link AbstractUrlUpdater}s to update the
 * {@link UrlRepository}. Each {@link AbstractUrlUpdater} is responsible for a specific {@link AbstractUrlUpdater#getTool() tool} and typically also edition.
 */
public class UpdateManager extends AbstractProcessorWithTimeout {

  private static final Logger logger = LoggerFactory.getLogger(UpdateManager.class);

  private final UrlRepository urlRepository;

  private final Path statusRepositoryPath;

  private final UrlFinalReport urlFinalReport;

  private final Map<UrlVersion, UrlStatusFile> statusFiles = new HashMap<>();

  private final List<AbstractUrlUpdater> updaters = List.of(
      new AgyUrlUpdater(), new AndroidStudioUrlUpdater(), new AwsUrlUpdater(), new AzureUrlUpdater(), new ClaudeUrlUpdater(), new CodexUrlUpdater(),
      new CopilotUrlUpdater(), new CorepackUrlUpdater(), new DockerDesktopUrlUpdater(), new DotNetUrlUpdater(), new EclipseCppUrlUpdater(),
      new EclipseJeeUrlUpdater(), new EclipseJavaUrlUpdater(), new FlutterUrlUpdater(), new GcLogAnalyzerUrlUpdater(), new GCloudUrlUpdater(),
      new GcViewerUrlUpdater(), new GhUrlUpdater(), new GitUrlUpdater(), new GoUrlUpdater(), new GraalVmCommunityUpdater(), new GraalVmOracleUrlUpdater(),
      new GradleUrlUpdater(), new HelmUrlUpdater(), new InsoUrlUpdater(), new IntellijUrlUpdater(), new JasyptUrlUpdater(), new JavaAzulUrlUpdater(),
      new JavaUrlUpdater(), new JenkinsUrlUpdater(), new JmcUrlUpdater(), new JqUrlUpdater(), new KotlincUrlUpdater(),
      new KubeLinterUrlUpdater(), new KotlincNativeUrlUpdater(), new LazyDockerUrlUpdater(), new MvnUrlUpdater(), new MvndUrlUpdater(),
      new NgUrlUpdater(), new NodeUrlUpdater(), new NpmUrlUpdater(), new ObsidianUrlUpdater(), new OcUrlUpdater(), new OllamaUrlUpdater(),
      new PgAdminUrlUpdater(), new PipUrlUpdater(), new PycharmUrlUpdater(), new QuarkusUrlUpdater(), new RubyUrlUpdater(), new RubyJdxUrlUpdater(),
      new RustUrlUpdater(), new DockerRancherDesktopUrlUpdater(), new SonarUrlUpdater(), new SquirrelSqlUrlUpdater(), new SoapUiUrlUpdater(),
      new TerraformUrlUpdater(), new TomcatUrlUpdater(), new UvUrlUpdater(), new VsCodeUrlUpdater(), new VsCodiumUrlUpdater(),
      new CopilotUrlUpdater(), new CorepackUrlUpdater(), new DartUrlUpdater(), new DockerDesktopUrlUpdater(), new DotNetUrlUpdater(),
      new EclipseCppUrlUpdater(), new EclipseJeeUrlUpdater(), new EclipseJavaUrlUpdater(), new FlutterUrlUpdater(), new GcLogAnalyzerUrlUpdater(),
      new GCloudUrlUpdater(), new GcViewerUrlUpdater(), new GhUrlUpdater(), new GitUrlUpdater(), new GoUrlUpdater(),
      new GraalVmCommunityUpdater(), new GraalVmOracleUrlUpdater(), new GradleUrlUpdater(), new HelidonUrlUpdater(), new HelmUrlUpdater(),
      new InsoUrlUpdater(), new IntellijUrlUpdater(), new JasyptUrlUpdater(), new JavaAzulUrlUpdater(), new JavaUrlUpdater(),
      new JenkinsUrlUpdater(), new JmcUrlUpdater(), new KotlincUrlUpdater(), new KubeLinterUrlUpdater(), new KotlincNativeUrlUpdater(),
      new LazyDockerUrlUpdater(), new MicronautUrlUpdater(),
      new MvnUrlUpdater(), new MvndUrlUpdater(), new NgUrlUpdater(), new NodeUrlUpdater(), new NpmUrlUpdater(),
      new ObsidianUrlUpdater(), new OcUrlUpdater(), new OllamaUrlUpdater(), new PandocUrlUpdater(), new PgAdminUrlUpdater(),
      new PipUrlUpdater(), new PnpmUrlUpdater(),
      new PycharmUrlUpdater(), new QuarkusUrlUpdater(), new RubyUrlUpdater(), new RubyJdxUrlUpdater(), new RustUrlUpdater(),
      new SnykUrlUpdater(), new DockerRancherDesktopUrlUpdater(), new ScalaCliUrlUpdater(), new SonarUrlUpdater(),
      new SquirrelSqlUrlUpdater(), new SoapUiUrlUpdater(), new TerraformUrlUpdater(), new TomcatUrlUpdater(), new UvUrlUpdater(),
      new VsCodeUrlUpdater(), new VsCodiumUrlUpdater()
  );

  /**
   * The constructor.
   *
   * @param pathToRepository the {@link Path} to the {@code ide-urls} repository to update.
   * @param pathToStatusRepository the {@link Path} to the {@code ide-urls-status} repository to update.
   * @param expirationTime for GitHub actions url-update job
   */
  public UpdateManager(Path pathToRepository, Path pathToStatusRepository, UrlFinalReport urlFinalReport, Instant expirationTime) {

    IdeContext context = new IdeContextConsole();
    this.urlRepository = UrlRepository.load(pathToRepository, context);
    this.statusRepositoryPath = pathToStatusRepository;
    this.urlFinalReport = urlFinalReport;
    setExpirationTime(expirationTime);
  }

  /**
   * The constructor.
   *
   * @param pathToRepository the {@link Path} to the {@code ide-urls} repository to update.
   * @param expirationTime for GitHub actions url-update job.
   */
  public UpdateManager(Path pathToRepository, UrlFinalReport urlFinalReport, Instant expirationTime) {

    this(pathToRepository, pathToRepository, urlFinalReport, expirationTime);
  }

  /**
   * @return the {@link List} with all registered {@link AbstractUrlUpdater updaters}.
   */
  public List<AbstractUrlUpdater> getUpdaters() {

    return this.updaters;
  }

  /**
   * Updates {@code ide-urls} for all tools their editions and all found versions.
   */
  public void updateAll() {

    for (AbstractUrlUpdater updater : this.updaters) {
      if (isTimeoutExpired()) {
        break;
      }
      update(updater);
    }
    saveStatusFiles();
  }

  /**
   * Update only a single tool. Mainly used in local development only to test updater only for a tool where changes have been made.
   *
   * @param tool the name of the tool to update.
   */
  public void update(String tool) {

    for (AbstractUrlUpdater updater : this.updaters) {
      if (updater.getTool().equals(tool) || updater.getClass().getSimpleName().equals(tool)) {
        update(updater);
      }
    }
    saveStatusFiles();
  }

  private void update(AbstractUrlUpdater updater) {
    try {
      updater.setExpirationTime(getExpirationTime());
      updater.setUrlFinalReport(this.urlFinalReport);
      updater.setUpdateManager(this);
      String updaterName = updater.getClass().getSimpleName();
      String toolName = updater.getTool();
      logger.debug("Starting {} for tool {}", updaterName, toolName);
      updater.update(this.urlRepository);
      logger.debug("Ended {} for tool {}", updaterName, updater.getTool());
    } catch (Exception e) {
      logger.error("Failed to update {}", updater.getToolWithEdition(), e);
    }
  }

  /**
   * Retrieves a specific {@link AbstractUrlUpdater} based on tool name and edition.
   *
   * @param tool the name of the tool (e.g., "java").
   * @param edition the edition of the tool (e.g., "oracle", "community").
   * @return the matching {@link AbstractUrlUpdater}, or {@code null} if not found.
   */
  public AbstractUrlUpdater retrieveUrlUpdater(String tool, String edition) {

    for (AbstractUrlUpdater updater : updaters) {
      if (updater.getTool().equals(tool) && updater.getEdition().equals(edition)) {
        return updater;
      }
    }
    return null;
  }

  /**
   * Returns the {@link UrlRepository} instance used for storing and updating tool URLs.
   *
   * @return the {@link UrlRepository} instance.
   */
  public UrlRepository getUrlRepository() {

    return this.urlRepository;
  }

  /**
   * @param urlVersion the {@link UrlVersion} to get the {@link UrlStatusFile} for.
   * @param create {@code true} to create the {@link UrlStatusFile} if the {@code status.json} does not exist yet, {@code false} to return {@code null}
   *     instead.
   * @return the cached {@link UrlStatusFile} for the given {@link UrlVersion} or {@code null}.
   */
  public UrlStatusFile getStatusFile(UrlVersion urlVersion, boolean create) {

    UrlStatusFile statusFile = this.statusFiles.get(urlVersion);
    if (statusFile == null) {
      Path statusPath = getStatusJsonPath(urlVersion);
      if (!create && !Files.exists(statusPath)) {
        return null;
      }
      statusFile = new UrlStatusFile(statusPath);
      this.statusFiles.put(urlVersion, statusFile);
    }
    return statusFile;
  }

  private Path getStatusJsonPath(UrlVersion urlVersion) {

    Path urlRepositoryPath = urlVersion.getParent().getParent().getParent().getPath();
    Path statusRoot = (this.statusRepositoryPath != null) ? this.statusRepositoryPath : urlRepositoryPath;
    Path relativeVersionPath = urlRepositoryPath.relativize(urlVersion.getPath());
    return statusRoot.resolve(relativeVersionPath).resolve(UrlStatusFile.STATUS_JSON);
  }

  /**
   * Saves all {@link UrlStatusFile status files} that were touched during this run (only those that were modified are actually written).
   */
  public void saveStatusFiles() {

    for (UrlStatusFile statusFile : this.statusFiles.values()) {
      statusFile.save();
    }
  }

}
