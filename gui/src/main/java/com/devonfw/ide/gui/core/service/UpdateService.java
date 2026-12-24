package com.devonfw.ide.gui.core.service;

import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.migration.IdeMigrator;
import com.devonfw.tools.ide.version.VersionIdentifier;

/**
 * Service to determine if the settings of the currently selected project need updating ({@code ide update}). In contrast to {@link UpgradeService} this is
 * project-specific, so the answer may change with the project selected in the navigation panel.
 * <p>
 * This service only provides the data. To run the update use the {@link CommandletService}.
 */
public class UpdateService {

  private static final Logger LOG = LoggerFactory.getLogger(UpdateService.class);

  private final GuiStateManager guiStateManager;

  private volatile boolean updateAvailable;

  /**
   * @param guiStateManager the app-wide selection and context holder to read the currently selected project from.
   */
  public UpdateService(GuiStateManager guiStateManager) {

    this.guiStateManager = Objects.requireNonNull(guiStateManager);
  }

  /**
   * Checks if the settings of the currently selected project need updating and remembers the result for {@link #isUpdateAvailable()}. This is a blocking call
   * that reads the git repository of the settings, so it must not be called on the JavaFX application thread.
   *
   * @return {@code true} if the settings need updating, {@code false} if no project is selected, there is no settings repository or this cannot be determined.
   */
  public boolean checkForUpdate() {

    this.updateAvailable = hasProject() && determineUpdateAvailable();
    return this.updateAvailable;
  }

  /**
   * @return {@code true} if the last {@link #checkForUpdate()} determined that the settings need updating, {@code false} otherwise.
   */
  public boolean isUpdateAvailable() {

    return this.updateAvailable;
  }

  /**
   * Determines if an update of the project provided by the {@link #contextProvider provider} is required. Only called when a project is selected.
   *
   * @return {@code true} if the settings or the project itself require an update, {@code false} otherwise.
   */
  private boolean determineUpdateAvailable() {

    boolean settingsUpdateRequired = false;
    try {
      settingsUpdateRequired = determineSettingsUpdateRequired();
    } catch (RuntimeException e) {
      LOG.debug("Failed to check if the settings require an update.", e);
    }

    boolean migrationRequired = false;
    try {
      migrationRequired = determineMigrationRequired();
    } catch (RuntimeException e) {
      LOG.debug("Failed to check if the project requires a migration.", e);
    }

    return settingsUpdateRequired || migrationRequired;
  }

  /**
   * Determines if the settings repository of the currently selected project is behind its remote, using the very same evaluation as {@code ide status} so the
   * update is offered exactly when the CLI asks for {@code ide update}.
   *
   * @return {@code true} if the settings are not up-to-date, {@code false} otherwise.
   */
  protected boolean determineSettingsUpdateRequired() {

    return (getCurrentContext().evaluateSettingsUpdateStatus() == IdeContext.SettingsUpdateState.OUTDATED);
  }

  /**
   * Determines if the project requires a migration to a newer version of IDEasy, independent of its settings repository.
   *
   * @return {@code true} if the project version is below the version the migrations target, {@code false} otherwise.
   */
  protected boolean determineMigrationRequired() {

    IdeContext context = getCurrentContext();
    VersionIdentifier projectVersion = context.getProjectVersion();
    VersionIdentifier targetVersion = new IdeMigrator().getTargetVersion();
    return projectVersion.isLess(targetVersion);
  }

  /**
   * @return {@code true} if a project is selected, {@code false} if the only available context is IDE_ROOT alone.
   */
  protected boolean hasProject() {

    IdeContext context = getCurrentContext();
    return (context != null) && (context.getIdeHome() != null);
  }

  /**
   * @return the context of the currently selected project. It is read on every {@link #checkForUpdate()} because the user may switch the project in the
   *     meantime.
   */
  private IdeContext getCurrentContext() {

    return this.guiStateManager.getCurrentContext();
  }
}
