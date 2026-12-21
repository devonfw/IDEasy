package com.devonfw.tools.ide.url.tool.squirrelsql;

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

/**
 * Tests for {@link SquirrelSqlUrlUpdater}.
 */
class SquirrelSqlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link SquirrelSqlUrlUpdater} for the creation of {@link SquirrelSqlUrlUpdater} download URLs and checksums.
   */
  @Test
  void testSquirrelSqlUrlUpdater() {

    // arrange
    stubFor(get(urlPathMatching("/repos/squirrel-sql-client/squirrel-sql-stable-releases/releases"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("SquirrelSqlUpdater")
                .resolve("squirrel-sql-releases.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/squirrel-sql-client/squirrel-sql-stable-releases/releases/download/.*-a_plainzip/squirrelsql-.*-optional.zip"))
        .willReturn(aResponse()
            .withStatus(200)
            .withBody("aBody")));

    SquirrelSqlUrlUpdater updater = new SquirrelSqlUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path squirrelSqlDir = getTempDir().resolve("squirrel-sql").resolve("squirrel-sql");
    assertUrlVersion(squirrelSqlDir.resolve("5.1.0"), List.of(""));
    assertUrlVersion(squirrelSqlDir.resolve("4.4.0"), List.of(""));
  }
}
