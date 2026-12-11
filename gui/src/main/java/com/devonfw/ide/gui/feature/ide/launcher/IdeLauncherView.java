package com.devonfw.ide.gui.feature.ide.launcher;

import java.net.URL;
import java.text.MessageFormat;
import java.time.Duration;
import java.time.Instant;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;

import com.devonfw.ide.gui.core.service.NlsService;
import com.devonfw.ide.gui.core.tab.TabView;

/**
 * View for the IDE launcher tab.
 */
public class IdeLauncherView extends TabView {

  @FXML
  private Button androidStudioOpen;

  @FXML
  private Button eclipseOpen;

  @FXML
  private Button intellijOpen;

  @FXML
  private Button vsCodeOpen;

  @FXML
  private VBox quickstart;
  @FXML
  private Label quickstartTitle;
  @FXML
  private VBox recentCard;
  @FXML
  private ImageView recentIcon;
  @FXML
  private Label recentName;
  @FXML
  private Label lastUsed;
  @FXML
  private Label updateHint;
  @FXML
  private Button updateButton;

  private final IdeLauncherViewModel viewModel;
  private final NlsService nlsService;

  /**
   * Creates the launcher view and loads its FXML.
   *
   * @param viewModel the view model of the launcher tab.
   * @param nlsService the localization service.
   */
  public IdeLauncherView(IdeLauncherViewModel viewModel, NlsService nlsService) {
    this.viewModel = viewModel;
    this.nlsService = nlsService;
    loadFxml("IdeLauncher.fxml", nlsService);
  }

  @FXML
  private void initialize() {

    this.androidStudioOpen.disableProperty().bind(this.viewModel.isIdeButtonsDisabledProperty());
    this.androidStudioOpen.setOnAction(_ -> this.viewModel.runCommandlet("android-studio"));
    this.eclipseOpen.disableProperty().bind(this.viewModel.isIdeButtonsDisabledProperty());
    this.eclipseOpen.setOnAction(_ -> this.viewModel.runCommandlet("eclipse"));
    this.intellijOpen.disableProperty().bind(this.viewModel.isIdeButtonsDisabledProperty());
    this.intellijOpen.setOnAction(_ -> this.viewModel.runCommandlet("intellij"));
    this.vsCodeOpen.disableProperty().bind(this.viewModel.isIdeButtonsDisabledProperty());
    this.vsCodeOpen.setOnAction(_ -> this.viewModel.runCommandlet("vscode"));

    this.quickstartTitle.textProperty().bind(this.viewModel.projectNameProperty().map(name -> format("launcher.quickstart", name)));
    this.recentCard.visibleProperty().bind(this.viewModel.recentIdeProperty().isNotNull());
    this.updateHint.visibleProperty().bind(this.viewModel.updateAvailableProperty().isEqualTo(Boolean.TRUE));
    this.updateButton.disableProperty().bind(this.viewModel.updatingProperty());
    this.quickstart.visibleProperty().bind(this.viewModel.isIdeButtonsDisabledProperty().not());
    this.quickstart.managedProperty().bind(this.quickstart.visibleProperty());
    this.recentCard.managedProperty().bind(this.recentCard.visibleProperty());
    this.updateHint.managedProperty().bind(this.updateHint.visibleProperty());

    this.viewModel.recentIdeProperty().addListener((_, _, ide) -> {
      if (ide != null) {
        this.recentName.setText(displayName(ide.name()));
        this.recentIcon.setImage(icon(ide.name()));
        this.recentIcon.setManaged(this.recentIcon.getImage() != null);
        this.lastUsed.setText(formatLastUsed(ide.lastUsed()));
      }
    });
  }

  private Image icon(String name) {
    String file = "android-studio".equals(name) ? "as" : name;
    URL url = getClass().getResource("/com/devonfw/ide/gui/assets/" + file + ".png");
    return url == null ? null : new Image(url.toExternalForm());
  }

  private String displayName(String name) {
    String key = "launcher.ide." + name;
    return this.nlsService.getResourceBundle().containsKey(key) ? this.nlsService.get(key) : name;
  }

  private String formatLastUsed(Instant lastLaunch) {
    Duration age = Duration.between(lastLaunch, Instant.now());
    if (age.toMinutes() < 1) {
      return this.nlsService.get("launcher.last_used.now");
    } else if (age.toHours() < 1) {
      return format("launcher.last_used.minutes", age.toMinutes());
    } else if (age.toDays() < 1) {
      return format("launcher.last_used.hours", age.toHours());
    }
    return format("launcher.last_used.days", age.toDays());
  }

  private String format(String key, Object value) {
    return new MessageFormat(this.nlsService.get(key), this.nlsService.getLocale()).format(new Object[] { value });
  }

  @FXML
  private void configureRecent() {
    this.viewModel.configureRecentIde();
  }

  @FXML
  private void runRecent() {
    this.viewModel.runCommandlet(this.viewModel.recentIdeProperty().get().name());
  }

  @FXML
  private void updateProject() {
    this.viewModel.updateProject();
  }
}
