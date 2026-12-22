package com.devonfw.ide.gui.feature.home;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;

import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.tab.TabViewModel;

/**
 * View model of the home tab. It opens the other tabs and exposes whether the tool configuration can be opened.
 */
public class HomeViewModel extends TabViewModel {

  private final BooleanProperty toolConfigDisabled = new SimpleBooleanProperty();

  /**
   * Creates the view model.
   *
   * @param guiStateManager the app-wide selection and context holder.
   */
  public HomeViewModel(GuiStateManager guiStateManager) {
    super(guiStateManager);
    // the tool configuration belongs to a project, so it can only be opened once a workspace is selected
    this.toolConfigDisabled.bind(this.guiStateManager.workspaceSelectedProperty().not());
  }

  @Override
  public String getTabTitleKey() {
    return "tab.home";
  }

  /**
   * @return the property that is {@code true} while no workspace is selected.
   */
  public BooleanProperty toolConfigDisabledProperty() {
    return this.toolConfigDisabled;
  }

  /**
   * Opens (or focuses) the IDE launcher tab.
   */
  public void openLauncherTab() {
    this.guiStateManager.getTabFactory().openLauncherTab();
  }

  /**
   * Opens (or focuses) the tool configuration tab.
   */
  public void openToolConfigTab() {
    this.guiStateManager.getTabFactory().openToolConfigTab();
  }

}
