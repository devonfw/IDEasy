package com.devonfw.ide.gui.core.helper;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.ide.gui.core.service.NlsService;

/**
 * Helper class containing tools for interacting with JavaFX
 */
public class FxHelper {

  private static final Logger LOG = LoggerFactory.getLogger(FxHelper.class);

  /** Guards that the missing-icon warning is logged at most once, no matter how many stages ask for the icon. */
  private static final AtomicBoolean ICON_MISSING_WARNED = new AtomicBoolean(false);

  /**
   * Adds the given icon to the icons of the given stage, but only if the icon is available on the classpath. The icon is a declared resource of the GUI module
   * and is normally present; the guard only keeps stages (and dialogs) from crashing when a hand-crafted classpath does not carry it. In that case a warning
   * is logged once and the stage simply stays without an icon.
   *
   * @param stage the stage whose icons should be extended.
   * @param iconPath the absolute classpath location of the icon, e.g. {@code /com/devonfw/ide/gui/assets/icon.png}.
   */
  public static void addIconToStage(Stage stage, String iconPath) {

    if (FxHelper.class.getResource(iconPath) == null) {
      if (!ICON_MISSING_WARNED.get()) {
        ICON_MISSING_WARNED.set(true);
        LOG.warn("Icon resource {} not found on the classpath, continuing without an icon. If you started the GUI from an IDE or with 'java -cp', rebuild"
            + " the project so the declared GUI resources are on the classpath.", iconPath);
      }
      return;
    }
    stage.getIcons().add(new Image(iconPath));
  }

  /**
   * Allows running operations on the Fx Application Thread, but only if the call is originating from the Fx Application Thread. Idea: Some tasks that are doing
   * (potentially heavy) background work might not originate from the Fx Application (UI) Thread but will still interact with javafx observable collections.
   *
   * @param runnable code to execute
   */
  public static void runFxSafe(Runnable runnable) {
    if (Platform.isFxApplicationThread()) {
      runnable.run();
    } else {
      Platform.runLater(runnable);
    }
  }

  /**
   * Runs the given task on a new daemon background thread and afterwards runs the given callback on the Fx Application Thread.
   *
   * @param task the work to execute in the background.
   * @param onFinished code to execute on the Fx Application Thread once {@code task} has completed.
   */
  public static void runInBackground(Runnable task, Runnable onFinished) {

    Thread thread = new Thread(() -> {
      task.run();
      Platform.runLater(onFinished);
    });
    thread.setDaemon(true);
    thread.start();
  }

  /// @param root root node
  /// @param selector id of node to be selected
  /// @param <T> inferred type of the node
  /// @return Node in inferred type
  @SuppressWarnings("unchecked")
  public static <T> T lookup(Parent root, String selector) {

    return (T) root.lookup(selector);
  }

  /**
   * Loads the given FXML file into the given root node, using the {@link NlsService}'s resource bundle to resolve the {@code %key} text.
   *
   * @param fxmlName the FXML file name, resolved relative to the root node's class.
   * @param nlsService the localization service whose resource bundle resolves the text keys.
   * @param root the node that is both the FXML root and its controller.
   */
  public static void loadFxml(String fxmlName, NlsService nlsService, Node root) {
    final FXMLLoader loader = new FXMLLoader(root.getClass().getResource(fxmlName));
    loader.setRoot(root);
    loader.setController(root);
    loader.setResources(nlsService.getResourceBundle());
    try {
      loader.load();
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }
}
