package com.devonfw.tools.ide.url.tool.kotlinc;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;

import java.io.IOException;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

/**
 * Test of {@link KotlincUrlUpdater}.
 */
@SuppressWarnings("unused")
class KotlincUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link KotlincUrlUpdater} for the creation of the kotlin-compiler download URLs and checksums.
   *
   * @throws IOException test fails
   */
  @Test
  void testKotlincCreatesDownloadUrlsAndChecksums() throws IOException {

    // arrange
    stubFor(get(urlPathEqualTo("/repos/JetBrains/kotlin/releases")).willReturn(aResponse().withStatus(200).withBody(getJsonBody())));

    stubFor(any(urlMatching("/JetBrains/kotlin/releases/download/v[0-9]+\\.[0-9]+\\.[0-9]+/kotlin-compiler-[0-9]+\\.[0-9]+\\.[0-9]+\\.zip"))
        .willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    KotlincUrlUpdater updater = new KotlincUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl(), getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path version2421 = getTempDir().resolve("kotlinc").resolve("kotlinc").resolve("2.4.21");
    assertUrlVersionAgnostic(version2421);
    assertThat(version2421.resolve("urls")).exists().content().contains("kotlin-compiler-2.4.21.zip");
  }

  /**
   * Test if the {@link KotlincUrlUpdater} filters out pre-release (beta) versions.
   *
   * @throws IOException test fails
   */
  @Test
  void testKotlincFiltersPrerelease() throws IOException {

    // arrange
    stubFor(get(urlPathEqualTo("/repos/JetBrains/kotlin/releases")).willReturn(aResponse().withStatus(200).withBody(getJsonBody())));

    stubFor(any(urlMatching("/JetBrains/kotlin/releases/download/v[0-9]+\\.[0-9]+\\.[0-9]+/kotlin-compiler-[0-9]+\\.[0-9]+\\.[0-9]+\\.zip"))
        .willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    KotlincUrlUpdater updater = new KotlincUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl(), getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    assertThat(getTempDir().resolve("kotlinc").resolve("kotlinc").resolve("2.5.0-Beta2")).doesNotExist();
    assertThat(getTempDir().resolve("kotlinc").resolve("kotlinc").resolve("2.4.21")).exists();
  }

  private String getJsonBody() throws IOException {
    return readAndResolve(PATH_INTEGRATION_TEST.resolve("KotlincUrlUpdater").resolve("kotlin-releases.json"), getWmRuntimeInfo());
  }
}
