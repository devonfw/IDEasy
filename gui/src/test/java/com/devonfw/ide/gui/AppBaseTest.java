package com.devonfw.ide.gui;

import static org.testfx.assertions.api.Assertions.assertThat;
import static org.testfx.util.WaitForAsyncUtils.waitForFxEvents;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import javafx.scene.Node;
import javafx.concurrent.Task;
import javafx.concurrent.Worker.State;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.SplitPane.Divider;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import org.assertj.core.api.Assertions;
import org.assertj.core.data.Offset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.context.TaskManager;
import com.devonfw.ide.gui.core.helper.FxHelper;
import com.devonfw.ide.gui.core.mainwindow.MainWindowView;
import com.devonfw.ide.gui.core.mainwindow.MainWindowViewModel;
import com.devonfw.ide.gui.core.progress.ProgressBarTask;
import com.devonfw.ide.gui.core.progress.taskwindow.TaskOverviewWindow;
import com.devonfw.ide.gui.core.service.CommandletService;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.environment.IdeSystemTestImpl;

/**
 * Basic UI Test for the main screen
 */
public class AppBaseTest extends UIBasedApplicationTest {

  /** Scene size for the test window. The console SplitPane needs real space, or its divider stays pinned near 1.0. */
  private static final double SCENE_WIDTH = 1280;

  private static final double SCENE_HEIGHT = 800;

  private Button androidStudioOpen, eclipseOpen, intellijOpen, vsCodeOpen;
  /** The four IDE open buttons, for asserting their enabled/disabled state in bulk. */
  private Button[] ideOpenButtons;
  private ToggleButton consolePaneToggleButton;
  private ComboBox<String> selectedProject, selectedWorkspace;
  private Label statusText;
  private ProgressBar taskProgressBar;
  private SplitPane centerSplitPane;
  private TabPane tabPane;
  private StackPane welcomePane;
  private Label welcomeLabel;
  private Label welcomeSubtitle;

  /**
   * Both are recreated for every test in {@link #start(Stage)}: a shared GuiStateManager leaks the project selection into the next test, and a shared
   * task list view model accumulates a status-bar listener per main window view model, so discarded windows keep reacting to task changes.
   */
  private TaskManager taskManager;

  private GuiStateManager guiStateManager;

  private MainWindowViewModel viewModel;

  private MainWindowView mainWindow;

  private List<Task<Void>> launchTasks;

  private CompletableFuture<Void> launchCompletion;

  private CountDownLatch launchStarted;

  /** Throw-away user home for the isolated NlsService context so the persisted locale never rewrites the real {@code ~/.ide/ide.properties}. */
  @TempDir
  private static Path nlsUserHome;

  @Override
  public void start(Stage stage) {

    // The UI tests assert on the English UI text; the active locale is fixed for the NlsService's lifetime from the JVM default at construction time, so the
    // default locale is pinned to English before the state manager (and with it the NlsService) is created.
    Locale.setDefault(Locale.ENGLISH);

    // We simply use project-0 here, as we only use the ide root for this test
    setTestContext("testProject", "project-0");

    // isolate the NlsService from the developer's real user home and the GUI_LANGUAGE user variable: persisting the language must not rewrite the real
    // ~/.ide/ide.properties, so point an isolated IdeTestContext at a throw-away home and hand it to the NlsService via the state manager
    final IdeTestContext nlsContext = new IdeTestContext();
    nlsContext.setSystem(new IdeSystemTestImpl());
    nlsContext.setUserHome(nlsUserHome);
    this.launchTasks = new ArrayList<>();
    this.launchCompletion = new CompletableFuture<>();
    this.launchStarted = new CountDownLatch(1);
    this.guiStateManager = new GuiStateManager(getTestContext().getIdeRoot().toString(), nlsContext) {
      private CommandletService launchService;

      @Override
      public CommandletService getCommandletService() {

        // TabFactory requests the service during GuiStateManager construction.
        if (this.launchService == null) {
          this.launchService = new CommandletService(this) {
            @Override
            protected Task<Void> createCommandletTask(String commandlet) {

              Task<Void> task = new Task<>() {
                @Override
                protected Void call() throws Exception {

                  AppBaseTest.this.launchStarted.countDown();
                  return AppBaseTest.this.launchCompletion.get(10, TimeUnit.SECONDS);
                }
              };
              AppBaseTest.this.launchTasks.add(task);
              return task;
            }
          };
        }
        return this.launchService;
      }
    };
    this.taskManager = guiStateManager.getTaskManager();
    this.viewModel = new MainWindowViewModel(guiStateManager);
    this.mainWindow = new MainWindowView(this.viewModel, guiStateManager);
    stage.setScene(new Scene(mainWindow, SCENE_WIDTH, SCENE_HEIGHT));
    stage.requestFocus(); //sometimes needed for headless setup to work
    stage.show();

    selectedProject = FxHelper.lookup(mainWindow, "#projects");
    selectedWorkspace = FxHelper.lookup(mainWindow, "#workspaces");
    consolePaneToggleButton = FxHelper.lookup(mainWindow, "#consolePaneToggleButton");
    centerSplitPane = FxHelper.lookup(mainWindow, "#centerSplitPane");
    statusText = FxHelper.lookup(mainWindow, "#statusLabel");
    taskProgressBar = FxHelper.lookup(mainWindow, "#statusProgressBar");
    tabPane = FxHelper.lookup(mainWindow, "#tabPane");
    welcomePane = FxHelper.lookup(mainWindow, "#welcomePane");
    welcomeLabel = FxHelper.lookup(mainWindow, "#welcomeLabel");
    welcomeSubtitle = FxHelper.lookup(mainWindow, "#welcomeSubtitle");
  }

  @BeforeEach
  protected void resetTaskManager() {

    taskManager.clearTasks();
    waitForFxEvents();
  }

  @AfterEach
  void finishLaunchTasks() {

    interact(() -> this.launchTasks.forEach(task -> task.cancel(true)));
  }

  /**
   * The application starts on the home tab. The IDE open buttons live in the launcher tab, so it has to be opened before they can be looked up.
   */
  private void openLauncherTab() {

    interact(() -> this.viewModel.openLauncherTab());
    waitForFxEvents();

    androidStudioOpen = FxHelper.lookup(this.mainWindow, "#androidStudioOpen");
    eclipseOpen = FxHelper.lookup(this.mainWindow, "#eclipseOpen");
    intellijOpen = FxHelper.lookup(this.mainWindow, "#intellijOpen");
    vsCodeOpen = FxHelper.lookup(this.mainWindow, "#vsCodeOpen");
    this.ideOpenButtons = new Button[] { androidStudioOpen, eclipseOpen, intellijOpen, vsCodeOpen };
  }

  /**
   * Tests that the workspace {@link ComboBox} is enabled when a project is selected.
   */
  @Test
  public void testWorkspaceComboboxEnabledEnabledWhenProjectSelected() {

    // assert that a project is selected
    interact(() -> selectedProject.getSelectionModel().select("project-1"));

    // assert all IDE open buttons are disabled
    assertThat(selectedWorkspace.isDisabled())
        .as("selectedWorkspace ComboBox should be enabled when a project is selected")
        .isFalse();
  }

  /**
   * This test ensures that all IDE open buttons are disabled when no project is selected.
   */
  @Test
  public void testIdeOpenButtonsDisabledWhenNoProjectSelected() {

    openLauncherTab();

    // assert that no project is selected
    assertThat(selectedProject.getValue()).isNull();

    // assert all IDE open buttons are disabled
    for (Button button : ideOpenButtons) {
      assertThat(button.isDisabled()).as(button.getId() + " button should be disabled when no project has been selected").isTrue();
    }
  }

  /**
   * This test ensures that all IDE open buttons are enabled when a project is selected.
   */
  @Test
  public void testIdeOpenButtonsEnabledWhenWorkspaceSelected() {

    openLauncherTab();

    // assert that a project and workspace is selected
    interact(() -> selectedProject.getSelectionModel().select("project-1"));
    interact(() -> selectedWorkspace.getSelectionModel().select("main"));

    // assert all IDE open buttons are enabled
    for (Button button : ideOpenButtons) {
      assertThat(button.isDisabled()).as(button.getId() + " button should be enabled when a workspace has been selected").isFalse();
    }
  }

  @Test
  void testIdeButtonIsEnabledAgainIfLaunchSetupFails() {

    openLauncherTab();

    interact(() -> {
      this.selectedProject.getSelectionModel().select("project-1");
      this.selectedWorkspace.getSelectionModel().select("main");
      this.guiStateManager.getCommandletService().setPreLaunchAction(() -> {
        assertThat(this.intellijOpen.isDisabled()).isTrue();
        assertThat(this.eclipseOpen.isDisabled()).isFalse();
        assertThat(this.androidStudioOpen.isDisabled()).isFalse();
        assertThat(this.vsCodeOpen.isDisabled()).isFalse();

        // Exercise setup failure before a background launch task is created.
        throw new IllegalStateException("Expected setup failure");
      });

      Assertions.assertThatIllegalStateException().isThrownBy(this.intellijOpen::fire).withMessage("Expected setup failure");
      assertThat(this.intellijOpen.isDisabled()).isFalse();
    });
  }

  @ParameterizedTest
  @EnumSource(value = State.class, names = { "SUCCEEDED", "FAILED", "CANCELLED" })
  void testOnlyClickedIdeButtonIsDisabledUntilLaunchTaskEnds(State state) throws Exception {

    openLauncherTab();
    interact(() -> {
      this.selectedProject.getSelectionModel().select("project-1");
      this.selectedWorkspace.getSelectionModel().select("main");
      this.intellijOpen.fire();
    });
    assertThat(this.launchStarted.await(5, TimeUnit.SECONDS)).as("Launch task should start").isTrue();
    waitForFxEvents();
    Task<Void> task = this.launchTasks.getFirst();

    interact(() -> {
      assertThat(task.getState()).isEqualTo(State.RUNNING);
      assertThat(this.intellijOpen.isDisabled()).isTrue();
      assertThat(this.eclipseOpen.isDisabled()).isFalse();
      assertThat(this.androidStudioOpen.isDisabled()).isFalse();
      assertThat(this.vsCodeOpen.isDisabled()).isFalse();
      this.intellijOpen.fire();
      assertThat(this.launchTasks).hasSize(1);
    });

    switch (state) {
      case SUCCEEDED -> {
        this.launchCompletion.complete(null);
        task.get(5, TimeUnit.SECONDS);
      }
      case FAILED -> {
        this.launchCompletion.completeExceptionally(new IllegalStateException("Expected launch failure"));
        Assertions.assertThatExceptionOfType(ExecutionException.class).isThrownBy(() -> task.get(5, TimeUnit.SECONDS));
      }
      case CANCELLED -> interact(() -> task.cancel(true));
      default -> throw new IllegalArgumentException("Unexpected test state: " + state);
    }
    waitForFxEvents();

    interact(() -> {
      assertThat(task.getState()).isEqualTo(state);
      for (Button button : this.ideOpenButtons) {
        assertThat(button.isDisabled()).as(button.getId() + " should be enabled after the launch ends").isFalse();
      }
    });
  }

  /**
   * This test ensures that switching to a project will auto-select the main workspace
   */
  @Test
  public void testSwitchingProjectResetsWorkspaceSelectionToMain() {

    openLauncherTab();

    // select a project and its workspace -> all IDE open buttons become enabled
    interact(() -> selectedProject.getSelectionModel().select("project-1"));
    interact(() -> selectedWorkspace.getSelectionModel().select("main"));

    for (Button button : ideOpenButtons) {
      assertThat(button.isDisabled()).as(button.getId() + " button should be enabled when a project and workspace are selected").isFalse();
    }

    // switch to another project -> the workspace selection must be reset and the IDE open buttons disabled again
    interact(() -> selectedProject.getSelectionModel().select("project-2"));

    assertThat(selectedWorkspace.getValue()).as("Workspace selection should be reset when switching to a different project").isEqualTo("main");

    for (Button button : ideOpenButtons) {
      assertThat(button.isDisabled())
          .as(button.getId() + " button should be disabled after switching to a new project without a selected workspace").isFalse();
    }

    assertThat(guiStateManager.getCurrentContext().getCwd().endsWith(Path.of("project-2", "workspaces", "main")))
        .as("Context should point to the main workspace of the newly selected project").isTrue();
  }

  @Test
  protected void testStatusLabelDisplaysCorrectMessage() {

    ProgressBarTask task1 = new ProgressBarTask(taskManager, "task-1", "Test Task");
    ProgressBarTask task2 = new ProgressBarTask(taskManager, "task-2", "Test Task");

    // Case 1: No tasks added yet, check correct message
    assertThat(statusText.getText()).isEqualTo("IDEasy is ready.");

    // Case 2: Only single task exists, should display the task title and a progress bar next to the label
    //Case 2: Only single (indeterminate) task exists, should display the task title and an indeterminate progress bar next to the label
    taskManager.addTask(task1);
    waitForFxEvents();

    assertThat(statusText.getText()).isEqualTo(task1.getTitle());
    assertThat(taskProgressBar.isVisible()).as("Task progress bar should be visible").isTrue();
    assertThat(taskProgressBar.getProgress()).isEqualTo(ProgressBar.INDETERMINATE_PROGRESS);

    // Case 3: Multiple tasks exist, should display the number of tasks and a progress bar next to the label
    taskManager.addTask(task2);
    waitForFxEvents();

    assertThat(statusText.getText()).isEqualTo(String.format("%d tasks running...", taskManager.getTasks().size()));
    assertThat(taskProgressBar.isVisible()).as("Task progress bar should not be visible").isFalse();

    //...and back to the default state:
    taskManager.clearTasks();
    waitForFxEvents();

    assertThat(statusText.getText()).isEqualTo("IDEasy is ready.");
  }

  /**
   * The status bar has to follow the progress of a single running task.
   */
  @Test
  protected void testStatusBarFollowsProgressOfSingleTask() {

    ProgressBarTask task = new ProgressBarTask(taskManager, "task-1", "Test Task", 100, "Units", 1);
    taskManager.addTask(task);

    task.stepBy(30);
    waitForFxEvents();

    assertThat(statusText.getText()).isEqualTo("Test Task [30/100 Units]");
    assertThat(taskProgressBar.getProgress()).isEqualTo(0.3);
  }

  @Test
  protected void testStatusTextOpensTaskOverviewWindow() {

    ProgressBarTask task1 = new ProgressBarTask(taskManager, "task-1", "Test Task");
    ProgressBarTask task2 = new ProgressBarTask(taskManager, "task-2", "Test Task");

    taskManager.addTask(task1);
    waitForFxEvents();
    taskManager.addTask(task2);
    waitForFxEvents();

    interact(this::clickStatusText);

    assertThat(TaskOverviewWindow.getInstance(guiStateManager.getTaskListViewModel()).getStage().isShowing())
        .as("Task overview window should be opened when clicking on status text").isTrue();
  }

  /**
   * The status label now carries a permanently installed click handler that is gated on the view model's clickable state, where it previously had the handler
   * attached only while more than one task was running. This pins that gate.
   */
  @Test
  protected void testStatusTextDoesNotOpenTaskOverviewWindowForSingleTask() {

    // The window is a JVM-wide singleton, so an earlier test may have left it showing. getInstance builds the Stage, so it has to run on the FX thread.
    interact(() -> TaskOverviewWindow.getInstance(this.guiStateManager.getTaskListViewModel()).getStage().hide());

    this.taskManager.addTask(new ProgressBarTask(this.taskManager, "task-1", "Test Task"));
    waitForFxEvents();

    interact(this::clickStatusText);

    assertThat(TaskOverviewWindow.getInstance(this.guiStateManager.getTaskListViewModel()).getStage().isShowing())
        .as("Task overview window should not open while only a single task is running").isFalse();
  }

  //===Console panel tests===

  /**
   * The pre-launch action registered on the TabFactory opens the console by calling {@code setConsoleVisible(true)} on the view model. Launching a commandlet
   * for real would install an IDE, so this covers the mechanism that action drives rather than the launch itself.
   */
  @Test
  void testConsoleOpensWhenRequestedThroughTheViewModel() {

    Divider mainPanelDivider = centerSplitPane.getDividers().getFirst();
    assertThat(mainPanelDivider.getPosition()).as("The console should start collapsed").isGreaterThan(0.99);

    interact(() -> this.viewModel.setConsoleVisible(true));
    waitForFxEvents();

    assertThat(mainPanelDivider.getPosition()).as("Console panel should be extended when the view model requests it").isEqualTo(0.75, Offset.offset(0.01));
    assertThat(consolePaneToggleButton.isSelected()).as("The toggle button should follow the view model").isTrue();
  }

  /**
   * Dragging the divider must not be fought by the view writing the position back. Crossing the visible threshold used to snap the divider straight to 0.75.
   */
  @Test
  void testDraggingDividerDoesNotSnapTheConsoleOpen() {

    Divider mainPanelDivider = centerSplitPane.getDividers().getFirst();

    // Just past the point where the console counts as visible, as if the user were dragging it open.
    interact(() -> mainPanelDivider.setPosition(0.985));
    waitForFxEvents();

    assertThat(mainPanelDivider.getPosition()).as("The divider must stay where the drag put it").isEqualTo(0.985, Offset.offset(0.001));
    assertThat(consolePaneToggleButton.isSelected()).as("The console counts as visible past the threshold").isTrue();
  }

  @Test
  void testConsoleToggleButton() {

    Divider mainPanelDivider = centerSplitPane.getDividers().getFirst();

    // open the console (for some reason, clickOn(toggleButton) does not work properly here)
    consolePaneToggleButton.fire();
    waitForFxEvents();

    assertThat(consolePaneToggleButton.isSelected()).isTrue();
    assertThat(mainPanelDivider.getPosition()).as("Console panel should be extended when opening the console").isEqualTo(0.75, Offset.offset(0.01));

    // close the console
    consolePaneToggleButton.fire();
    waitForFxEvents();

    assertThat(consolePaneToggleButton.isSelected()).isFalse();
    assertThat(mainPanelDivider.getPosition()).isGreaterThan(0.99);
  }

  /**
   * Fires a mouse click on the status label. The status label's click handler opens the task overview window when more than one task is running.
   */
  private void clickStatusText() {
    statusText.fireEvent(
        new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, null, 1, false, false, false, false, false, false, false, false, false, false, null));
  }

  //===Welcome pane tests===

  /**
   * The application starts on the permanent home tab, so the welcome pane must be hidden.
   */
  @Test
  void testHomeTabShownOnStartup() {

    assertThat(tabPane.getTabs()).extracting(Tab::getUserData).containsExactly("tab.home");
    assertThat(tabPane.getSelectionModel().getSelectedItem()).isSameAs(tabPane.getTabs().getFirst());
    assertThat(tabPane.getTabs().getFirst().isClosable()).isFalse();
    assertThat(tabPane.isVisible()).isTrue();
    assertThat(welcomePane.isVisible()).isFalse();
  }

  /**
   * Opening a tab must hide the welcome pane and show the tab pane.
   */
  @Test
  void testWelcomePaneHiddenWhileTabIsOpen() {

    openLauncherTab();

    assertThat(tabPane.getTabs()).as("The launcher tab should be open").hasSize(2);
    assertThat(welcomePane.isVisible()).as("The welcome pane should be hidden while a tab is open").isFalse();
    assertThat(tabPane.isVisible()).as("The tab pane should be visible while a tab is open").isTrue();
  }

  /**
   * Closing all tabs must reveal the welcome pane and hide the empty tab pane, so its header cannot cover the welcome pane.
   */
  @Test
  void testWelcomePaneShownWhenAllTabsClosed() {

    openLauncherTab();
    interact(() -> tabPane.getTabs().clear());
    waitForFxEvents();

    assertThat(welcomePane.isVisible()).as("The welcome pane should be visible when no tab is open").isTrue();
    assertThat(tabPane.isVisible()).as("The empty tab pane should be hidden").isFalse();
    assertThat(welcomeLabel.getText()).isEqualTo("Welcome to IDEasy");
    assertThat(welcomeSubtitle.getText()).isEqualTo("Select where you want to start:");
  }

  //===Home tab tests===

  /**
   * The button on the home tab must open the IDE launcher tab next to it and select it.
   */
  @Test
  void testHomeButtonOpensLauncherTab() {

    Button openLauncher = FxHelper.lookup(this.mainWindow, "#homeOpenLauncherButton");

    interact(() -> openLauncher.fire());
    waitForFxEvents();

    assertThat(tabPane.getTabs()).extracting(Tab::getUserData).containsExactly("tab.home", "tab.ide_launcher");
    assertThat(tabPane.getSelectionModel().getSelectedItem().getUserData()).isEqualTo("tab.ide_launcher");
  }

  /**
   * Once the user has closed every other tab, they are back on the home tab.
   */
  @Test
  void testHomeTabRemainsWhenOtherTabsAreClosed() {

    openLauncherTab();

    interact(() -> tabPane.getTabs().removeIf(Tab::isClosable));
    waitForFxEvents();

    assertThat(tabPane.getSelectionModel().getSelectedItem().getUserData()).isEqualTo("tab.home");
    assertThat(welcomePane.isVisible()).isFalse();
  }

  /**
   * A project picked while the home tab is already showing must enable the tool configuration button.
   */
  @Test
  void testSelectingAProjectEnablesConfigureToolsOnHome() {

    Button configureTools = FxHelper.lookup(this.mainWindow, "#homeOpenToolConfigButton");
    assertThat(configureTools.isDisabled()).isTrue();

    interact(() -> selectedProject.getSelectionModel().select("project-1"));
    waitForFxEvents();

    assertThat(configureTools.isDisabled()).isFalse();
  }

  /**
   * With the console dragged far up, the content of the home tab must still cover both buttons, so they can be reached by scrolling.
   */
  @Test
  void testHomeButtonsStayReachableWithALargeConsole() {

    Button configureTools = FxHelper.lookup(this.mainWindow, "#homeOpenToolConfigButton");
    ScrollPane home = (ScrollPane) tabPane.getTabs().getFirst().getContent();

    interact(() -> centerSplitPane.setDividerPosition(0, 0.2));
    waitForFxEvents();

    Node content = home.getContent();
    double buttonBottom = content.sceneToLocal(configureTools.localToScene(configureTools.getLayoutBounds())).getMaxY();
    assertThat(content.getLayoutBounds().getMaxY()).isGreaterThanOrEqualTo(buttonBottom);
  }
}
