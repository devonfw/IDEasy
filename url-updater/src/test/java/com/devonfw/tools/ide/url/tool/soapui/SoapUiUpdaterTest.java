package com.devonfw.tools.ide.url.tool.soapui;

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
 * Tests for (@link SoapUiUrlUpdater}.
 */
public class SoapUiUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link SoapUiUrlUpdater} creating the per-OS/arch download URLs and checksums.
   */
  @Test
  void testSoapUiUrlUpdater() {

    //arrange
    stubFor(get(urlPathMatching("/repos/SmartBear/soapui/releases"))
        .willReturn(aResponse().withStatus(200).withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("SoapUiUpdater")
            .resolve("soapui-releases.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/soapuios/.*/SoapUI-.*-(windows-bin\\.zip|linux-bin\\.tar\\.gz|mac-x64-bin\\.zip|mac-arm64-bin\\.zip)"))
        .willReturn(aResponse().withStatus(200).withBody("aBody")));

    SoapUiUrlUpdater updater = new SoapUiUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    //act
    update(updater);

    //assert
    Path soapUiVersionDir = getTempDir().resolve("soapui").resolve("soapui");
    assertUrlVersionOsX64MacArm(soapUiVersionDir.resolve("5.10.0"));
    assertUrlVersionOsX64MacArm(soapUiVersionDir.resolve("5.8.0"));
  }

}
