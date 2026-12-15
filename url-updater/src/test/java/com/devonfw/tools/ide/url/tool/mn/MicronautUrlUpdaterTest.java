package com.devonfw.tools.ide.url.tool.mn;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

/**
 * Test of {@link MicronautUrlUpdater}.
 */
class MicronautUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link MicronautUrlUpdater} for the creation of download URLs and checksums.
   */
  @Test
  void testMicronautUrlUpdater() {

    // arrange
    stubFor(get(urlPathMatching("/repos/micronaut-projects/micronaut-starter/tags")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("MicronautUrlUpdater").resolve("micronaut-tags.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/micronaut-projects/micronaut-starter/releases/download/.*/micronaut-cli-.*\\.zip"))
        .willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    MicronautUrlUpdater updater = new MicronautUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path mnDir = getTempDir().resolve("mn").resolve("mn");
    assertUrlVersionAgnostic(mnDir.resolve("5.2.1"));
    assertUrlVersionAgnostic(mnDir.resolve("3.0.0"));
    assertThat(mnDir.resolve("2.5.0")).doesNotExist();
    assertThat(mnDir.resolve("4.0.0-M2")).doesNotExist();
    assertThat(mnDir.resolve("5.0.0-M3")).doesNotExist();
  }
}
