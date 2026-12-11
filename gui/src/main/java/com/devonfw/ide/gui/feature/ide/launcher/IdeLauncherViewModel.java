package com.devonfw.ide.gui.feature.ide.launcher;

import java.nio.file.Path;

import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.concurrent.Service;
import javafx.concurrent.Task;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.ide.gui.core.context.GuiContextChangeListener;
import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.service.CommandletService;
import com.devonfw.ide.gui.core.tab.TabViewModel;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.context.IdeContext.SettingsUpdateState;

/**
 * View model of the IDE launcher tab. It exposes the state that drives the launcher buttons, which stay disabled until a project/workspace is selected.
 */
public class IdeLauncherViewModel extends TabViewModel {

  private static final Logger LOG = LoggerFactory.getLogger(IdeLauncherViewModel.class);

  private final CommandletService commandletService;

  private final BooleanProperty isIdeButtonsDisabledProperty = new SimpleBooleanProperty();
  private final BooleanProperty updating = new SimpleBooleanProperty();
  private final SimpleObjectProperty<RecentIde> recentIde = new SimpleObjectProperty<>();
  private final GuiContextChangeListener contextListener = _ -> {
    this.recentIde.set(null);
    refresh();
  };
  private final Service<Boolean> settingsCheck = new Service<>() {
    @Override
    protected Task<Boolean> createTask() {
      IdeContext context = guiStateManager.getCurrentContext();
      return new Task<>() {
        @Override
        protected Boolean call() {
          RecentIde recent = RecentIde.find(context);
          Platform.runLater(() -> {
            if (!isCancelled() && (guiStateManager.getCurrentContext() == context)) {
              recentIde.set(recent);
            }
          });
          SettingsUpdateState status = context.evaluateSettingsUpdateStatus();
          if (status == SettingsUpdateState.UP_TO_DATE) {
            Path settings = context.getSettingsGitRepository();
            if (context.getGitContext().fetchIfNeeded(settings)) {
              status = context.evaluateSettingsUpdateStatus();
            }
          }
          return status == SettingsUpdateState.OUTDATED;
        }
      };
    }
  };

  private boolean selected;

  /**
   * Creates the view model.
   *
   * @param guiStateManager the app-wide selection and context holder.
   */
  public IdeLauncherViewModel(GuiStateManager guiStateManager) {
    super(guiStateManager);
    this.commandletService = guiStateManager.getCommandletService();

    this.isIdeButtonsDisabledProperty.bind(guiStateManager.workspaceSelectedProperty().not());
    this.settingsCheck.setOnFailed(_ -> LOG.warn("Could not check for project settings updates", this.settingsCheck.getException()));
  }

  @Override
  public String getTabTitleKey() {
    return "tab.ide_launcher";
  }

  void setSelected(boolean selected) {
    this.selected = selected;
    if (selected) {
      this.guiStateManager.addGuiContextChangeListener(this.contextListener);
      refresh();
    } else {
      this.guiStateManager.removeGuiContextChangeListener(this.contextListener);
      this.settingsCheck.cancel();
      this.recentIde.set(null);
    }
  }

  private void refresh() {

    if (this.selected && this.guiStateManager.isWorkspaceSelected()) {
      this.settingsCheck.restart();
    }
  }

  void updateProject() {
    this.updating.set(true);
    this.commandletService.runCommandlet("update", () -> {
      this.updating.set(false);
      refresh();
    });
  }

  void configureRecentIde() {
    this.guiStateManager.getTabFactory().openToolConfigTab(this.recentIde.get().name());
  }

  /**
   * Runs the given IDE commandlet in the currently selected project/workspace context.
   *
   * @param commandlet the commandlet (IDE) to start.
   */
  public void runCommandlet(String commandlet) {
    this.commandletService.runCommandlet(commandlet, this::refresh);
  }

  ReadOnlyObjectProperty<RecentIde> recentIdeProperty() {
    return this.recentIde;
  }

  ReadOnlyStringProperty projectNameProperty() {
    return this.guiStateManager.selectedProjectProperty();
  }

  ReadOnlyObjectProperty<Boolean> updateAvailableProperty() {
    return this.settingsCheck.valueProperty();
  }

  BooleanProperty updatingProperty() {
    return this.updating;
  }

  public BooleanProperty isIdeButtonsDisabledProperty() {
    return this.isIdeButtonsDisabledProperty;
  }
}
