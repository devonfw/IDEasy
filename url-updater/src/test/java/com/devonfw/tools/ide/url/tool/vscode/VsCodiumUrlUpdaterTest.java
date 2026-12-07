package com.devonfw.tools.ide.url.tool.vscode;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.head;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import java.io.IOException;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

/**
 * Test of {@link VsCodiumUrlUpdater}.
 */
class VsCodiumUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * verifies that update creates expected files for VSCodium versions.
   */
  @Test
  void testVsCodiumUrlUpdaterCreatesDownloadUrlsAndChecksums() throws IOException {
    // given
    stubFor(get(urlPathMatching("/repos/VSCodium/vscodium/releases")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("VsCodiumUrlUpdater").resolve("vscodium-releases.json"), getWmRuntimeInfo()))));
    stubFor(head(urlMatching("/.*/VSCodium-(linux|darwin|win32)-(x64|arm64)-.*\\.(tar\\.gz|zip)")).willReturn(aResponse().withStatus(200)));
    stubFor(get(urlMatching("/.*/VSCodium-(linux|darwin|win32)-(x64|arm64)-.*\\.(tar\\.gz|zip)")).willReturn(
        aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    VsCodiumUrlUpdater updater = new VsCodiumUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());
    // when
    update(updater);

    Path vscodium1 = getTempDir().resolve("vscode").resolve("vscodium").resolve("1.92.1.24228");
    Path vscodium2 = getTempDir().resolve("vscode").resolve("vscodium").resolve("1.116.02821");

    // then
    assertUrlVersionOsArch(vscodium1);
    assertUrlVersionOsArch(vscodium2);
  }
}
