package com.devonfw.tools.ide.url.tool.snyk;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

class SnykUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link SnykUrlUpdater} for the creation of download URLs and checksums.
   */
  @Test
  void testSnykUrlUpdater() {

    // arrange
    stubFor(get(urlPathMatching("/repos/snyk/cli/releases")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("SnykUrlUpdater").resolve("snyk-releases.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/snyk/cli/releases/download/v.*"))
        .willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    SnykUrlUpdater updater = new SnykUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert (Main 5: linux x64 + arm64, mac x64 + arm64, windows x64)
    Path snykDir = getTempDir().resolve("snyk").resolve("snyk");
    assertUrlVersion(snykDir.resolve("1.1307.4"),
        List.of("linux_x64", "linux_arm64", "mac_x64", "mac_arm64", "windows_x64"));
  }
}
