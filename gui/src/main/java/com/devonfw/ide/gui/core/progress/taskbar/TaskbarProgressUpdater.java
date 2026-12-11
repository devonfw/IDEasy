package com.devonfw.ide.gui.core.progress.taskbar;

import java.util.Collection;
import java.util.Objects;
import java.util.concurrent.Executor;

import com.devonfw.ide.gui.core.context.TaskManager;
import com.devonfw.ide.gui.core.event.GuiEventBus;
import com.devonfw.ide.gui.core.event.TaskListChangeEvent;
import com.devonfw.ide.gui.core.event.TaskProgressEvent;
import com.devonfw.ide.gui.core.helper.CoalescingFxRunner;
import com.devonfw.ide.gui.core.progress.ProgressBarTask;

/**
 * Displays the overall progress of all tasks of a {@link TaskManager} via a {@link TaskbarProgress}. The overall progress is the sum of the current progress
 * divided by the sum of the maximum progress of all running tasks with a known size. If tasks are running but none of them has a known size, an indeterminate
 * progress is displayed. Once no task is running anymore, the progress is cleared.
 * <p>
 * It listens to the {@link TaskListChangeEvent} and {@link TaskProgressEvent} of the {@link GuiEventBus} and coalesces them into at most one pending update, so
 * a flood of progress steps (e.g. per downloaded chunk) does not flood the JavaFX thread. Every update pulls the current state from the {@link TaskManager}, so
 * the order in which events arrive does not matter. It has to be created on the JavaFX Application Thread.
 */
public class TaskbarProgressUpdater {

  /** Number of distinct progress values passed to the {@link TaskbarProgress}, so tiny changes (e.g. per downloaded chunk) do not cause an update. */
  private static final long PROGRESS_STEPS = 1000;

  /** Marker for {@link #displayedStep} if no task is running. */
  private static final long NO_TASK = -1;

  /** Marker for {@link #displayedStep} if tasks are running but none of them has a known size. */
  private static final long INDETERMINATE = -2;

  private final TaskManager taskManager;

  private final TaskbarProgress taskbarProgress;

  private final CoalescingFxRunner refresh;

  /** The progress step (from {@code 0} to {@link #PROGRESS_STEPS}), {@link #NO_TASK} or {@link #INDETERMINATE} currently displayed. */
  private long displayedStep = NO_TASK;

  /**
   * The constructor. Immediately displays the progress of the tasks already running and keeps it up to date afterward.
   *
   * @param taskManager the {@link TaskManager} with the tasks whose progress to display.
   * @param eventBus the {@link GuiEventBus} the {@link TaskManager} sends its events to.
   * @param taskbarProgress the {@link TaskbarProgress} to display the progress.
   */
  public TaskbarProgressUpdater(TaskManager taskManager, GuiEventBus eventBus, TaskbarProgress taskbarProgress) {

    this(taskManager, eventBus, taskbarProgress, javafx.application.Platform::runLater);
  }

  /** Visible for testing: runs the updates on the given executor instead of the JavaFX thread. */
  TaskbarProgressUpdater(TaskManager taskManager, GuiEventBus eventBus, TaskbarProgress taskbarProgress, Executor fxExecutor) {

    this.taskManager = Objects.requireNonNull(taskManager);
    this.taskbarProgress = Objects.requireNonNull(taskbarProgress);
    this.refresh = new CoalescingFxRunner(this::update, fxExecutor);
    eventBus.addListener(TaskListChangeEvent.class, _ -> this.refresh.request());
    eventBus.addListener(TaskProgressEvent.class, _ -> this.refresh.request());
    this.update();
  }

  private void update() {

    long step = computeStep(this.taskManager.getTasks());
    if (step == this.displayedStep) {
      return;
    }
    this.displayedStep = step;
    if (step == NO_TASK) {
      this.taskbarProgress.clear();
    } else if (step == INDETERMINATE) {
      this.taskbarProgress.setIndeterminate();
    } else {
      this.taskbarProgress.setProgress((double) step / PROGRESS_STEPS);
    }
  }

  private static long computeStep(Collection<ProgressBarTask> tasks) {

    if (tasks.isEmpty()) {
      return NO_TASK;
    }
    long completed = 0;
    long total = 0;
    for (ProgressBarTask task : tasks) {
      long maxSize = task.getMaxSize();
      if (!task.isIndeterminate() && (maxSize > 0)) {
        completed += Math.clamp(task.getCurrentProgress(), 0, maxSize);
        total += maxSize;
      }
    }
    if (total == 0) {
      return INDETERMINATE;
    }
    return Math.round((double) completed / total * PROGRESS_STEPS);
  }
}
