package com.devonfw.ide.gui.core.progress.taskbar;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.devonfw.ide.gui.UIBasedApplicationTest;
import com.devonfw.ide.gui.core.context.TaskManager;
import com.devonfw.ide.gui.core.event.GuiEventBus;
import com.devonfw.ide.gui.core.progress.ProgressBarTask;
import com.devonfw.ide.gui.core.progress.TaskListViewModel;

/**
 * Test of {@link TaskbarProgressUpdater}. Extends {@link UIBasedApplicationTest} because the {@link TaskManager} and the {@link ProgressBarTask}s are created
 * like in the GUI and the {@link GuiEventBus} dispatches events on the sending thread. The updates scheduled by the updater are drained explicitly via
 * {@link #drain()}, so no JavaFX toolkit is required.
 */
class TaskbarProgressUpdaterTest extends UIBasedApplicationTest {

  private TaskManager taskManager;

  private GuiEventBus eventBus;

  private TaskbarProgressMock taskbarProgress;

  private Queue<Runnable> fxQueue;

  private TaskbarProgressUpdater updater;

  @BeforeEach
  void setUp() {

    this.taskbarProgress = new TaskbarProgressMock();
    this.fxQueue = new ArrayDeque<>();
    this.eventBus = new GuiEventBus();
    this.taskManager = new TaskManager(this.eventBus);
  }

  /**
   * Verifies that the taskbar shows the sum of the current progress divided by the sum of the maximum progress of all running tasks.
   */
  @Test
  void shouldShowOverallProgressOfAllRunningTasks() {

    // arrange
    startUpdater();
    ProgressBarTask download = newTask("download", 100);
    ProgressBarTask extract = newTask("extract", 300);
    addTasks(download, extract);

    // act
    download.stepBy(50);
    extract.stepBy(150);
    drain();

    // assert: the steps are coalesced into as few updates as possible, ending in the overall progress (50 + 150) / (100 + 300)
    assertThat(this.taskbarProgress.calls).containsExactly("progress 0.0", "progress 0.5");
  }

  /**
   * Verifies that tasks already running when the updater is created are displayed right away.
   */
  @Test
  void shouldShowTasksAlreadyRunningOnCreation() {

    // arrange: a subscriber (here the task list view model) has to be registered before any task is added, as events sent without any listener crash the
    // event bus. Tasks added afterwards are already running when the updater is created.
    ProgressBarTask download = newTask("download", 100);
    new TaskListViewModel(this.taskManager, this.eventBus);
    this.taskManager.addTask(download);
    download.stepBy(40);
    this.fxQueue.clear(); // drop the view model's pending refresh so only the updater's initial update is recorded

    // act
    startUpdater();

    // assert: the initial update displays the task that was already running
    assertThat(this.taskbarProgress.calls).containsExactly("progress 0.4");
  }

  /**
   * Verifies that the progress is removed from the taskbar once the last task is finished.
   */
  @Test
  void shouldClearProgressWhenLastTaskIsFinished() {

    // arrange
    startUpdater();
    ProgressBarTask download = newTask("download", 100);
    addTasks(download);

    // act
    download.close();
    drain();

    // assert
    assertThat(this.taskbarProgress.calls).first().isEqualTo("progress 0.0");
    assertThat(this.taskbarProgress.calls).last().isEqualTo("clear");
  }

  /**
   * Verifies that an indeterminate progress is displayed if no running task has a known size.
   */
  @Test
  void shouldShowIndeterminateProgressIfNoTaskHasKnownSize() {

    // arrange
    startUpdater();
    ProgressBarTask indeterminate = new ProgressBarTask(this.taskManager, "indeterminate", "Launching IDE");
    ProgressBarTask unknownSize = newTask("unknown-size", -1);

    // act
    addTasks(indeterminate, unknownSize);

    // assert
    assertThat(this.taskbarProgress.calls).containsExactly("indeterminate");
  }

  /**
   * Verifies that tasks without a known size are ignored as long as other tasks with a known size are running.
   */
  @Test
  void shouldIgnoreTasksWithoutKnownSizeIfOthersHaveOne() {

    // arrange
    startUpdater();
    ProgressBarTask indeterminate = new ProgressBarTask(this.taskManager, "indeterminate", "Launching IDE");
    ProgressBarTask download = newTask("download", 200);
    addTasks(indeterminate);

    // act
    addTasks(download);
    download.stepBy(50);
    drain();

    // assert
    assertThat(this.taskbarProgress.calls).containsExactly("indeterminate", "progress 0.0", "progress 0.25");
  }

  /**
   * Verifies that tiny progress changes (e.g. per downloaded chunk) that do not change the displayed progress do not cause an update of the taskbar.
   */
  @Test
  void shouldOnlyUpdateTaskbarIfDisplayedProgressChanges() {

    // arrange
    startUpdater();
    ProgressBarTask download = newTask("download", 1_000_000);
    addTasks(download);

    // act
    download.stepBy(100);
    download.stepBy(100);
    download.stepBy(100);
    drain();

    // assert
    assertThat(this.taskbarProgress.calls).containsExactly("progress 0.0");
  }

  private void startUpdater() {

    this.updater = new TaskbarProgressUpdater(this.taskManager, this.eventBus, this.taskbarProgress, this.fxQueue::add);
    assertThat(this.updater).isNotNull();
  }

  /**
   * Runs the pending updates the updater scheduled, coalescing them like the JavaFX thread would.
   */
  private void drain() {

    List<Runnable> pending = new ArrayList<>(this.fxQueue);
    this.fxQueue.clear();
    pending.forEach(Runnable::run);
  }

  private ProgressBarTask newTask(String taskId, long maxSize) {

    return new ProgressBarTask(this.taskManager, taskId, "Task " + taskId, maxSize, "MB", 1);
  }

  private void addTasks(ProgressBarTask... tasks) {

    for (ProgressBarTask task : tasks) {
      this.taskManager.addTask(task);
    }
    drain();
  }

  /**
   * {@link TaskbarProgress} recording all calls.
   */
  private static class TaskbarProgressMock implements TaskbarProgress {

    private final List<String> calls = new ArrayList<>();

    @Override
    public void setProgress(double progress) {

      this.calls.add("progress " + progress);
    }

    @Override
    public void setIndeterminate() {

      this.calls.add("indeterminate");
    }

    @Override
    public void clear() {

      this.calls.add("clear");
    }
  }
}
