package com.devonfw.ide.gui.core.mainwindow.navigation;

import java.io.FileNotFoundException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.control.Alert.AlertType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.event.CommandletFinishedEvent;
import com.devonfw.ide.gui.core.helper.FxHelper;
import com.devonfw.ide.gui.core.helper.combobox.ComboBoxViewModel;
import com.devonfw.ide.gui.core.modal.IdeDialog;
import com.devonfw.ide.gui.core.service.NlsService;
import com.devonfw.ide.gui.core.service.UpgradeService;

public class NavigationPanelViewModel {

  private static final Logger LOG = LoggerFactory.getLogger(NavigationPanelViewModel.class);

  private final ComboBoxViewModel<String> projectsViewModel = new ComboBoxViewModel<>();

  private final ComboBoxViewModel<String> workspacesViewModel = new ComboBoxViewModel<>();

  private final ComboBoxViewModel<String> languagesViewModel = new ComboBoxViewModel<>();

  private final Map<String, Locale> languageMap = new LinkedHashMap<>();

  private final GuiStateManager guiStateManager;

  private final NlsService nlsService;

  private final UpgradeService upgradeService;

  private final BooleanProperty upgradeAvailable = new SimpleBooleanProperty(false);

  private static final String UPGRADE = "upgrade";

  public NavigationPanelViewModel(GuiStateManager guiStateManager) {
    this(guiStateManager, guiStateManager.getUpgradeService());
  }

  /**
   * @param guiStateManager the {@link GuiStateManager}.
   * @param upgradeService the {@link UpgradeService} to use.
   */
  public NavigationPanelViewModel(GuiStateManager guiStateManager, UpgradeService upgradeService) {
    this.guiStateManager = guiStateManager;
    this.nlsService = guiStateManager.getNlsService();
    this.upgradeService = upgradeService;
    // once IDEasy has been upgraded there is nothing left to offer
    hideOnSuccessfulCommandlet(UPGRADE, this.upgradeAvailable);

    initProjectsComboBox();
    initLanguageComboBox();
  }

  /**
   * Checks for an upgrade of IDEasy in the background and updates {@link #upgradeAvailableProperty()} when done.
   */
  public void checkForUpgrade() {

    Thread thread = new Thread(this::doCheckForUpgrade, "ide-gui-upgrade-check");
    thread.setDaemon(true);
    thread.start();
  }

  /**
   * Blocking part of {@link #checkForUpgrade()}. A failure is only logged: not being able to offer an upgrade (e.g. network trouble) is no reason to bother the
   * user.
   */
  void doCheckForUpgrade() {

    try {
      boolean available = this.upgradeService.checkForUpgrade();
      FxHelper.runFxSafe(() -> this.upgradeAvailable.set(available));
    } catch (RuntimeException e) {
      LOG.warn("Failed to check for an upgrade of IDEasy.", e);
    }
  }

  /**
   * @return the property telling if an upgrade of IDEasy is available.
   */
  public ReadOnlyBooleanProperty upgradeAvailableProperty() {
    return this.upgradeAvailable;
  }

  /**
   * Hides the given indicator as soon as the given commandlet has finished successfully.
   *
   * @param commandlet the name of the commandlet to watch (e.g. {@code upgrade}).
   * @param indicator the property that hides the indicator.
   */
  private void hideOnSuccessfulCommandlet(String commandlet, BooleanProperty indicator) {

    this.guiStateManager.getEventBus().addListener(CommandletFinishedEvent.class, event -> {
      if (commandlet.equals(event.commandlet()) && event.success()) {
        FxHelper.runFxSafe(() -> indicator.set(false));
      }
    });
  }

  private void initProjectsComboBox() {
    this.projectsViewModel.getItems().clear();
    this.projectsViewModel.getItems().addAll(this.guiStateManager.getProjectNames());
  }

  public void populateWorkspaceComboBox() {

    List<String> loadedWorkspaces = loadWorkspaces(this.projectsViewModel.getSelectedItem().orElse(null));

    this.workspacesViewModel.clearSelection();
    this.workspacesViewModel.getItems().clear();
    this.workspacesViewModel.getItems().addAll(loadedWorkspaces);

    // Default to the "main" workspace when it exists.
    if (loadedWorkspaces.contains(GuiStateManager.DEFAULT_WORKSPACE)) {
      this.workspacesViewModel.select(GuiStateManager.DEFAULT_WORKSPACE);
    }
  }

  private List<String> loadWorkspaces(String project) {

    return this.guiStateManager.getWorkspaceNames(project);
  }

  private void initLanguageComboBox() {

    this.languageMap.clear();
    this.languagesViewModel.getItems().clear();

    for (Locale locale : this.nlsService.getAvailableLocales()) {
      String displayName = this.nlsService.getLanguageDisplayName(locale);
      this.languageMap.put(displayName, locale);
    }

    this.languagesViewModel.getItems().addAll(this.languageMap.keySet());
    //initial value
    this.languagesViewModel.select(resolveLanguageSelection(this.nlsService.getLocale()));
  }

  private String resolveLanguageSelection(Locale currentLocale) {

    if (currentLocale == null) {
      return this.languageMap.keySet().stream().findFirst().orElse(null);
    }

    String languageMatch = null;

    for (Map.Entry<String, Locale> entry : this.languageMap.entrySet()) {
      Locale entryLocale = entry.getValue();
      // Exact language tag match takes priority
      if (entryLocale.toLanguageTag().equalsIgnoreCase(currentLocale.toLanguageTag())) {
        return entry.getKey();
      }
      // Track language-only match as fallback
      if (languageMatch == null) {
        if (entryLocale.getLanguage().equalsIgnoreCase(currentLocale.getLanguage())) {
          languageMatch = entry.getKey();
        }
      }
    }

    // Return language-only match if found, otherwise first available
    return languageMatch != null ? languageMatch : this.languageMap.keySet().stream().findFirst().orElse(null);
  }

  public void updateContext() {

    String project = this.projectsViewModel.getSelectedItem().orElse(null);
    String workspace = this.workspacesViewModel.getSelectedItem().orElse(null);

    if (project == null || workspace == null) {
      this.guiStateManager.workspaceSelectedProperty().set(false);
      return;
    }

    try {
      this.guiStateManager.switchContext(project, workspace);
    } catch (FileNotFoundException e) {
      IdeDialog errorDialog = new IdeDialog(AlertType.ERROR, e.getMessage());
      errorDialog.showAndWait();
    }
  }

  public ComboBoxViewModel<String> getProjectsViewModel() {
    return projectsViewModel;
  }

  public ComboBoxViewModel<String> getWorkspacesViewModel() {
    return workspacesViewModel;
  }

  public ComboBoxViewModel<String> getLanguagesViewModel() {
    return languagesViewModel;
  }

}
