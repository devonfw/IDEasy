package com.devonfw.ide.gui.core.helper;

import javafx.stage.Stage;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

import com.devonfw.ide.gui.UIBasedApplicationTest;

/**
 * Tests for the app icon loading of {@link FxHelper}.
 */
public class FxHelperTest extends UIBasedApplicationTest {

  /**
   * TestFX only starts the JavaFX toolkit through the application lifecycle, so the minimal start method just shows an empty stage.
   */
  @Override
  public void start(Stage stage) {

    stage.show();
  }

  /**
   * A classpath without the app icon must not abort: every stage that is given an icon silently stays without one. This used to be guarded only for the main
   * stage, while dialogs crashed with an {@link IllegalArgumentException} when shown.
   */
  @Test
  void testAddIconToStageWithoutIconOnClasspath() {

    interact(() -> {
      Stage stage = new Stage();
      try {
        FxHelper.addIconToStage(stage, "there/is/no/icon.png");
        Assertions.assertThat(stage.getIcons()).as("Stage without an icon on the classpath must stay without icons").isEmpty();
      } finally {
        stage.close();
      }
    });
  }

  /**
   * The app icon is a declared resource of this module, so it is on the classpath of these tests and must be added to the stage.
   */
  @Test
  void testAddIconToStageWithIconOnClasspath() {

    interact(() -> {
      Stage stage = new Stage();
      try {
        FxHelper.addIconToStage(stage, "/com/devonfw/ide/gui/assets/icon.png");
        Assertions.assertThat(stage.getIcons()).as("Stage must carry the app icon when the icon is on the classpath").hasSize(1);
      } finally {
        stage.close();
      }
    });
  }
}
