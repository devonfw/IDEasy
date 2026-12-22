package com.devonfw.ide.gui.feature.home;

import javafx.scene.control.Tab;

import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.event.TabChangeEvent;
import com.devonfw.ide.gui.core.tab.TabComponent;
import com.devonfw.ide.gui.core.tab.TabView;

/**
 * Permanent tab of the main window that holds the navigation buttons to the other tabs. It cannot be closed.
 */
public class HomeTab extends TabComponent<HomeViewModel> {

  private final String tabTitleKey = "tab.home";

  /**
   * Creates the home tab.
   *
   * @param guiStateManager the app-wide selection and context holder.
   */
  public HomeTab(GuiStateManager guiStateManager) {
    super(guiStateManager);
  }

  @Override
  public TabView createTab() {
    this.viewModel = new HomeViewModel(this.guiStateManager);
    this.view = new HomeView(this.viewModel, this.nlsService);
    this.tab = new Tab(this.nlsService.get(this.tabTitleKey), this.view);
    this.tab.setUserData(this.tabTitleKey);
    this.tab.setClosable(false);

    return this.view;
  }

  @Override
  public TabChangeEvent createTabChangeEvent() {
    createTab();
    return new TabChangeEvent(this.tab);
  }

  @Override
  public String getTabTitleKey() {
    return this.tabTitleKey;
  }

  @Override
  public TabView getView() {
    return this.view;
  }

  @Override
  public HomeViewModel getViewModel() {
    return this.viewModel;
  }

}
