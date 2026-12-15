package com.devonfw.tools.ide.url.tool.intellij;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;
import com.devonfw.tools.ide.url.updater.JsonUrlUpdater;

/**
 * Test of {@link IntellijUrlUpdater}
 */
class IntellijUrlUpdaterTest extends AbstractUrlUpdaterTest {

  private static String intellijVersionJson;
  private static String intellijVersionWithoutChecksumJson;

  /**
   * Creates an intellij-version and intellij-version-without-checksum json file.
   */
  @BeforeEach
  void setupTestVersionJson() {
    //preparing test data with dynamic port
    Path testDataPath = PATH_INTEGRATION_TEST.resolve("IntellijUrlUpdater");
    intellijVersionJson = readAndResolve(testDataPath.resolve("intellij-version.json"), getWmRuntimeInfo());
    intellijVersionWithoutChecksumJson = readAndResolve(testDataPath.resolve("intellij-version-without-checksum.json"), getWmRuntimeInfo());
  }

  /**
   * Test of {@link JsonUrlUpdater} for the creation of {@link IntellijUrlUpdater} download URLs and checksums.
   */
  @Test
  void testIntellijJsonUrlUpdaterCreatesDownloadUrlsAndChecksums() {

    // arrange
    stubFor(get(urlMatching("/products.*")).willReturn(aResponse().withStatus(200).withBody(intellijVersionJson)));

    stubFor(any(urlMatching("/idea/idea.*\\.tar\\.gz")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));
    stubFor(any(urlMatching("/idea/idea.*\\.tar\\.gz\\.sha256")).willReturn(aResponse().withStatus(200).withBody(SHA_256)));

    IntellijUrlUpdater updater = new IntellijUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path intellijToolPath = getTempDir().resolve("intellij");
    for (String edition : updater.getEditions()) {
      Path intellijEditionPath = intellijToolPath.resolve(edition);
      assertThat(intellijEditionPath).exists();
      for (String version : List.of("2023.1.1", "2023.1.2")) {
        Path versionPath = intellijEditionPath.resolve(version);
        assertThat(versionPath).exists();
        assertUrlVersion(versionPath, List.of("linux_x64"));
      }
    }
  }

  /**
   * Test if the {@link JsonUrlUpdater} for {@link IntellijUrlUpdater} can handle downloads with missing checksums (generate checksum from download file if no
   * checksum was provided).
   */
  @Test
  void testIntellijJsonUrlUpdaterWithMissingDownloadsDoesNotCreateVersionFolder() {

    // arrange
    stubFor(get(urlMatching("/products.*")).willReturn(aResponse().withStatus(200).withBody(intellijVersionJson)));

    stubFor(any(urlMatching("/idea/idea.*\\.tar\\.gz.*")).willReturn(aResponse().withStatus(404)));

    IntellijUrlUpdater updater = new IntellijUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    Path intellijVersionsPath = getTempDir().resolve("intellij").resolve("intellij").resolve("2023.1.3");

    // assert
    assertThat(intellijVersionsPath).doesNotExist();
  }

  /**
   * Test if the {@link JsonUrlUpdater} for {@link IntellijUrlUpdater} can handle downloads with missing checksums (generate checksum from download file if no
   * checksum was provided)
   */
  @Test
  void testIntellijJsonUrlUpdaterWithMissingChecksumGeneratesChecksum() {

    // arrange
    stubFor(get(urlMatching("/products.*")).willReturn(aResponse().withStatus(200).withBody(intellijVersionWithoutChecksumJson)));

    stubFor(any(urlMatching("/idea/idea.*\\.tar\\.gz")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    IntellijUrlUpdater updater = new IntellijUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path intellijVersionsPath = getTempDir().resolve("intellij").resolve("intellij").resolve("2023.1.2");
    assertUrlVersion(intellijVersionsPath, List.of("linux_x64"));
  }
}
