package com.devonfw.tools.ide.url.tool.rust;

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
 * Test of {@link RustUrlUpdater}.
 */
class RustUrlUpdaterTest extends AbstractUrlUpdaterTest {

  @Test
  void testRustGithubUrlUpdater() {

    // arrange
    stubFor(get(urlPathMatching("/repos/rust-lang/rustup/tags")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("RustUrlUpdater").resolve("github-tags.json"), getWmRuntimeInfo()))));
    stubFor(any(urlMatching("/rustup\\.sh")).willReturn(aResponse().withStatus(200).withHeader("content-type", "text/plain").withBody(DOWNLOAD_CONTENT)));

    RustUrlUpdater updater = new RustUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl() + "/rustup.sh", getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path rustEditionDir = getTempDir().resolve("rust").resolve("rust");
    assertUrlVersionAgnostic(rustEditionDir.resolve("1.79.0"));
    assertUrlVersionAgnostic(rustEditionDir.resolve("1.80.1"));
    assertThat(rustEditionDir.resolve("release-0.7")).doesNotExist();
  }
}
