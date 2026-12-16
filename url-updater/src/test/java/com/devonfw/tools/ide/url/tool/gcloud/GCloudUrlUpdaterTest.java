package com.devonfw.tools.ide.url.tool.gcloud;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.head;
import static com.github.tomakehurst.wiremock.client.WireMock.removeStub;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

/**
 * Test of {@link GCloudUrlUpdater}.
 */
class GCloudUrlUpdaterTest extends AbstractUrlUpdaterTest {

  private static final String LIST_URL = "/storage/v1/b/cloud-sdk-release/o?prefix=google-cloud-sdk-&delimiter=-&fields=prefixes,nextPageToken";
  private static final String DOWNLOAD_PATH = "/dl/cloudsdk/channels/rapid/downloads/";

  @BeforeEach
  void stubDownloads() {

    stubFor(any(urlPathMatching(DOWNLOAD_PATH + ".*")).willReturn(aResponse().withBody(DOWNLOAD_CONTENT)));
  }

  @Test
  void testDiscoversMissedReleasesAcrossPages() {

    stubFor(get(urlEqualTo(LIST_URL)).willReturn(aResponse().withBody("""
        {"prefixes": ["google-cloud-sdk-563.0.0-"], "nextPageToken": "a+b/="}
        """)));
    stubFor(get(urlEqualTo(LIST_URL + "&pageToken=a%2Bb%2F%3D")).willReturn(aResponse().withBody("""
        {"prefixes": ["google-cloud-sdk-590.0.0-", "google-cloud-sdk-590.0.1-"]}
        """)));

    updateGcloud();

    assertRelease("563.0.0", true);
    assertRelease("590.0.0", true);
    assertRelease("590.0.1", true);
  }

  @Test
  void testOnlySupportedReleasesAndPlatformsAreAdded() {

    String response = readAndResolve(PATH_INTEGRATION_TEST.resolve("GCloudUrlUpdater/gcloud-version.json"), getWmRuntimeInfo());
    stubFor(get(urlEqualTo(LIST_URL)).willReturn(aResponse().withBody(response)));

    updateGcloud();

    Path edition = getTempDir().resolve("gcloud/gcloud");
    assertThat(edition.resolve("299.0.0")).doesNotExist();
    assertThat(edition.resolve("latest")).doesNotExist();
    assertRelease("300.0.0", false);
    assertRelease("366.0.0", false);
    assertRelease("367.0.0", true);
    verify(1, getRequestedFor(urlEqualTo(LIST_URL)));
  }

  @Test
  void testRetriesMissingLinuxArmArchiveWithoutDownloadingOtherArchivesAgain() {

    stubFor(get(urlEqualTo(LIST_URL)).willReturn(aResponse().withBody("""
        {"prefixes": ["google-cloud-sdk-563.0.0-"]}
        """)));
    String archive = DOWNLOAD_PATH + "google-cloud-sdk-563.0.0-";
    var unavailable = stubFor(head(urlEqualTo(archive + "linux-arm.tar.gz")).willReturn(aResponse().withStatus(404)));
    updateGcloud();
    assertThat(getTempDir().resolve("gcloud/gcloud/563.0.0/linux_arm64.urls")).doesNotExist();

    removeStub(unavailable);
    updateGcloud();

    assertRelease("563.0.0", true);
    verify(1, getRequestedFor(urlEqualTo(archive + "darwin-arm.tar.gz")));
  }

  @Test
  void testBackfillPreservesExistingWindowsArchiveAndChecksum() throws IOException {

    Path existing = Files.createDirectories(getTempDir().resolve("gcloud/gcloud/366.0.0"));
    String archive = DOWNLOAD_PATH + "google-cloud-sdk-366.0.0-windows-x86_64";
    String url = getWmRuntimeInfo().getHttpBaseUrl() + archive + ".zip";
    Files.writeString(existing.resolve("windows_x64.urls"), url);
    Files.writeString(existing.resolve("windows_x64.urls.sha256"), SHA_256);
    stubFor(get(urlEqualTo(LIST_URL)).willReturn(aResponse().withBody("""
        {"prefixes": ["google-cloud-sdk-366.0.0-", "google-cloud-sdk-367.0.0-"]}
        """)));

    updateGcloud();

    assertThat(existing.resolve("windows_x64.urls")).hasContent(url);
    assertThat(existing.resolve("windows_x64.urls.sha256")).hasContent(SHA_256);
    verify(0, getRequestedFor(urlEqualTo(archive + "-bundled-python.zip")));
    assertUrlVersionOsX64(existing);
    assertRelease("367.0.0", true);
  }

  private void updateGcloud() {

    String baseUrl = getWmRuntimeInfo().getHttpBaseUrl();
    update(new GCloudUrlUpdater(baseUrl, baseUrl));
  }

  private void assertRelease(String version, boolean arm) {

    Path versionFolder = getTempDir().resolve("gcloud/gcloud").resolve(version);
    assertUrlVersionOsX64(versionFolder);
    String archive = "google-cloud-sdk-" + version + "-";
    assertThat(versionFolder.resolve("windows_x64.urls")).content().contains(archive + "windows-x86_64-bundled-python.zip");
    assertThat(versionFolder.resolve("linux_x64.urls")).content().contains(archive + "linux-x86_64.tar.gz");
    assertThat(versionFolder.resolve("mac_x64.urls")).content().contains(archive + "darwin-x86_64.tar.gz");
    if (arm) {
      assertUrlVersionFile(versionFolder, "linux_arm64");
      assertUrlVersionFile(versionFolder, "mac_arm64");
      assertThat(versionFolder.resolve("linux_arm64.urls")).content().contains(archive + "linux-arm.tar.gz");
      assertThat(versionFolder.resolve("mac_arm64.urls")).content().contains(archive + "darwin-arm.tar.gz");
    } else {
      assertThat(versionFolder.resolve("linux_arm64.urls")).doesNotExist();
      assertThat(versionFolder.resolve("mac_arm64.urls")).doesNotExist();
    }
  }

}
