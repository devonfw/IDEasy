package com.devonfw.tools.ide.url.tool.ruby;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

/**
 * Test of {@link RubyJdxUrlUpdater}.
 */
class RubyJdxUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link RubyJdxUrlUpdater} for the creation of Linux and macOS download URLs and checksums.
   */
  @Test
  void testRubyJdxUrlUpdater() {

    // arrange
    stubFor(get(urlPathMatching("/repos/jdx/ruby/releases"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(readAndResolve(
                PATH_INTEGRATION_TEST.resolve("RubyJdxUrlUpdater").resolve("ruby-releases.json"),
                getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/jdx/ruby/releases/download/.*"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(DOWNLOAD_CONTENT)));

    RubyJdxUrlUpdater updater =
        new RubyJdxUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl(), getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path rubyVersionDir = getTempDir().resolve("ruby").resolve("ruby").resolve("4.0.6-1");

    assertThat(rubyVersionDir.resolve("status.json")).exists();
    assertUrlVersionFile(rubyVersionDir, "linux_x64");
    assertUrlVersionFile(rubyVersionDir, "linux_arm64");
    assertUrlVersionFile(rubyVersionDir, "mac_arm64");

    verify(anyRequestedFor(urlEqualTo("/jdx/ruby/releases/download/4.0.6-1/ruby-4.0.6.x86_64_linux.tar.gz")));

    verify(anyRequestedFor(urlEqualTo("/jdx/ruby/releases/download/4.0.6-1/ruby-4.0.6.arm64_linux.tar.gz")));

    verify(anyRequestedFor(urlEqualTo("/jdx/ruby/releases/download/4.0.6-1/ruby-4.0.6.macos.tar.gz")));
  }
}
