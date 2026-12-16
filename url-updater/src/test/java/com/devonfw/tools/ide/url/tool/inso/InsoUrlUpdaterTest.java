package com.devonfw.tools.ide.url.tool.inso;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

class InsoUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link InsoUrlUpdater} for the creation of download URLs and checksums.
   */
  @Test
  void testInsoUrlUpdater() {

    // arrange
    stubFor(get(urlPathMatching("/repos/Kong/insomnia/releases")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("InsoUrlUpdater").resolve("inso-releases.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/Kong/insomnia/releases/download/core(@|%40).*"))
        .willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    InsoUrlUpdater updater = new InsoUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path insoDir = getTempDir().resolve("inso").resolve("inso");
    assertUrlVersionOsX64(insoDir.resolve("12.5.0"));
  }
}
