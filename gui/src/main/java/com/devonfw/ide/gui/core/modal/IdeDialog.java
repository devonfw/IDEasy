package com.devonfw.ide.gui.core.modal;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Stage;

import com.devonfw.ide.gui.App;
import com.devonfw.ide.gui.core.helper.FxHelper;

/**
 * Custom Alert class for IDEasy to allow interaction via the CLIs questions/modals/selections.
 */
public class IdeDialog extends Alert {

  /**
   * @param alertType the {@link AlertType} of the alert (e.g. INFORMATION, CONFIRMATION, etc.).
   */
  public IdeDialog(AlertType alertType) {

    super(alertType);
    setupDefaultProperties();
  }

  /**
   * @param alertType the {@link AlertType} of the alert (e.g. INFORMATION, CONFIRMATION, etc.).
   * @param message main message displayed in the dialoge
   * @param buttonTypes defines the different buttons that the alert displays.
   */
  public IdeDialog(AlertType alertType, String message, ButtonType... buttonTypes) {

    super(alertType, message, buttonTypes);
    setupDefaultProperties();
  }

  private void setupDefaultProperties() {

    setTitle("IDEasy");

    setOnShowing(event -> {
      Stage stage = (Stage) getDialogPane().getScene().getWindow();
      // the shared helper guards against a missing icon on the classpath, so showing a dialog can never crash the app
      FxHelper.addIconToStage(stage, App.ICON_PATH);
    });
  }
}
