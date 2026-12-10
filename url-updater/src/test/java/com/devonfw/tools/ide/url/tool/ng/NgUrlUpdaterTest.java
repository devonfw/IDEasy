package com.devonfw.tools.ide.url.tool.ng;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;
import com.devonfw.tools.ide.url.updater.JsonUrlUpdater;

/**
 * Test of {@link NgUrlUpdater}
 */
class NgUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link JsonUrlUpdater} for the creation of {@link NgUrlUpdater} download URLs and checksums.
   */
  @Test
  void testNgJsonUrlUpdaterCreatesDownloadUrlsAndChecksums() {

    // arrange
    stubFor(get(urlMatching("/@angular/cli")).willReturn(
        aResponse().withStatus(200).withBody(getJsonBody())));

    stubFor(any(urlMatching("/@angular/cli/-/cli-[1-9.].*.tgz")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    NgUrlUpdater updater = new NgUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl() + "/");

    // act
    update(updater);

    // assert
    assertUrlVersionAgnostic(getTempDir().resolve("ng").resolve("ng").resolve("20.1.6"));
  }

  private String getJsonBody() {
    return readAndResolve(PATH_INTEGRATION_TEST.resolve("NgUrlUpdater").resolve("ng-version.json"), getWmRuntimeInfo());
  }
}
