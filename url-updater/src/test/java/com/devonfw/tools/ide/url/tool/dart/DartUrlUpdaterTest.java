package com.devonfw.tools.ide.url.tool.dart;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

/**
 * Test of {@link DartUrlUpdater}.
 */
class DartUrlUpdaterTest extends AbstractUrlUpdaterTest {

  @Test
  void testDartUrlUpdaterCreatesDownloadUrlsAndChecksums() {

    // given
    Path testDir = PATH_INTEGRATION_TEST.resolve("DartUrlUpdater");
    // the objects list API that enumerates the stable release folders (urlPathEqualTo ignores the query string)
    stubFor(get(urlPathEqualTo("/storage/v1/b/dart-archive/o")).willReturn(
        aResponse().withStatus(200).withBody(readAndResolve(testDir.resolve("release-list.json"), getWmRuntimeInfo()))));
    stubFor(any(urlMatching("/channels/stable/release/[\\d.]+/sdk/dartsdk-(linux|macos|windows)-(x64|arm64)-release\\.zip")).willReturn(
        aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    DartUrlUpdater updater = new DartUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());
    // when
    update(updater);

    // then
    Path dartEditionPath = getTempDir().resolve("dart").resolve("dart");
    // every supported stable release of the listing is recorded, so DART_VERSION can be pinned
    assertUrlVersionDart(dartEditionPath.resolve("3.0.0"));
    assertUrlVersionDart(dartEditionPath.resolve("3.13.4"));
    assertUrlVersionDart(dartEditionPath.resolve("3.13.5"));
    // a Windows arm64 archive is published only from Dart 3.3.0 onwards: recorded for a newer release, absent for one below the threshold
    assertUrlVersionFile(dartEditionPath.resolve("3.13.4"), "windows_arm64");
    assertThat(dartEditionPath.resolve("3.0.0").resolve("windows_arm64.urls")).doesNotExist();
    // the "latest" alias is not a concrete release and must not be recorded
    assertThat(dartEditionPath.resolve("latest")).doesNotExist();
    // releases below the minimum version (3.0.0) have no macos-arm64 archive and must be filtered out
    assertThat(dartEditionPath.resolve("1.11.0")).doesNotExist();
    assertThat(dartEditionPath.resolve("2.10.5")).doesNotExist();
    // a release folder that is not a dotted x.y.z version must be filtered out
    assertThat(dartEditionPath.resolve("45692")).doesNotExist();
  }

  /**
   * Test of {@link DartUrlUpdater#mapVersion(String)}: the {@code latest} alias, every folder that is not a dotted {@code x.y.z} version, and every release
   * below the minimum version {@code 3.0.0} are skipped (returning {@code null}) while a supported stable release is returned unchanged.
   */
  @Test
  void testDartUrlUpdaterMapVersion() {

    DartUrlUpdater updater = new DartUrlUpdater();

    // the "latest" alias is not a concrete release and must be skipped
    assertThat(updater.mapVersion("latest")).isNull();
    // a release folder that is not a dotted x.y.z version must be skipped
    assertThat(updater.mapVersion("45692")).isNull();
    // a release below the minimum version has no macos-arm64 archive and must be skipped
    assertThat(updater.mapVersion("2.10.5")).isNull();
    // the minimum version itself and a newer release are returned unchanged
    assertThat(updater.mapVersion("3.0.0")).isEqualTo("3.0.0");
    assertThat(updater.mapVersion("3.13.5")).isEqualTo("3.13.5");
  }
}
