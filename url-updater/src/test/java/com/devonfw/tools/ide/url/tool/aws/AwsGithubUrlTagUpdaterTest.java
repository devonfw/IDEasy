package com.devonfw.tools.ide.url.tool.aws;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;
import com.devonfw.tools.ide.url.updater.JsonUrlUpdater;

/**
 * Test of {@link AwsUrlUpdater}.
 */
class AwsGithubUrlTagUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link JsonUrlUpdater} for the creation of {@link AwsUrlUpdater} download URLs and checksums.
   */
  @Test
  void testAwsGithubUrlUpdater() {

    // arrange
    stubFor(get(urlPathMatching("/repos/.*")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("AwsUrlUpdater").resolve("github-tags.json"), getWmRuntimeInfo()))));

    stubFor(any(urlPathMatching("/download/.*")).willReturn(aResponse().withStatus(200).withBody("aBody")));

    AwsUrlUpdater updater = new AwsUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl() + "/download/", getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path awsEditionDir = getTempDir().resolve("aws").resolve("aws");
    for (String version : new String[] { "2.7.22", "2.7.23", "2.7.24" }) {
      assertUrlVersionOsX64(awsEditionDir.resolve(version));
    }
    verify(getRequestedFor(
        urlEqualTo("/repos/aws/aws-cli/tags?per_page=50&page=1")));
  }

}
