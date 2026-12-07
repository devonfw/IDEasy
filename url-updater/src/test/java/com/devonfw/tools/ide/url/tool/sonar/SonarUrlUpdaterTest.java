package com.devonfw.tools.ide.url.tool.sonar;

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
 * Test of {@link SonarUrlUpdater}.
 */
class SonarUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Integration test for SonarUrlUpdater: verifies that update creates expected files for SonarQube versions.
   */
  @Test
  void testSonarUrlUpdaterCreatesDownloadUrlsAndChecksums() {
    // arrange
    stubFor(get(urlPathMatching("/repos/SonarSource/sonarqube/tags")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("SonarUrlUpdater").resolve("sonar-tags.json"), getWmRuntimeInfo()))));
    stubFor(any(urlMatching("/Distribution/sonarqube/sonarqube-.*\\.zip"))
        .willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    SonarUrlUpdater updater = new SonarUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());
    // act
    update(updater);

    // assert
    Path sonarEditionPath = getTempDir().resolve("sonar").resolve("sonar");
    for (String version : new String[] { "10.4.0.87286", "10.5.0.90531" }) {
      Path sonarVersionPath = sonarEditionPath.resolve(version);
      assertUrlVersionAgnostic(sonarVersionPath);
    }
  }
}
