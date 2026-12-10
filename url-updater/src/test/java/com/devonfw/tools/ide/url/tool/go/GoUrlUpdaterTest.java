package com.devonfw.tools.ide.url.tool.go;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import java.io.IOException;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

class GoUrlUpdaterTest extends AbstractUrlUpdaterTest {

  @Test
  void testGoUrlUpdaterCreatesDownloadUrlsAndChecksums() throws IOException {

    // given
    stubFor(get(urlPathMatching("/repos/golang/go/tags")).willReturn(
        aResponse().withStatus(200).withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("GoUrlUpdater").resolve("go-tags.json"), getWmRuntimeInfo()))));
    stubFor(any(urlMatching("/dl/go[\\d\\.]+\\.(windows|linux|darwin)-(amd64|arm64)\\.(zip|tar\\.gz)")).willReturn(
        aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    GoUrlUpdater updater = new GoUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());
    // when
    update(updater);

    // then
    Path goEditionPath = getTempDir().resolve("go").resolve("go");
    assertUrlVersionOsX64MacArm(goEditionPath.resolve("1.25.7"));
    assertUrlVersionOsX64MacArm(goEditionPath.resolve("1.25.8"));
  }
}
