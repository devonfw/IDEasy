package com.devonfw.tools.ide.url.tool.pgadmin;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

/**
 * Test of {@link PgAdminUrlUpdater}.
 */
class PgAdminUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Integration test for PgAdminUrlUpdater: verifies that update creates expected files for PgAdmin versions.
   */
  @Test
  void testPgAdminUrlUpdaterCreatesDownloadUrlsAndChecksums() {
    // arrange
    stubFor(get(urlMatching("/ftp/pgadmin/pgadmin4/")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("PgAdminUrlUpdater").resolve("index.html"), getWmRuntimeInfo()))));
    stubFor(
        any(urlMatching("/pub/pgadmin/pgadmin4/v[0-9.]+/(windows|macos)/pgadmin4-[0-9.]+(\\.exe|-x64\\.exe|\\.dmg|-arm64\\.dmg|-x86_64\\.dmg)"))
            .willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));

    PgAdminUrlUpdater updater = new PgAdminUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());
    // act
    update(updater);

    // assert
    Path pgadminEditionPath = getTempDir().resolve("pgadmin").resolve("pgadmin");
    assertUrlVersion(pgadminEditionPath.resolve("9.6"), List.of("windows_x64", "mac_x64", "mac_arm64"));
    for (String version : new String[] { "2.1", "1.6" }) {
      Path pgadminVersionPath = pgadminEditionPath.resolve(version);
      assertUrlVersion(pgadminVersionPath, List.of("windows_x64", "mac_x64"));
    }
  }
}
