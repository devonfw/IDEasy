package com.devonfw.tools.ide.url.tool.uv;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

/**
 * Test of {@link UvUrlUpdater}.
 */
public class UvUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Integration test for UvUrlUpdater: verifies that update creates expected files for uv versions.
   */
  @Test
  void testUvUrlUpdaterCreatesDownloadUrlsAndChecksums() {
    // arrange
    stubFor(get(urlPathMatching("/repos/astral-sh/uv/tags")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("UvUrlUpdater").resolve("uv-tags.json"), getWmRuntimeInfo()))));
    stubFor(
        any(urlMatching("/astral-sh/uv/releases/download/.*/uv-(aarch64|x86_64)-(unknown-linux-gnu|pc-windows-msvc|apple-darwin)\\.(zip|tar\\.gz)")).willReturn(
            aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    UvUrlUpdater updater = new UvUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());
    // act
    update(updater);

    // assert
    Path uvEditionPath = getTempDir().resolve("uv").resolve("uv");
    for (String version : new String[] { "0.8.10", "0.8.4" }) {
      Path uvVersionPath = uvEditionPath.resolve(version);
      assertUrlVersionOsX64MacArm(uvVersionPath);
    }
  }

}
