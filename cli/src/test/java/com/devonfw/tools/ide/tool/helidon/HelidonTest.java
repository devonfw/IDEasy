package com.devonfw.tools.ide.tool.helidon;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.io.WindowsSymlinkTestHelper;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;

/**
 * Test of {@link Helidon}.
 */
@WireMockTest
public class HelidonTest extends AbstractIdeContextTest {

  private static final String HELIDON_PROJECT = "helidon";

  private static final String HELIDON_VERSION = "4.0.31";

  @Test
  void testHelidonInstallSucceedsViaHttpDownload(WireMockRuntimeInfo wireMockRuntimeInfo) {

    WindowsSymlinkTestHelper.assumeSymlinksSupported();

    // arrange
    IdeTestContext context = newContext(HELIDON_PROJECT, wireMockRuntimeInfo);
    Helidon helidon = new Helidon(context);

    // act
    helidon.install();

    // assert
    assertInstalled(context);
  }

  @Test
  void testHelidonRunInstallsAndPassesArguments(WireMockRuntimeInfo wireMockRuntimeInfo) {

    WindowsSymlinkTestHelper.assumeSymlinksSupported();

    // arrange
    IdeTestContext context = newContext(HELIDON_PROJECT, wireMockRuntimeInfo);
    Helidon helidon = new Helidon(context);
    helidon.arguments.addValue("init");

    // act
    helidon.run();

    // assert
    assertInstalled(context);
    assertThat(context).logAtInfo().hasMessageContaining("helidon init");
  }

  private void assertInstalled(IdeTestContext context) {

    assertThat(context.getSoftwarePath().resolve("helidon/bin/helidon")).exists();
    assertThat(context.getSoftwarePath().resolve("helidon/.ide.software.version")).exists().hasContent(HELIDON_VERSION);
    assertThat(context).logAtSuccess().hasMessageContaining("Successfully installed helidon in version " + HELIDON_VERSION);
  }
}
