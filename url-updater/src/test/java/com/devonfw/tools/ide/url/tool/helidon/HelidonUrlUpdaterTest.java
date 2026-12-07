package com.devonfw.tools.ide.url.tool.helidon;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

/**
 * Test of {@link HelidonUrlUpdater}.
 */
class HelidonUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link HelidonUrlUpdater} for the creation of download URLs and checksums.
   */
  @Test
  void testHelidonUrlUpdater() {
    // arrange
    stubFor(get(urlMatching("/io/helidon/build-tools/cli/helidon-cli-impl/maven-metadata.xml"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("HelidonUrlUpdater")
                .resolve("helidon-cli-impl-maven-metadata.xml"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/io/helidon/build-tools/cli/helidon-cli-impl/.*\\.zip"))
        .willReturn(aResponse()
            .withStatus(200)
            .withHeader("Content-Type", "application/zip")
            .withBody(DOWNLOAD_CONTENT)));

    HelidonUrlUpdater updater = new HelidonUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl(), getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    // the distribution is a single OS-agnostic zip, so a generic "urls" file is expected (not per-OS files)
    Path helidonEditionDir = getTempDir().resolve("helidon").resolve("helidon");
    assertUrlVersionAgnostic(helidonEditionDir.resolve("4.0.30"));
    assertUrlVersionAgnostic(helidonEditionDir.resolve("4.0.0"));

    assertThat(helidonEditionDir.resolve("4.0.30").resolve("urls"))
        .content()
        .contains(getWmRuntimeInfo().getHttpBaseUrl() + "/io/helidon/build-tools/cli/helidon-cli-impl/4.0.30/helidon-cli-impl-4.0.30.zip");

    // only the 4.x line is tracked, older lines are filtered out
    assertThat(helidonEditionDir.resolve("3.0.6")).doesNotExist();
    assertThat(helidonEditionDir.resolve("2.3.3")).doesNotExist();
  }
}
