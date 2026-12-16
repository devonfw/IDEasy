package com.devonfw.tools.ide.url.tool.jq;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;

class JqUrlUpdaterTest extends AbstractUrlUpdaterTest {

  /**
   * Test of {@link JqUrlUpdater} for the creation of download URLs and checksums for all platform/architecture combinations.
   */
  @Test
  void testJqUrlUpdater() {

    // arrange
    stubFor(get(urlEqualTo("/repos/jqlang/jq/releases?per_page=50&page=1")).willReturn(aResponse().withStatus(200)
        .withBody(readAndResolve(PATH_INTEGRATION_TEST.resolve("JqUrlUpdater").resolve("jq-releases.json"), getWmRuntimeInfo()))));

    stubFor(any(urlMatching("/jqlang/jq/releases/download/[^/]*/jq.*"))
        .willReturn(aResponse().withStatus(200).withBody(DOWNLOAD_CONTENT)));
    JqUrlUpdater updater = new JqUrlUpdater(getWmRuntimeInfo().getHttpBaseUrl());

    // act
    update(updater);

    // assert
    Path jqDir = getTempDir().resolve("jq").resolve("jq");
    assertUrlVersionOsArch(jqDir.resolve("1.8.2"));
    assertThat(jqDir.resolve("1.8.1")).doesNotExist();
  }

  /**
   * Test of {@link JqUrlUpdater#mapVersion(String)}: locks in that the spaced {@code "jq "} release-name prefix (and any surrounding whitespace) is stripped
   * before the base mapping, so a future reader does not "fix" it to a hyphen. The minimum-version gate (1.8.2) is applied when the version is added, not here,
   * so a below-cutoff version such as {@code jq 1.8.1} still maps to {@code 1.8.1}.
   */
  @Test
  void testJqUrlUpdaterMapVersion() {

    JqUrlUpdater updater = new JqUrlUpdater();

    // the spaced release name is normalized to the plain version (this is the "jq " prefix)
    assertThat(updater.mapVersion("jq 1.8.2")).isEqualTo("1.8.2");
    // surrounding whitespace is trimmed before the base mapping
    assertThat(updater.mapVersion("  jq 1.8.2  ")).isEqualTo("1.8.2");
    // a version that already carries no prefix is returned unchanged
    assertThat(updater.mapVersion("1.8.2")).isEqualTo("1.8.2");
    // a hyphenated pre-release is stripped of the prefix and then filtered out by the base mapping
    assertThat(updater.mapVersion("jq 1.9-rc1")).isNull();
  }
}
