package com.devonfw.ide.gui.core.service;

import java.util.Comparator;
import java.util.List;

import com.devonfw.tools.ide.os.OperatingSystem;
import com.devonfw.tools.ide.url.model.file.json.Cve;
import com.devonfw.tools.ide.url.model.file.json.ToolSecurity;
import com.devonfw.tools.ide.version.VersionIdentifier;

/**
 * An upgrade of IDEasy that is available for installation.
 *
 * @param installedVersion the currently installed {@link VersionIdentifier version} of IDEasy.
 * @param latestVersion the {@link VersionIdentifier version} of IDEasy that an upgrade would install.
 * @param cves the {@link Cve}s affecting the {@code latestVersion}, most severe first. Like in the CLI this is empty if no security data exists for IDEasy.
 */
public record AvailableUpgrade(VersionIdentifier installedVersion, VersionIdentifier latestVersion, List<Cve> cves) {

  /**
   * @return {@code true} if at least one {@link Cve} affects the {@link #latestVersion()}, {@code false} otherwise.
   */
  public boolean hasCves() {

    return !this.cves.isEmpty();
  }

  /**
   * @param installedVersion the {@link #installedVersion()}.
   * @param latestVersion the {@link #latestVersion()}.
   * @param security the {@link ToolSecurity} of IDEasy. {@link ToolSecurity#getEmpty()} if no security data exists.
   * @param os the current {@link OperatingSystem}.
   * @param minSeverity the minimum severity for a {@link Cve} to be considered (see variable {@code CVE_MIN_SEVERITY}).
   * @return the according {@link AvailableUpgrade}.
   */
  public static AvailableUpgrade of(VersionIdentifier installedVersion, VersionIdentifier latestVersion, ToolSecurity security, OperatingSystem os,
      double minSeverity) {

    List<Cve> cves = security.findCves(latestVersion, os, minSeverity).getIssues().stream()
        .sorted(Comparator.comparingDouble(Cve::severity).reversed()).toList();
    return new AvailableUpgrade(installedVersion, latestVersion, cves);
  }
}
