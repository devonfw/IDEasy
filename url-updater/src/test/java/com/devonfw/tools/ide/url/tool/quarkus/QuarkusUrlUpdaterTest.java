package com.devonfw.tools.ide.url.tool.quarkus;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;

/**
 * Test of {@link QuarkusUrlUpdater}.
 */
@WireMockTest
class QuarkusUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Integration test for QuarkusUrlUpdater: verifies that update creates expected files for Quarkus versions.
   */
  @Test
  void testQuarkusUrlUpdaterCreatesDownloadUrlsAndChecksums() {
    // arrange
    stubFor(get(urlPathMatching("/repos/quarkusio/quarkus/tags")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("QuarkusUrlUpdater").resolve("quarkus-tags.json"), getWmRuntimeInfo()))));
    stubFor(
        any(urlMatching("/quarkusio/quarkus/releases/download/.*/quarkus-cli-.*\\.(zip|tar\\.gz)")).willReturn(
            aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    QuarkusUrlUpdater updater = new QuarkusUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());
    // act
    update(updater);

    // assert
    Path quarkusEditionPath = getTempDir().resolve("quarkus").resolve("quarkus");
    for (String version : new String[] { "2.10.0", "2.11.0" }) {
      Path quarkusVersionPath = quarkusEditionPath.resolve(version);
      assertUrlVersionAgnostic(quarkusVersionPath);
    }
  }
}
