package com.devonfw.tools.ide.url.tool.vscode;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.head;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

/**
 * Test of {@link VsCodeUrlUpdater}.
 */
class VsCodeUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * verifies that update creates expected files for VS Code versions.
   */
  @Test
  void testVsCodeUrlUpdaterCreatesDownloadUrlsAndChecksums() throws IOException {
    // given
    stubFor(get(urlPathMatching("/repos/microsoft/vscode/tags")).willReturn(aResponse().withStatus(200)
        .withBody(Files.readAllBytes(PATH_INTEGRATION_TEST.resolve("VsCodeUrlUpdater").resolve("vscode-tags.json")))));
    stubFor(head(urlMatching("/.*/(linux-x64|darwin|win32-x64-archive)/stable")).willReturn(aResponse().withStatus(200)));
    stubFor(get(urlMatching("/.*/(linux-x64|darwin|win32-x64-archive)/stable")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    VsCodeUrlUpdater updater = new VsCodeUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());
    // when
    update(updater);

    Path vscode120 = getTempDir().resolve("vscode").resolve("vscode").resolve("1.20.0");
    Path vscode121 = getTempDir().resolve("vscode").resolve("vscode").resolve("1.21.0");

    // then
    assertUrlVersionOsX64(vscode120);
    assertUrlVersionOsX64(vscode121);
  }
}
