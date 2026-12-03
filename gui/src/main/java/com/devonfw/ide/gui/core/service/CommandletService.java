package com.devonfw.ide.gui.core.service;

import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.scene.control.Alert.AlertType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.ide.gui.core.context.GuiOutputListener;
import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.context.IdeGuiContext;
import com.devonfw.ide.gui.core.context.IdeGuiLogListener;
import com.devonfw.ide.gui.core.context.TaskManager;
import com.devonfw.ide.gui.core.event.CommandletFinishedEvent;
import com.devonfw.ide.gui.core.event.GuiEventBus;
import com.devonfw.ide.gui.core.modal.IdeDialog;
import com.devonfw.ide.gui.core.progress.ProgressBarTask;
import com.devonfw.tools.ide.context.IdeStartContextImpl;
import com.devonfw.tools.ide.log.IdeLogLevel;

/**
 * Service to run a commandlet in the currently selected project/workspace context.
 */
public class CommandletService {

  private static final Logger LOG = LoggerFactory.getLogger(CommandletService.class);

  private final GuiStateManager guiStateManager;

  private IdeGuiLogListener guiLogListener;
  private GuiOutputListener guiOutputListener;
  private GuiEventBus eventBus;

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
    this.eventBus = guiStateManager.getEventBus();
    this.guiLogListener = new IdeGuiLogListener(eventBus);
    this.guiOutputListener = new GuiOutputListener(eventBus);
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

    this.preLaunchAction.run();

    Task<Void> commandletTask = runCommandletTask(commandlet);

    this.guiLogListener = new IdeGuiLogListener(guiStateManager.getEventBus());
    this.guiOutputListener = new GuiOutputListener(guiStateManager.getEventBus());

    Thread commandletThread = new Thread(commandletTask);
    commandletThread.setDaemon(true);
    commandletThread.start();
  }

  /**
   * @return the {@link Path} of the selected workspace or {@code null} if nothing is selected yet, what is fine for commandlets that do not need a project.
   */
  Path resolveWorkspacePath() {

    IdeGuiContext currentContext = this.guiStateManager.getCurrentContext();
    return (currentContext == null) ? null : currentContext.getWorkspacePath();
  }

  private Task<Void> runCommandletTask(String commandlet) {

    TaskManager taskManager = CommandletService.this.guiStateManager.getTaskManager();
    try (ProgressBarTask task = new ProgressBarTask(taskManager, UUID.randomUUID().toString(), "Starting " + commandlet)) {
      taskManager.addTask(task);
      Task<Void> commandletTask = new Task<>() {
        @Override
        protected Void call() {

          boolean success = false;
          try {
            IdeStartContextImpl startContext = new IdeStartContextImpl(IdeLogLevel.INFO, guiLogListener);
            IdeGuiContext context = new IdeGuiContext(startContext, resolveWorkspacePath(), taskManager);

            context.setOutputListener(guiOutputListener);

            LOG.info("Running commandlet {}", commandlet);

            context.getCommandletManager().getCommandlet(commandlet).run();

            LOG.info("Commandlet {} completed successfully.", commandlet);
            success = true;
          } catch (Exception e) {
            guiLogListener.flushAndEndBuffering();
            LOG.error("Failed to run commandlet {}: {}", commandlet, e.getMessage(), e);

          }
          eventBus.sendEvent(new CommandletFinishedEvent(commandlet, success));
          return null;
        }
      };

      commandletTask.setOnFailed(_ -> Platform.runLater(() -> {
        task.close();
        new IdeDialog(AlertType.ERROR, "Error occurred while launching " + commandlet).showAndWait();
      }));
      commandletTask.setOnSucceeded(_ -> Platform.runLater(task::close));
      return commandletTask;
    }
  }

}
