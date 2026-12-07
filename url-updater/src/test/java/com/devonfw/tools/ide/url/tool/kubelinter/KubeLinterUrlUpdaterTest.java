package com.devonfw.tools.ide.url.tool.kubelinter;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

class KubeLinterUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link KubeLinterUrlUpdater} for the creation of download URLs and checksums for all platform/architecture combinations.
   */
  @Test
  void testKubeLinterUrlUpdater() {

    // arrange
    stubFor(get(urlPathMatching("/repos/stackrox/kube-linter/releases")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("KubeLinterUrlUpdater").resolve("kube-linter-releases.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/stackrox/kube-linter/releases/download/[^/]*/kube-linter.*"))
        .willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    KubeLinterUrlUpdater updater = new KubeLinterUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path kubeLinterDir = getTempDir().resolve("kube-linter").resolve("kube-linter");
    assertUrlVersionOsArch(kubeLinterDir.resolve("0.8.3"));
    assertThat(kubeLinterDir.resolve("0.6.8")).doesNotExist();
  }
}
