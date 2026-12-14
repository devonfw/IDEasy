package com.devonfw.tools.ide.url.tool.gcloganalyzer;


import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;

import java.io.IOException;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

/**
 * Test of {@link GcLogAnalyzerUrlUpdater}
 */
class GcLogAnalyzerUrlUpdaterTest extends AbstractUrlUpdaterTest {


  @Test
  void testGcLogAnalyzerUrlUpdater() throws IOException {

    // arrange
    stubFor(get(urlMatching("/gc-log-analyzer/release-notes"))
        .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "text/html")
            .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("GcLogAnalyzerUrlUpdater").resolve("index.html"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/gcla/26\\.04\\.0/GCLogAnalyzer-26\\.04\\.0-ca\\.zip"))
        .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/zip").withBody(DOWNLOAD_CONTENT)));

    stubFor(any(urlMatching("/gcla/26\\.03\\.0/GCLogAnalyzer-26\\.03\\.0-ca\\.zip"))
        .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/zip").withBody(DOWNLOAD_CONTENT)));

    stubFor(any(urlMatching("/gcla/24\\.10\\.0/GCLogAnalyzer-24\\.10\\.0-ca\\.zip"))
        .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/zip").withBody(DOWNLOAD_CONTENT)));

    GcLogAnalyzerUrlUpdater updater = new GcLogAnalyzerUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path gclaEditionDir = getTempDir().resolve("gcloganalyzer").resolve("gcloganalyzer");

    assertUrlVersionAgnostic(gclaEditionDir.resolve("26.04.0"));
    assertUrlVersionAgnostic(gclaEditionDir.resolve("26.03.0"));
    assertUrlVersionAgnostic(gclaEditionDir.resolve("24.10.0.0"));

    assertThat(gclaEditionDir.resolve("24.10.0.0").resolve("urls"))
        .content()
        .contains(getWmRuntimeInfo().getHttpBaseUrl() + "/gcla/24.10.0/GCLogAnalyzer-24.10.0-ca.zip");
  }
}
