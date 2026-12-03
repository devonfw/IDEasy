package com.devonfw.ide.gui.core.service;

import java.util.Optional;

import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.tool.IdeasyCommandlet;
import com.devonfw.tools.ide.url.model.file.json.ToolSecurity;
import com.devonfw.tools.ide.variable.IdeVariables;
import com.devonfw.tools.ide.version.IdeVersion;
import com.devonfw.tools.ide.version.VersionIdentifier;

/**
 * Service to determine if an upgrade of IDEasy itself is available ({@code ide upgrade}). This is independent of any project.
 * <p>
 * This service only provides the data. To run the upgrade use the {@link CommandletService}.
 */
public class UpgradeService {

  private final IdeContext context;

  private volatile AvailableUpgrade availableUpgrade;

  /**
   * @param context the {@link IdeContext} used to access the version and security information.
   */
  public UpgradeService(IdeContext context) {

    this.context = context;
  }

  /**
   * Checks for an upgrade and remembers the result for {@link #getAvailableUpgrade()}. This is a blocking call that may access the network, so it must not be
   * called on the JavaFX application thread.
   *
   * @return {@code true} if an upgrade is available, {@code false} if IDEasy is up-to-date or this cannot be determined (offline or local development build).
   */
  public boolean checkForUpgrade() {

    this.availableUpgrade = determineUpgrade();
    return (this.availableUpgrade != null);
  }

  /**
   * @return the details of the {@link AvailableUpgrade} found by the last {@link #checkForUpgrade() check} or {@link Optional#empty() empty} if there is none.
   */
  public Optional<AvailableUpgrade> getAvailableUpgrade() {

    return Optional.ofNullable(this.availableUpgrade);
  }

  private AvailableUpgrade determineUpgrade() {

    if (IdeVersion.isUndefined()) {
      return null; // local development without a real version to compare
    }
    IdeasyCommandlet ideasy = newIdeasyCommandlet();
    if (!ideasy.checkIfUpdateIsAvailable()) {
      return null;
    }
    VersionIdentifier latestVersion = ideasy.getLatestVersion();
    ToolSecurity security = this.context.getDefaultToolRepository().findSecurity(IdeasyCommandlet.TOOL_NAME, ideasy.getConfiguredEdition());
    double minSeverity = IdeVariables.CVE_MIN_SEVERITY.get(this.context);
    return AvailableUpgrade.of(IdeVersion.getVersionIdentifier(), latestVersion, security, this.context.getSystemInfo().getOs(), minSeverity);
  }

  /**
   * @return the new {@link IdeasyCommandlet} used to determine the versions.
   */
  protected IdeasyCommandlet newIdeasyCommandlet() {

    return new IdeasyCommandlet(this.context, null);
  }
}
