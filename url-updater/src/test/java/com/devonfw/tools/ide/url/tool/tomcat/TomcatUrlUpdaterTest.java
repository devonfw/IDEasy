package com.devonfw.tools.ide.url.tool.tomcat;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.head;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

/**
 * Test of {@link TomcatUrlUpdater}.
 */
class TomcatUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Integration test for TomcatUrlUpdater: verifies that update creates expected files for Tomcat versions.
   */
  @Test
  void testTomcatUrlUpdaterCreatesDownloadUrlsAndChecksums() {
    // given
    stubFor(get(urlPathMatching("/repos/apache/tomcat/tags")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("TomcatUrlUpdater").resolve("tomcat-tags.json"), getWmRuntimeInfo()))));
    stubFor(head(urlMatching("/dist/tomcat/tomcat-.*/v.*/bin/apache-tomcat-.*\\.tar.gz")).willReturn(aResponse().withStatus(200)));
    stubFor(get(urlMatching("/dist/tomcat/tomcat-.*/v.*/bin/apache-tomcat-.*\\.tar.gz")).willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    TomcatUrlUpdater updater = new TomcatUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());
    // when
    update(updater);

    Path tomcat100 = getTempDir().resolve("tomcat").resolve("tomcat").resolve("10.0.0");
    Path tomcat101 = getTempDir().resolve("tomcat").resolve("tomcat").resolve("10.0.1");

    // then
    assertUrlVersionAgnostic(tomcat100);
    assertUrlVersionAgnostic(tomcat101);
  }
}
