package com.devonfw.tools.ide.url.tool.ollama;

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

/**
 * Test of {@link OllamaUrlUpdater}.
 */
class OllamaUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link OllamaUrlUpdater} for the creation of download URLs and checksums.
   */
  @Test
  void testOllamaUrlUpdater() {
    // arrange
    stubFor(get(urlPathMatching("/repos/ollama/ollama/releases"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("OllamaUrlUpdater")
                .resolve("ollama-releases.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching(
        "/ollama/ollama/releases/download/[^/]+/ollama-(darwin\\.tgz|windows-(amd64|arm64)\\.zip)"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(DOWNLOAD_CONTENT)));

    OllamaUrlUpdater updater = new OllamaUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl(), getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    List<String> expectedPlatforms = List.of("mac_x64", "mac_arm64", "windows_x64", "windows_arm64");
    Path ollamaDir = getTempDir().resolve("ollama").resolve("ollama");
    assertUrlVersion(ollamaDir.resolve("0.35.0"), expectedPlatforms);
    // the pre-release v0.40.0 (prerelease=true, but tag without suffix) must not be published as a stable version
    assertThat(ollamaDir.resolve("0.40.0")).doesNotExist();
  }
}
