package com.devonfw.tools.ide.url.tool.agy;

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
 * Test of {@link AgyUrlUpdater}.
 */
public class AgyUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link AgyUrlUpdater} for the creation of download URLs and checksums
   */
  @Test
  void testAgyUrlUpdater() {
    //arrange
    stubFor(get(urlPathMatching("/repos/google-antigravity/antigravity-cli/releases"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("AgyUrlUpdater")
                .resolve("agy-releases.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching(
        "/google-antigravity/antigravity-cli/releases/download/\\d+\\.\\d+\\.\\d+/agy_cli_(windows|mac|linux)_(x64|arm64)\\.(zip|tar\\.gz)"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(DOWNLOAD_CONTENT)));

    AgyUrlUpdater updater = new AgyUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl(), getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    List<String> expectedPlatforms = List.of("windows_x64", "windows_arm64", "mac_x64", "mac_arm64", "linux_x64", "linux_arm64");
    Path agyDir = getTempDir().resolve("agy").resolve("agy");
    assertUrlVersion(agyDir.resolve("1.2.3"), expectedPlatforms);
    assertUrlVersion(agyDir.resolve("1.2.2"), expectedPlatforms);
    assertUrlVersion(agyDir.resolve("1.2.1"), expectedPlatforms);
    assertUrlVersion(agyDir.resolve("1.2.0"), expectedPlatforms);

  }
}
