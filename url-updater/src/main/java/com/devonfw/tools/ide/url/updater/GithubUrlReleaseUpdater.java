package com.devonfw.tools.ide.url.updater;

import java.util.Collection;

import com.devonfw.tools.ide.github.GithubRelease;
import com.devonfw.tools.ide.github.GithubReleases;

/**
 * {@link AbstractGithubUrlUpdater} for GitHub projects.
 */
public abstract class GithubUrlReleaseUpdater extends AbstractGithubUrlUpdater<GithubReleases, GithubRelease> {

  /**
   * Constructor with defaults for download- and version base url.
   */
  public GithubUrlReleaseUpdater() {
    super();
  }

  /**
   * Constructor with specific download base url.
   *
   * @param downloadBaseUrl url used as download base.
   */
  public GithubUrlReleaseUpdater(String downloadBaseUrl) {
    super(downloadBaseUrl);
  }

  /**
   * Constructor used within tests to override production defaults for download und version base url.
   *
   * @param downloadBaseUrl mock url used for download base.
   * @param versionBaseUrl mock url used for version base.
   */
  public GithubUrlReleaseUpdater(String downloadBaseUrl, String versionBaseUrl) {
    super(downloadBaseUrl, versionBaseUrl);
  }

  @Override
  protected String doGetVersionUrl() {

    return getGithubReleasesApiUrl();

  }

  @Override
  protected Class<GithubReleases> getJsonObjectType() {

    return GithubReleases.class;
  }

  @Override
  protected Collection<GithubRelease> getVersionItems(GithubReleases jsonObject) {

    if (acceptGithubPreReleases()) {
      return jsonObject;
    }
    // Filter out releases GitHub flags as pre-release. This is not caught by the suffix-based AbstractUrlUpdater#isAcceptVersion, because a release can be
    // marked pre-release while its version string still looks stable (e.g. Ollama v0.40.0-rc3 tagged v0.40.0), so it would otherwise be published as stable.
    return jsonObject.stream().filter(release -> !release.prerelease()).toList();
  }

  /**
   * This is the second of two independent pre-release filters and must not be merged with {@link AbstractUrlUpdater#isAcceptPreVersion()}: they judge
   * different evidence. This one trusts the {@code prerelease} flag a maintainer sets on the GitHub release and ignores the version name, while
   * {@code isAcceptPreVersion()} only inspects the name for an "-rc" or "-pre" suffix and cannot see the flag at all. A tool that publishes pre-releases has
   * to opt in on both unless one of the two signals is missing, e.g. RubyInstaller is flagged {@code prerelease} but its versions (e.g. "3.4.5-1") are not
   * named as pre-releases, so only this method is overridden there.
   *
   * @return {@code true} to keep releases that GitHub marks as {@code prerelease}, {@code false} otherwise (default). Only tools that publish releases with
   *     that flag set (e.g. RubyInstaller) should override this to {@code true}.
   */
  protected boolean acceptGithubPreReleases() {

    return false;
  }

}
