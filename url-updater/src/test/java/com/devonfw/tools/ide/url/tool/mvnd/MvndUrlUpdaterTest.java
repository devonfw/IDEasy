package com.devonfw.tools.ide.url.tool.mvnd;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;
import com.devonfw.tools.ide.url.updater.JsonUrlUpdater;

/**
 * Test of {@link MvndUrlUpdater}
 */
class MvndUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link JsonUrlUpdater} for the creation of {@link MvndUrlUpdater} download URLs and checksums.
   */
  @Test
  void testMvndJsonUrlUpdaterCreatesDownloadUrlsAndChecksums() {

    // arrange
    stubFor(get(urlPathMatching("/repos/apache/maven-mvnd/releases")).willReturn(
        aResponse().withStatus(200).withBody(getJsonBody())));

    stubFor(any(urlMatching("/maven/mvnd/.*\\.zip")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    MvndUrlUpdater updater = new MvndUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl() + "/maven/mvnd/", getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    assertUrlVersionOsX64MacArm(getTempDir().resolve("mvnd").resolve("mvnd").resolve("1.0.5"));
  }

  /**
   * Test if the {@link JsonUrlUpdater} for {@link MvndUrlUpdater} can handle filtering of old versions.
   */
  @Test
  void testMvndJsonUrlUpdaterFilterOldVersions() {

    // arrange
    stubFor(get(urlPathMatching("/repos/apache/maven-mvnd/releases")).willReturn(
        aResponse().withStatus(200).withBody(getJsonBody())));

    stubFor(any(urlMatching("/maven/mvnd/.*\\.zip")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    MvndUrlUpdater updater = new MvndUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl() + "/maven/mvnd/", getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path mvndOldVersionPath = getTempDir().resolve("mvnd").resolve("mvnd").resolve("1.0.0");
    assertThat(mvndOldVersionPath).doesNotExist();
  }

  /**
   * Test if the {@link JsonUrlUpdater} for {@link MvndUrlUpdater} accepts pre-release versions (rc).
   */
  @Test
  void testMvndJsonUrlUpdaterAcceptsReleaseCandidate() {

    // arrange
    stubFor(get(urlPathMatching("/repos/apache/maven-mvnd/releases")).willReturn(
        aResponse().withStatus(200).withBody(getJsonBody())));

    stubFor(any(urlMatching("/maven/mvnd/.*\\.zip")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    MvndUrlUpdater updater = new MvndUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl() + "/maven/mvnd/", getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path mvndRcVersionPath = getTempDir().resolve("mvnd").resolve("mvnd").resolve("2.0.0-rc-3");
    assertUrlVersionOsX64MacArm(mvndRcVersionPath);
  }

  private String getJsonBody() {
    return readAndResolve(PATH_INTEGRATION_TEST.resolve("MvndUrlUpdater").resolve("mvnd-releases.json"), getWmRuntimeInfo());
  }
}
