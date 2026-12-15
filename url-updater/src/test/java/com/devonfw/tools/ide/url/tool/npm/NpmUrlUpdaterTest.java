package com.devonfw.tools.ide.url.tool.npm;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;
import com.devonfw.tools.ide.url.updater.JsonUrlUpdater;

/**
 * Test of {@link NpmUrlUpdater}
 */
class NpmUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link JsonUrlUpdater} for the creation of {@link NpmUrlUpdater} download URLs and checksums.
   */
  @Test
  void testNpmJsonUrlUpdaterCreatesDownloadUrlsAndChecksums() {

    // arrange
    stubFor(get(urlMatching("/npm")).willReturn(
        aResponse().withStatus(200).withBody(getJsonBody())));

    stubFor(any(urlMatching("/npm/-/npm-[1-9.]*.tgz")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    NpmUrlUpdater updater = new NpmUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl() + "/");

    // act
    update(updater);

    // assert
    assertUrlVersionAgnostic(getTempDir().resolve("npm").resolve("npm").resolve("1.2.32"));
  }

  private String getJsonBody() {
    return readAndResolve(PATH_INTEGRATION_TEST.resolve("NpmUrlUpdater").resolve("npm-version.json"), getWmRuntimeInfo());
  }

  /**
   * Test if the {@link JsonUrlUpdater} for {@link NpmUrlUpdater} for a non-existent version does successfully not create a download folder.
   */
  @Test
  void testNpmJsonUrlUpdaterWithMissingDownloadsDoesNotCreateVersionFolder() {

    // arrange
    stubFor(get(urlMatching("/npm")).willReturn(
        aResponse().withStatus(200).withBody(getJsonBody())));

    stubFor(any(urlMatching("/npm/-/npm-[1-9.]*.tgz")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    NpmUrlUpdater updater = new NpmUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl() + "/");

    // act
    update(updater);

    // assert
    assertThat(getTempDir().resolve("npm").resolve("npm").resolve("99.99.99")).doesNotExist();
  }

  /**
   * Test if the {@link JsonUrlUpdater} for {@link NpmUrlUpdater} can handle filtering of versions.
   */
  @Test
  void testNpmJsonUrlUpdaterFilteredVersionCreateVersionFolder() {

    // arrange
    stubFor(get(urlMatching("/npm")).willReturn(
        aResponse().withStatus(200).withBody(getJsonBody())));

    stubFor(any(urlMatching("/npm/-/npm-[1-9.]*.tgz")).willReturn(aResponse().withStatus(200).withBody("aBody")));

    NpmUrlUpdater updater = new NpmUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl() + "/");

    // act
    update(updater);

    // assert
    Path npmVersionsPath = getTempDir().resolve("npm").resolve("npm").resolve("2.0.0-beta.0");
    assertThat(npmVersionsPath).doesNotExist();
  }

  /**
   * Test if the {@link JsonUrlUpdater} for {@link NpmUrlUpdater} can handle downloads with missing checksums (generate checksum from download file if no
   * checksum was provided).
   */
  @Test
  void testNpmJsonUrlUpdaterGeneratesChecksum() {

    // arrange
    stubFor(get(urlMatching("/npm")).willReturn(
        aResponse().withStatus(200).withBody(getJsonBody())));

    stubFor(any(urlMatching("/npm/-/npm-[1-9.]*.tgz")).willReturn(aResponse().withStatus(200).withBody("aBody")));

    NpmUrlUpdater updater = new NpmUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl() + "/");

    // act
    update(updater);

    // assert
    assertUrlVersionAgnostic(getTempDir().resolve("npm").resolve("npm").resolve("1.1.25"));
  }
}
