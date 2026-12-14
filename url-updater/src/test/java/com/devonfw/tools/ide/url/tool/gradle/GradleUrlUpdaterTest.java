package com.devonfw.tools.ide.url.tool.gradle;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;
import com.devonfw.tools.ide.url.updater.JsonUrlUpdater;

class GradleUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link JsonUrlUpdater} for the creation of {@link GradleUrlUpdater} download URLs and checksums.
   */
  @Test
  void testGradleUrlUpdater() {
    // arrange
    stubFor(get(urlPathMatching("/repos/gradle/gradle/releases")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("GradleUrlUpdater").resolve("gradle-releases.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/distributions/gradle.*")).willReturn(aResponse().withStatus(200).withBody("aBody")));

    GradleUrlUpdater updater = new GradleUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path gradleDir = getTempDir().resolve("gradle").resolve("gradle");
    assertUrlVersion(gradleDir.resolve("9.4.0"), List.of(""));
    assertUrlVersion(gradleDir.resolve("9.3.1"), List.of(""));
  }

}
