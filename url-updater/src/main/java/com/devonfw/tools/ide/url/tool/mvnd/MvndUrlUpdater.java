package com.devonfw.tools.ide.url.tool.mvnd;

import com.devonfw.tools.ide.url.model.folder.UrlVersion;
import com.devonfw.tools.ide.url.updater.GithubUrlReleaseUpdater;
import com.devonfw.tools.ide.version.VersionIdentifier;

/**
 * {@link GithubUrlReleaseUpdater} for Maven Daemon (mvnd). Supports both stable releases (1.x) and pre-releases (2.x) to allow users to experiment with the
 * latest versions.
 */
public class MvndUrlUpdater extends GithubUrlReleaseUpdater {

  private static final String DOWNLOAD_BASE_URL = "https://dlcdn.apache.org/maven/mvnd/";

  private static final VersionIdentifier MIN_MVND_VID = VersionIdentifier.ofRequired("1.0.2");

  /**
   * The Constructor.
   */
  public MvndUrlUpdater() {
    super(DOWNLOAD_BASE_URL);
  }

  /**
   * Package-private constructor used for testing {@link MvndUrlUpdater}.
   *
   * @param downloadBaseUrl mock url used as download base
   * @param versionBaseUrl mock url used as version base.
   */
  MvndUrlUpdater(String downloadBaseUrl, String versionBaseUrl) {
    super(downloadBaseUrl, versionBaseUrl);
  }

  @Override
  public String getTool() {

    return "mvnd";
  }

  @Override
  protected String getGithubOrganization() {

    return "apache";
  }

  @Override
  protected String getGithubRepository() {

    return "maven-mvnd";
  }

  @Override
  protected boolean isAcceptPreVersion() {

    return true;
  }

  @Override
  protected boolean acceptGithubPreReleases() {

    return true;
  }

  @Override
  public String mapVersion(String version) {

    String mappedVersion = super.mapVersion(version);
    if (mappedVersion != null) {
      // Require minimum version (1.0.2)
      VersionIdentifier vid = VersionIdentifier.ofRequired(mappedVersion);
      if (vid.isGreaterOrEqual(MIN_MVND_VID)) {
        return mappedVersion;
      }
    }
    return null;
  }

  @Override
  protected void addVersion(UrlVersion urlVersion) {
    // Support both regular releases and pre-releases (e.g., 2.x versions)
    // This allows users to test the latest versions before they become stable
    String baseUrl = getDownloadBaseUrl() + "${version}/maven-mvnd-${version}-";

    // Windows
    doAddVersion(urlVersion, baseUrl + "windows-amd64.zip", WINDOWS, X64);

    // macOS
    doAddVersion(urlVersion, baseUrl + "darwin-amd64.zip", MAC, X64);
    doAddVersion(urlVersion, baseUrl + "darwin-aarch64.zip", MAC, ARM64);

    // Linux
    doAddVersion(urlVersion, baseUrl + "linux-amd64.zip", LINUX, X64);
    doAddVersion(urlVersion, baseUrl + "linux-aarch64.zip", LINUX, ARM64);
  }
}
