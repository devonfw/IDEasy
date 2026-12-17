package com.devonfw.tools.ide.url.tool.obsidian;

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
 * Test of {@link ObsidianUrlUpdater}.
 */
class ObsidianUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link ObsidianUrlUpdater} for the creation of download URLs and checksums.
   */
  @Test
  void testObsidianUrlUpdater() {

    // arrange
    stubFor(get(urlPathMatching("/repos/obsidianmd/obsidian-releases/releases"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("ObsidianUrlUpdater")
                .resolve("obsidian-releases.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/obsidianmd/obsidian-releases/releases/download/v\\d+\\.\\d+\\.\\d+/Obsidian-.*\\.exe"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(DOWNLOAD_CONTENT)));
    stubFor(any(urlMatching("/obsidianmd/obsidian-releases/releases/download/v\\d+\\.\\d+\\.\\d+/Obsidian-.*\\.dmg"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(DOWNLOAD_CONTENT)));
    stubFor(any(urlMatching("/obsidianmd/obsidian-releases/releases/download/v\\d+\\.\\d+\\.\\d+/obsidian_.*_amd64\\.deb"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(DOWNLOAD_CONTENT)));
    stubFor(any(urlMatching("/obsidianmd/obsidian-releases/releases/download/v\\d+\\.\\d+\\.\\d+/obsidian-.*\\.tar\\.gz"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(DOWNLOAD_CONTENT)));
    stubFor(any(urlMatching("/obsidianmd/obsidian-releases/releases/download/v\\d+\\.\\d+\\.\\d+/obsidian-.*-arm64\\.tar\\.gz"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(DOWNLOAD_CONTENT)));

    ObsidianUrlUpdater updater = new ObsidianUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl(), getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    List<String> expectedPlatforms = List.of("windows_x64", "mac_x64", "linux_x64");
    Path obsidianDir = getTempDir().resolve("obsidian").resolve("obsidian");
    assertUrlVersion(obsidianDir.resolve("1.9.10"), expectedPlatforms);
    assertUrlVersion(obsidianDir.resolve("1.10.6"), expectedPlatforms);
    assertUrlVersion(obsidianDir.resolve("1.11.7"), expectedPlatforms);
    assertUrlVersion(obsidianDir.resolve("1.12.7"), expectedPlatforms);
    // only the tar.gz archive shall be registered for linux_x64 (the *.deb would require a package manager instead of extraction)
    assertThat(obsidianDir.resolve("1.12.7").resolve("linux_x64.urls")).content().contains("obsidian-1.12.7.tar.gz")
        .doesNotContain(".deb");
  }
}
