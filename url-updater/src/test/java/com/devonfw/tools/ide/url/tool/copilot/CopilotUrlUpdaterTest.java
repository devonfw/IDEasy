package com.devonfw.tools.ide.url.tool.copilot;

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
 * Test of {@link CopilotUrlUpdater}.
 */
class CopilotUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link CopilotUrlUpdater} for the creation of download URLs and checksums.
   */
  @Test
  void testCopilotUrlUpdater() {
    // arrange
    stubFor(get(urlPathMatching("/repos/github/copilot-cli/tags")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("CopilotUrlUpdater").resolve("copilot-tags.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/github/copilot-cli/releases/download/.*")).willReturn(aResponse().withStatus(200).withBody("aBody")));

    CopilotUrlUpdater updater = new CopilotUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path copilotDir = getTempDir().resolve("copilot").resolve("copilot");
    assertUrlVersionOsX64(copilotDir.resolve("1.0.22-0"));
    assertUrlVersionOsX64(copilotDir.resolve("1.0.21"));
  }

}
