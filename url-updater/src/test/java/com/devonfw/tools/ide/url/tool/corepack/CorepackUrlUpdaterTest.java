package com.devonfw.tools.ide.url.tool.corepack;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;
import com.devonfw.tools.ide.url.updater.JsonUrlUpdater;

/**
 * Test of {@link CorepackUrlUpdater}
 */
class CorepackUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link JsonUrlUpdater} for the creation of {@link CorepackUrlUpdater} download URLs and checksums.
   */
  @Test
  void testCorepackJsonUrlUpdaterCreatesDownloadUrlsAndChecksums() {

    // arrange
    stubFor(get(urlMatching("/corepack")).willReturn(
        aResponse().withStatus(200).withBody(getJsonBody())));

    stubFor(any(urlMatching("/corepack/-/corepack-[0-9.].*.tgz")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    CorepackUrlUpdater updater = new CorepackUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl() + "/");

    // act
    update(updater);

    // assert
    assertUrlVersionAgnostic(getTempDir().resolve("corepack").resolve("corepack").resolve("0.34.0"));
  }

  private String getJsonBody() {
    return readAndResolve(PATH_INTEGRATION_TEST.resolve("CorepackUrlUpdater").resolve("corepack-version.json"), getWmRuntimeInfo());
  }
}
