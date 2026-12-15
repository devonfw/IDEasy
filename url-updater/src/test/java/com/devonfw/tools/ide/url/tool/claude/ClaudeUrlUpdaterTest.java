package com.devonfw.tools.ide.url.tool.claude;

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
 * Test of {@link ClaudeUrlUpdater}.
 */
class ClaudeUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link ClaudeUrlUpdater} for the creation of download URLs and checksums.
   */
  @Test
  void testClaudeUrlUpdater() {
    // arrange
    stubFor(get(urlPathMatching("/repos/anthropics/claude-code/releases")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("ClaudeUrlUpdater").resolve("claude-releases.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/anthropics/claude-code/releases/download/.*")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    ClaudeUrlUpdater updater = new ClaudeUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path claudeDir = getTempDir().resolve("claude").resolve("claude");
    assertUrlVersionOsX64(claudeDir.resolve("2.1.118"));
  }
}
