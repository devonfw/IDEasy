package com.devonfw.ide.gui.feature.home;

import javafx.fxml.FXML;
import javafx.scene.control.Button;

import com.devonfw.ide.gui.core.service.NlsService;
import com.devonfw.ide.gui.core.tab.TabView;

/**
 * View for the home tab.
 */
public class HomeView extends TabView {

  @FXML
  private Button homeOpenLauncherButton;

  @FXML
  private Button homeOpenToolConfigButton;

  private final HomeViewModel viewModel;

  /**
   * Creates the home view and loads its FXML.
   *
   * @param viewModel the view model of the home tab.
   * @param nlsService the localization service.
   */
  public HomeView(HomeViewModel viewModel, NlsService nlsService) {
    this.viewModel = viewModel;
    loadFxml("Home.fxml", nlsService);
  }

  @FXML
  private void initialize() {

    this.homeOpenLauncherButton.setOnAction(_ -> this.viewModel.openLauncherTab());
    this.homeOpenToolConfigButton.disableProperty().bind(this.viewModel.toolConfigDisabledProperty());
    this.homeOpenToolConfigButton.setOnAction(_ -> this.viewModel.openToolConfigTab());
  }

}
