package com.devonfw.tools.ide.url.tool.androidstudio;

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
 * Test of {@link AndroidStudioUrlUpdater}.
 */
class AndroidStudioUrlUpdaterTest extends AbstractUrlUpdaterTest {

  private static String androidVersionJson;
  private static String androidVersionWithoutChecksumJson;

  /**
   * Creates an android-version and android-version-without-checksum json file.
   */
  @BeforeEach
  void setupTestVersionJson() {
    //preparing test data with dynamic port
    Path testDataPath = PATH_INTEGRATION_TEST.resolve("AndroidStudioUrlUpdater");
    androidVersionJson = readAndResolve(testDataPath.resolve("android-version.json"), getWmRuntimeInfo());
    androidVersionWithoutChecksumJson = readAndResolve(testDataPath.resolve("android-version-without-checksum.json"), getWmRuntimeInfo());
  }

  /**
   * Test of {@link JsonUrlUpdater} for the creation of {@link AndroidStudioUrlUpdater} to download URLs and checksums.
   */
  @Test
  void testJsonUrlUpdaterCreatesDownloadUrlsAndChecksums() {

    // arrange
    stubFor(get(urlMatching("/android-studio-releases-list.*")).willReturn(aResponse().withStatus(200).withBody(androidVersionJson)));
    stubFor(any(urlMatching("/edgedl/android/studio/ide-zips.*")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    AndroidStudioUrlUpdater updater = new AndroidStudioUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());
    // act
    update(updater);

    // assert
    Path androidStudioVersionsPath = getTempDir().resolve("android-studio").resolve("android-studio").resolve("2023.1.1.2");
    assertUrlVersionOsX64MacArm(androidStudioVersionsPath);
  }

  /**
   * Test if {@link AndroidStudioUrlUpdater} can handle downloads with missing checksums (generate checksum from download file if no checksum was provided).
   */
  @Test
  void testJsonUrlUpdaterWithMissingDownloadsDoesNotCreateVersionFolder() {

    // given
    stubFor(get(urlMatching("/android-studio-releases-list.*")).willReturn(aResponse().withStatus(200).withBody(androidVersionJson)));
    stubFor(any(urlMatching("/edgedl/android/studio/ide-zips.*")).willReturn(aResponse().withStatus(404)));

    AndroidStudioUrlUpdater updater = new AndroidStudioUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // when
    update(updater);

    Path androidStudioVersionsPath = getTempDir().resolve("android-studio").resolve("android-studio").resolve("2023.1.1.2");

    // then
    assertThat(androidStudioVersionsPath).doesNotExist();

  }

  /**
   * Test if the {@link JsonUrlUpdater} for {@link AndroidStudioUrlUpdater} can handle downloads with missing checksums (generate checksum from download file if
   * no checksum was provided).
   */
  @Test
  void testJsonUrlUpdaterWithMissingChecksumGeneratesChecksum() {

    // arrange
    stubFor(get(urlMatching("/android-studio-releases-list.*")).willReturn(aResponse().withStatus(200).withBody(androidVersionWithoutChecksumJson)));
    stubFor(any(urlMatching("/edgedl/android/studio/ide-zips.*")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    AndroidStudioUrlUpdater updater = new AndroidStudioUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path androidStudioVersionsPath = getTempDir().resolve("android-studio").resolve("android-studio").resolve("2023.1.1.2");
    assertUrlVersion(androidStudioVersionsPath, List.of("windows_x64"));

  }
}
