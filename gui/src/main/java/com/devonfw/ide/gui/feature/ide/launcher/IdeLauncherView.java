package com.devonfw.ide.gui.feature.ide.launcher;

import java.net.URL;
import java.text.MessageFormat;
import java.time.Duration;
import java.time.Instant;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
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
  private VBox updateCard;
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
    this.updateCard.visibleProperty().bind(this.viewModel.updateAvailable());
    this.updateButton.disableProperty().bind(this.viewModel.updatingProperty());
    this.quickstart.visibleProperty().bind(this.viewModel.isIdeButtonsDisabledProperty().not()
        .and(this.recentCard.visibleProperty().or(this.updateCard.visibleProperty())));
    this.quickstart.managedProperty().bind(this.quickstart.visibleProperty());
    this.recentCard.managedProperty().bind(this.recentCard.visibleProperty());
    this.updateCard.managedProperty().bind(this.updateCard.visibleProperty());

    this.viewModel.recentIdeProperty().addListener((_, _, ide) -> {
      if (ide != null) {
        this.recentName.setText(displayName(ide.name()));
        this.recentIcon.setImage(icon(ide.name()));
        this.recentIcon.setManaged(this.recentIcon.getImage() != null);
        showLastUsed();
      }
    });
    Timeline clock = new Timeline(new KeyFrame(javafx.util.Duration.minutes(1), _ -> showLastUsed()));
    clock.setCycleCount(Timeline.INDEFINITE);
    this.sceneProperty().addListener((_, _, scene) -> {
      if (scene == null) {
        clock.stop();
      } else {
        clock.play();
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

  private void showLastUsed() {
    RecentIde recent = this.viewModel.recentIdeProperty().get();
    if (recent == null) {
      return;
    }
    Duration age = Duration.between(recent.lastUsed(), Instant.now());
    if (age.toMinutes() < 1) {
      this.lastUsed.setText(this.nlsService.get("launcher.last_used.now"));
    } else if (age.toHours() < 1) {
      this.lastUsed.setText(format("launcher.last_used.minutes", age.toMinutes()));
    } else if (age.toDays() < 1) {
      this.lastUsed.setText(format("launcher.last_used.hours", age.toHours()));
    } else {
      this.lastUsed.setText(format("launcher.last_used.days", age.toDays()));
    }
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
