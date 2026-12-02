package com.devonfw.ide.gui.core.service;

import java.util.List;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.os.OperatingSystem;
import com.devonfw.tools.ide.url.model.file.json.Cve;
import com.devonfw.tools.ide.url.model.file.json.ToolSecurity;
import com.devonfw.tools.ide.version.VersionIdentifier;
import com.devonfw.tools.ide.version.VersionRange;

/**
 * Test of {@link AvailableUpgrade}.
 */
class AvailableUpgradeTest extends Assertions {

  private static final VersionIdentifier INSTALLED = VersionIdentifier.ofRequired("2026.01.001");

  private static final VersionIdentifier LATEST = VersionIdentifier.ofRequired("2026.02.001");

  private static Cve cve(String id, double severity, String range) {

    return new Cve(id, severity, List.of(VersionRange.of(range)));
  }

  private static AvailableUpgrade upgrade(ToolSecurity security, double minSeverity) {

    return AvailableUpgrade.of(INSTALLED, LATEST, security, OperatingSystem.WINDOWS, minSeverity);
  }

  /** Without security data no CVE is found, just like the CLI reports "No CVEs found" during the upgrade. */
  @Test
  void testMissingSecurityDataIsNoCvesLikeInCli() {

    AvailableUpgrade upgrade = upgrade(ToolSecurity.getEmpty(), 0);

    assertThat(upgrade.hasCves()).isFalse();
    assertThat(upgrade.cves()).isEmpty();
  }

  /** Security data that does not affect the target version means that this version is known to be free of CVEs. */
  @Test
  void testCveOfOtherVersionIsNoCve() {

    ToolSecurity security = new ToolSecurity(List.of(cve("CVE-2020-0001", 9.0, "[2020.01.001,2020.12.001)")));

    AvailableUpgrade upgrade = upgrade(security, 0);

    assertThat(upgrade.hasCves()).isFalse();
    assertThat(upgrade.cves()).isEmpty();
  }

  /** CVEs are determined for the version we upgrade to and are listed with the most severe one first. */
  @Test
  void testCvesOfTargetVersionAreFoundAndSortedBySeverity() {

    ToolSecurity security = new ToolSecurity(List.of(cve("CVE-2026-0001", 4.5, "[2026.02.001,2026.03.001)"),
        cve("CVE-2026-0002", 9.1, "[2026.02.001,2026.03.001)")));

    AvailableUpgrade upgrade = upgrade(security, 0);

    assertThat(upgrade.hasCves()).isTrue();
    assertThat(upgrade.cves()).extracting(Cve::id).containsExactly("CVE-2026-0002", "CVE-2026-0001");
  }

  /** CVEs below the configured CVE_MIN_SEVERITY are ignored just like in the CLI. */
  @Test
  void testCveBelowMinSeverityIsIgnored() {

    ToolSecurity security = new ToolSecurity(List.of(cve("CVE-2026-0001", 3.0, "[2026.02.001,2026.03.001)")));

    assertThat(upgrade(security, 5.0).hasCves()).isFalse();
  }
}
