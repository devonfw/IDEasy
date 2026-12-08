package com.devonfw.ide.gui.core.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.stream.Stream;

import javafx.application.Platform;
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
import com.devonfw.ide.gui.core.progress.ProgressBarTask;
import com.devonfw.tools.ide.cli.CliArguments;
import com.devonfw.tools.ide.commandlet.AbstractCommandlet;
import com.devonfw.tools.ide.context.IdeStartContextImpl;
import com.devonfw.tools.ide.log.IdeLogLevel;
import com.devonfw.tools.ide.tool.AbstractToolCommandlet;
import com.devonfw.tools.ide.tool.BuildTool;
import com.devonfw.tools.ide.validation.ValidationResult;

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
   * @param args the commandlet to run.
   */
  public void runCommandlet(String... args) {

    this.preLaunchAction.run();

    Task<Void> commandletTask = (args.length > 1) ? runCommandletTask(args[0], args) : runCommandletTask(args);

    this.guiLogListener = new IdeGuiLogListener(guiStateManager.getEventBus());
    this.guiOutputListener = new GuiOutputListener(guiStateManager.getEventBus());

    Thread commandletThread = new Thread(commandletTask);
    commandletThread.setDaemon(true);
    commandletThread.start();
  }

  private Task<Void> runCommandletTask(String... args) {
    final String commandlet = args.length > 0 ? args[0] : "";

    try (ProgressBarTask task = (ProgressBarTask) this.guiStateManager.getCurrentContext()
        .newProgressBarIndeterminate("Starting " + commandlet)) {
      Task<Void> commandletTask = new Task<>() {
        @Override
        protected Void call() {

          try {
            IdeStartContextImpl startContext = new IdeStartContextImpl(IdeLogLevel.INFO, guiLogListener);
            Path workspacePath = guiStateManager.getCurrentContext().getWorkspacePath();
            IdeGuiContext context = new IdeGuiContext(startContext, workspacePath, CommandletService.this.guiStateManager.getTaskManager());

            context.setOutputListener(guiOutputListener);

            LOG.info("Running commandlet {}", commandlet);

            context.getCommandletManager().getCommandlet(commandlet).run();

            LOG.info("Commandlet {} completed successfully.", commandlet);
          } catch (Exception e) {
            guiLogListener.flushAndEndBuffering();
            LOG.error("Failed to run commandlet {}: {}", commandlet, e.getMessage(), e);

          }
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

  private Task<Void> runCommandletTask(String commandlet, String[] args) {

    try (ProgressBarTask task = (ProgressBarTask) this.guiStateManager.getCurrentContext()
        .newProgressBarIndeterminate("Starting " + commandlet)) {
      Task<Void> commandletTask = new Task<>() {
        @Override
        protected Void call() {

          try {
            IdeStartContextImpl startContext = new IdeStartContextImpl(IdeLogLevel.INFO, guiLogListener);
            Path workspacePath = guiStateManager.getCurrentContext().getWorkspacePath();
            IdeGuiContext context = new IdeGuiContext(startContext, workspacePath, CommandletService.this.guiStateManager.getTaskManager());
            context.setOutputListener(guiOutputListener);
            LOG.info("Running commandlet {}", commandlet);

            AbstractCommandlet cmd = context.getCommandletManager().getCommandlet(commandlet);
            if (cmd == null) {
              LOG.error("Unknown commandlet: {}", commandlet);
              return null;
            }
            CliArguments cliArguments = new CliArguments(args);
            if (cliArguments.current().isStart()) {
              cliArguments.next();
            }
            ValidationResult applyResult = context.apply(cliArguments, cmd);
            if (!applyResult.isValid()) {
              LOG.error(applyResult.getErrorMessage());
              return null;
            }
            ValidationResult result = cmd.validate();
            if (!result.isValid()) {
              LOG.error(result.getErrorMessage());
              return null;
            }
            configureExecutionDirectory(cmd, workspacePath);
            cmd.run();
            LOG.info("Commandlet {} completed successfully.", commandlet);
          } catch (Exception e) {
            guiLogListener.flushAndEndBuffering();
            LOG.error("Failed to run commandlet {}: {}", commandlet, e.getMessage(), e);
          }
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

  private void configureExecutionDirectory(AbstractCommandlet cmd, Path workspacePath) {
    if (cmd instanceof BuildTool buildTool) {
      Path executionDirectory = findExecutionDirectory(workspacePath, buildTool);
      if (executionDirectory != null) {
        LOG.info("Executing {} in {}", buildTool.getName(), executionDirectory);
        ((AbstractToolCommandlet) cmd).setExecutionDirectory(executionDirectory);
      }
    }
  }

  static Path findExecutionDirectory(Path workspacePath, BuildTool buildTool) {
    try (Stream<Path> stream = Files.walk(workspacePath, 3)) {
      return stream
          .filter(Files::isDirectory)
          .filter(dir -> !isIgnored(dir))
          .filter(dir -> buildTool.findBuildDescriptor(dir) != null)
          .findFirst()
          .orElse(null);
    } catch (IOException e) {
      LOG.warn("Failed to scan workspace {} for a valid execution directory", workspacePath, e);
      return null;
    }
  }

  private static boolean isIgnored(Path dir) {
    String name = dir.getFileName().toString();
    return name.startsWith(".") || "node_modules".equals(name) || "target".equals(name);
  }
}
