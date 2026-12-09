package com.devonfw.tools.ide.url.tool.ruby;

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
 * Test of {@link RubyUrlUpdater}.
 */
class RubyUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link RubyUrlUpdater} for the creation of download URLs and checksums.
   */
  @Test
  void testRubyUrlUpdater() {

    // arrange
    stubFor(get(urlPathMatching("/repos/oneclick/rubyinstaller2/releases"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(readAndResolve(
                PATH_INTEGRATION_TEST.resolve("RubyUrlUpdater").resolve("ruby-releases.json"),
                getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/oneclick/rubyinstaller2/releases/download/.*"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(DOWNLOAD_CONTENT)));

    RubyUrlUpdater updater = new RubyUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl(), getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path rubyVersionDir = getTempDir().resolve("ruby").resolve("ruby").resolve("2.5.3-1");
    assertThat(rubyVersionDir.resolve("status.json")).exists();
    assertUrlVersionFile(rubyVersionDir, "windows_x64");

    Path oldRubyVersionDir = getTempDir().resolve("ruby").resolve("ruby").resolve("2.4.0-7");
    assertThat(oldRubyVersionDir).doesNotExist();

  }
}
