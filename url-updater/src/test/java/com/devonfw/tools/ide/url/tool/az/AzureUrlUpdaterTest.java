package com.devonfw.tools.ide.url.tool.az;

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
 * Test of {@link AzureUrlUpdater}.
 */
class AzureUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Integration test for AzureUrlUpdater: verifies that update creates expected files for Azure CLI versions.
   */
  @Test
  void testAzureUrlUpdaterCreatesDownloadUrlsAndChecksums() {
    // arrange
    stubFor(get(urlPathMatching("/repos/Azure/azure-cli/tags")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("AzureUrlUpdater").resolve("azure-cli-tags.json"), getWmRuntimeInfo()))));
    stubFor(any(urlMatching("/msi/azure-cli-.*\\.msi")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));
    stubFor(any(urlMatching("/Azure/azure-cli/releases/download/azure-cli-.*/azure-cli-.*-macos-.*\\.tar\\.gz"))
        .willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    AzureUrlUpdater updater = new AzureUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path azEditionDir = getTempDir().resolve("az").resolve("az");
    assertUrlVersion(azEditionDir.resolve("2.18.0"), List.of("windows_x64"));
    assertUrlVersion(azEditionDir.resolve("2.20.0"), List.of("windows_x64"));
    assertUrlVersion(azEditionDir.resolve("2.85.0"), List.of("windows_x64", "mac_x64", "mac_arm64"));
  }
}
