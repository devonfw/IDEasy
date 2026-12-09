package com.devonfw.tools.ide.url.tool.java;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;
import com.devonfw.tools.ide.url.updater.JsonUrlUpdater;

/**
 * Test of {@link JavaUrlUpdater}.
 */
class JavaUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link JsonUrlUpdater} for the creation of {@link JavaUrlUpdater} download URLs and checksums.
   */
  @Test
  void testJavaUrlUpdaterCreatesDownloadUrlsAndChecksums() {

    // given
    stubFor(get(urlMatching("/versions/")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("JavaUrlUpdater").resolve("java-version.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching(
        "/temurin[0-9]*-binaries/releases/download/jdk-[0-9A-Z.%]+/OpenJDK[0-9U]*-jdk_(x64|aarch64)_(windows|linux|mac)"
            + "_hotspot_[0-9._]+\\.(zip|tar\\.gz)")).willReturn(
        aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    JavaUrlUpdaterMock updater = new JavaUrlUpdaterMock(getWmRuntimeInfo().getHttpBaseUrl());
    // when
    update(updater);

    Path javaEditionPath = getTempDir().resolve("java").resolve("java");

    // then
    assertUrlVersionOsX64MacArm(javaEditionPath.resolve("21.0.3_9"));
    assertUrlVersionOsX64MacArm(javaEditionPath.resolve("22.0.1_8"));
    assertUrlVersionOsX64MacArm(javaEditionPath.resolve("22_36"));
  }

}
