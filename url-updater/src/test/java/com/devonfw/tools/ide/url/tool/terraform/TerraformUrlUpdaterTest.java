package com.devonfw.tools.ide.url.tool.terraform;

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
 * Test of {@link TerraformUrlUpdater}.
 */
class TerraformUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Integration test for TerraformUrlUpdater: verifies that update creates expected files for Terraform versions.
   */
  @Test
  void testTerraformUrlUpdaterCreatesDownloadUrlsAndChecksums() {
    // arrange
    stubFor(get(urlPathMatching("/repos/hashicorp/terraform/tags")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("TerraformUrlUpdater").resolve("terraform-tags.json"), getWmRuntimeInfo()))));
    stubFor(
        any(urlMatching("/terraform/.*/terraform_.*_(linux|windows|darwin)_(amd|arm)64\\.zip")).willReturn(
            aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    TerraformUrlUpdater updater = new TerraformUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());
    // act
    update(updater);

    // assert
    Path terraformEditionPath = getTempDir().resolve("terraform").resolve("terraform");
    for (String version : new String[] { "1.5.0", "1.6.0" }) {
      Path terraformVersionPath = terraformEditionPath.resolve(version);
      assertUrlVersionOsX64MacArm(terraformVersionPath);
    }
  }
}
