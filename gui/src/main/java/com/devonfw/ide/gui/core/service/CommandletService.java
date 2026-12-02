package com.devonfw.ide.gui.core.service;

import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.Objects;

import javafx.concurrent.Task;
import javafx.scene.control.Alert.AlertType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.ide.gui.core.context.GuiOutputListener;
import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.context.IdeGuiContext;
import com.devonfw.ide.gui.core.context.IdeGuiLogListener;
import com.devonfw.ide.gui.core.event.GuiEventBus;
import com.devonfw.ide.gui.core.modal.IdeDialog;
import com.devonfw.tools.ide.context.IdeStartContextImpl;
import com.devonfw.tools.ide.io.IdeProgressBar;
import com.devonfw.tools.ide.log.IdeLogLevel;

/**
 * Service to run a commandlet in the currently selected project/workspace context.
 */
public class CommandletService {

  private static final Logger LOG = LoggerFactory.getLogger(CommandletService.class);

  private final GuiStateManager guiStateManager;

  /**
   * Optional action invoked before a commandlet is launched, e.g. to make the console pane visible. Defaults to a no-op. Part of the hack to make the Console
   * auto-show when an IDE is launched, should be removed when Console is reworked.
   */
  private Runnable preLaunchAction = () -> {
  };

  /**
   * Creates the service.
   *
   * @param guiStateManager the app-wide selection and context holder.
   */
  public CommandletService(GuiStateManager guiStateManager) {
    this.guiStateManager = Objects.requireNonNull(guiStateManager);
  }

  /**
   * Sets the action that is run before each commandlet launch. Part of the hack to make the Console auto-show when an IDE is launched, should be removed when
   * Console is reworked.
   *
   * @param preLaunchAction the action to run before launching a commandlet (must not be <code>null</code>).
   */
  public void setPreLaunchAction(Runnable preLaunchAction) {
    this.preLaunchAction = Objects.requireNonNull(preLaunchAction);
  }

  /**
   * Runs the given commandlet in the currently selected project/workspace context.
   *
   * @param commandlet the commandlet to run.
   */
  public void runCommandlet(String commandlet) {

    runCommandlet(commandlet, () -> { });
  }

  /**
   * Runs a commandlet in the workspace selected at the time of the request.
   *
   * @param commandlet the commandlet to run.
   * @param onFinished action to run on the JavaFX thread after the commandlet finishes, including on failure.
   */
  public void runCommandlet(String commandlet, Runnable onFinished) {

    IdeGuiContext selectedContext = this.guiStateManager.getCurrentContext();
    Path workspace = selectedContext.getWorkspacePath();
    this.preLaunchAction.run();
    GuiEventBus eventBus = this.guiStateManager.getEventBus();
    IdeGuiLogListener logListener = new IdeGuiLogListener(eventBus);
    Task<Void> task = new Task<>() {
      @Override
      protected Void call() {

        try (IdeProgressBar progress = selectedContext.newProgressBarIndeterminate("Starting " + commandlet)) {
          IdeStartContextImpl startContext = new IdeStartContextImpl(IdeLogLevel.INFO, logListener);
          IdeGuiContext context = new IdeGuiContext(startContext, workspace, guiStateManager.getTaskManager());
          context.setOutputListener(new GuiOutputListener(eventBus));
          LOG.info("Running commandlet {}", commandlet);
          context.runCommandlet(commandlet);
          LOG.info("Commandlet {} completed successfully.", commandlet);
        }
        return null;
      }
    };
    task.setOnSucceeded(_ -> onFinished.run());
    task.setOnFailed(_ -> {
      logListener.flushAndEndBuffering();
      LOG.error("Failed to run commandlet {}", commandlet, task.getException());
      onFinished.run();
      String message = MessageFormat.format(this.guiStateManager.getNlsService().get("launcher.command_failed"), commandlet);
      IdeDialog dialog = new IdeDialog(AlertType.ERROR, task.getException().getLocalizedMessage());
      dialog.setHeaderText(message);
      dialog.showAndWait();
    });
    Thread thread = new Thread(task);
    thread.setDaemon(true);
    thread.start();
  }
}
