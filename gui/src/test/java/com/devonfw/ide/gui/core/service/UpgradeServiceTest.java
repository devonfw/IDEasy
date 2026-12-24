package com.devonfw.ide.gui.core.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.tool.IdeasyCommandlet;
import com.devonfw.tools.ide.version.IdeVersion;
import com.devonfw.tools.ide.version.VersionIdentifier;

/**
 * Test of {@link UpgradeService}.
 */
class UpgradeServiceTest extends AbstractIdeContextTest {

  private static final String INSTALLED = "2026.01.001";

  private static final String LATEST = "2026.02.001";

  @AfterEach
  void resetVersion() {

    IdeVersion.setSnapshotVersionForTesting();
  }

  private UpgradeService newService(boolean upgradeAvailable) {

    IdeTestContext context = newContext("testProject", "project-0");
    return new UpgradeService(context) {
      @Override
      protected IdeasyCommandlet newIdeasyCommandlet() {

        return new IdeasyCommandlet(context, null) {
          @Override
          public boolean checkIfUpdateIsAvailable() {

            return upgradeAvailable;
          }

          @Override
          public VersionIdentifier getLatestVersion() {

            return VersionIdentifier.ofRequired(LATEST);
          }
        };
      }
    };
  }

  @Test
  void testNoUpgradeAvailable() {

    // arrange
    IdeVersion.setMockVersionForTesting(INSTALLED);
    UpgradeService service = newService(false);

    // act
    boolean available = service.checkForUpgrade();

    // assert
    assertThat(available).isFalse();
    assertThat(service.getAvailableUpgrade()).isEmpty();
  }

  /** IDEasy has no security data in ide-urls, so like in the CLI no CVEs are found. */
  @Test
  void testUpgradeAvailableProvidesDetailsAfterCheck() {

    // arrange
    IdeVersion.setMockVersionForTesting(INSTALLED);
    UpgradeService service = newService(true);

    // act
    service.checkForUpgrade();

    // assert
    AvailableUpgrade upgrade = service.getAvailableUpgrade().orElseThrow();
    assertThat(upgrade.installedVersion()).isEqualTo(VersionIdentifier.ofRequired(INSTALLED));
    assertThat(upgrade.latestVersion()).isEqualTo(VersionIdentifier.ofRequired(LATEST));
    assertThat(upgrade.hasCves()).isFalse();
  }

  /** A local development run has no real version to compare, so nothing may be offered even if the check would claim so. */
  @Test
  void testUndefinedVersionNeverOffersUpgrade() {

    // arrange
    UpgradeService service = newService(true);

    // act
    boolean available = service.checkForUpgrade();

    // assert
    assertThat(available).isFalse();
    assertThat(service.getAvailableUpgrade()).isEmpty();
  }
}
