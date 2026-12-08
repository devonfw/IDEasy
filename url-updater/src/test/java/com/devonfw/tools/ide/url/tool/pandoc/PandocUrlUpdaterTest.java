package com.devonfw.tools.ide.url.tool.pandoc;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

/**
 * Test of {@link PandocUrlUpdater}.
 */
class PandocUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link PandocUrlUpdater} for the creation of download URLs and checksums.
   */
  @Test
  void testPandocUrlUpdater() {

    // arrange
    stubFor(get(urlPathEqualTo("/repos/jgm/pandoc/releases")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("PandocUrlUpdater").resolve("pandoc-releases.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/jgm/pandoc/releases/download/.*")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    PandocUrlUpdater updater = new PandocUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path pandocDir = getTempDir().resolve("pandoc").resolve("pandoc");
    assertUrlVersion(pandocDir.resolve("3.12"), List.of("windows_x64", "mac_x64", "mac_arm64", "linux_x64", "linux_arm64"));
    assertUrlVersion(pandocDir.resolve("3.1.2"), List.of("windows_x64", "mac_x64", "mac_arm64", "linux_x64", "linux_arm64"));
    assertThat(pandocDir.resolve("3.1.1")).doesNotExist();
  }
}
