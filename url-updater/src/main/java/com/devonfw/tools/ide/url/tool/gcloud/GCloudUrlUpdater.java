package com.devonfw.tools.ide.url.tool.gcloud;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.devonfw.tools.ide.url.model.folder.UrlVersion;
import com.devonfw.tools.ide.url.updater.JsonUrlUpdater;
import com.devonfw.tools.ide.version.VersionIdentifier;
import com.fasterxml.jackson.core.JsonProcessingException;

/**
 * {@link JsonUrlUpdater} for the Google Cloud CLI using Google's archive listing to recover missed releases.
 */
public class GCloudUrlUpdater extends JsonUrlUpdater<GCloudReleaseList, GCloudJsonVersion> {

  private static final String DOWNLOAD_BASE_URL = "https://dl.google.com";
  private static final String VERSION_BASE_URL = "https://storage.googleapis.com";
  private static final String ARCHIVE_PREFIX = "google-cloud-sdk-";
  private static final Pattern RELEASE_PREFIX = Pattern.compile(ARCHIVE_PREFIX + "(\\d+\\.\\d+\\.\\d+)-");

  private static final VersionIdentifier MIN_GCLOUD_VID = VersionIdentifier.ofRequired("299.0.0");
  private static final VersionIdentifier MIN_ARM_GCLOUD_VID = VersionIdentifier.ofRequired("366.0.0");

  /**
   * Lists releases on Google Cloud Storage and downloads archives from Google's rapid channel.
   */
  public GCloudUrlUpdater() {

    this(DOWNLOAD_BASE_URL, VERSION_BASE_URL);
  }

  /**
   * Package-private constructor used for testing {@link GCloudUrlUpdater}.
   *
   * @param downloadBaseUrl base URL for the archives.
   * @param versionBaseUrl base URL for the Google Cloud Storage listing.
   */
  GCloudUrlUpdater(String downloadBaseUrl, String versionBaseUrl) {

    super(downloadBaseUrl, versionBaseUrl);
  }

  @Override
  public String getTool() {

    return "gcloud";
  }

  @Override
  protected String doGetVersionUrl() {

    // Group platform archives by the first dash after the version, yielding one prefix per release.
    return getVersionBaseUrl() + "/storage/v1/b/cloud-sdk-release/o?prefix=" + ARCHIVE_PREFIX + "&delimiter=-&fields=prefixes,nextPageToken";
  }

  @Override
  protected Class<GCloudReleaseList> getJsonObjectType() {

    return GCloudReleaseList.class;
  }

  @Override
  protected GCloudReleaseList getJsonObjectFromResponse(String response, String edition) throws JsonProcessingException {

    List<String> prefixes = new ArrayList<>();
    GCloudReleaseList page = super.getJsonObjectFromResponse(response, edition);
    while (true) {
      if (page.prefixes() != null) {
        prefixes.addAll(page.prefixes());
      }
      if (page.nextPageToken() == null || page.nextPageToken().isBlank() || isTimeoutExpired()) {
        return new GCloudReleaseList(prefixes, null);
      }
      String url = doGetVersionUrl() + "&pageToken=" + URLEncoder.encode(page.nextPageToken(), StandardCharsets.UTF_8);
      page = super.getJsonObjectFromResponse(doGetVersionResponseBodyAsString(url), edition);
    }
  }

  @Override
  protected Collection<GCloudJsonVersion> getVersionItems(GCloudReleaseList jsonObject) {

    return jsonObject.prefixes().stream()
        .map(RELEASE_PREFIX::matcher)
        .filter(Matcher::matches)
        .map(matcher -> matcher.group(1))
        .filter(version -> VersionIdentifier.ofRequired(version).compareVersion(MIN_GCLOUD_VID).isGreater())
        .map(GCloudJsonVersion::new)
        .toList();
  }

  private boolean supportsArm(UrlVersion urlVersion) {

    return urlVersion.getVersionIdentifier().compareVersion(MIN_ARM_GCLOUD_VID).isGreater();
  }

  @Override
  public boolean isMissingOs(UrlVersion urlVersion) {

    // The default platform set assumes macOS ARM for all versions and omits Linux ARM.
    if (supportsArm(urlVersion)) {
      return super.isMissingOs(urlVersion) || (urlVersion.getUrls(LINUX, ARM64) == null);
    }
    return (urlVersion.getUrls(WINDOWS) == null) || (urlVersion.getUrls(LINUX) == null) || (urlVersion.getUrls(MAC) == null);
  }

  @Override
  protected void addVersion(UrlVersion urlVersion) {

    String baseUrl = getDownloadBaseUrl() + "/dl/cloudsdk/channels/rapid/downloads/" + ARCHIVE_PREFIX + "${version}-";
    // Keep an existing Windows ZIP and its checksum together when filling other platforms.
    if (urlVersion.getUrls(WINDOWS) == null) {
      doAddVersion(urlVersion, baseUrl + "windows-x86_64-bundled-python.zip", WINDOWS);
    }
    doAddVersion(urlVersion, baseUrl + "linux-x86_64.tar.gz", LINUX);
    doAddVersion(urlVersion, baseUrl + "darwin-x86_64.tar.gz", MAC);
    if (supportsArm(urlVersion)) {
      doAddVersion(urlVersion, baseUrl + "linux-arm.tar.gz", LINUX, ARM64);
      doAddVersion(urlVersion, baseUrl + "darwin-arm.tar.gz", MAC, ARM64);
    }
  }

}
