package com.devonfw.ide.gui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.testfx.util.WaitForAsyncUtils.waitForFxEvents;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import javax.imageio.ImageIO;

import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.event.console.LogEvent;
import com.devonfw.ide.gui.core.helper.FxHelper;
import com.devonfw.ide.gui.core.mainwindow.MainWindowView;
import com.devonfw.ide.gui.core.mainwindow.MainWindowViewModel;
import com.devonfw.ide.gui.core.progress.ProgressBarTask;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.environment.IdeSystemTestImpl;
import com.devonfw.tools.ide.log.IdeLogEntry;
import com.devonfw.tools.ide.log.IdeLogLevel;

/**
 * Renders the main screens of the GUI headless and saves each one as a PNG to {@code gui/target/screenshots}, so the actual look can be reviewed before and
 * after a design change without starting the application.
 * <p>
 * This is a tool, not a regression test: it only checks that each screenshot was written and is not blank. It carries the {@value #TAG} tag and is therefore
 * excluded from the regular test run. Run it with the {@code screenshots} Maven profile, see {@code AGENTS.md}.
 * </p>
 */
@Tag(GuiScreenshotTest.TAG)
class GuiScreenshotTest extends UIBasedApplicationTest {

  /** The JUnit tag of this test, excluded from the regular test run in {@code gui/pom.xml}. */
  static final String TAG = "screenshot";

  /** Folder the screenshots are written to, relative to the {@code gui} module. */
  private static final Path OUTPUT_DIR = Path.of("target", "screenshots");

  /** Same window size as {@link App} uses, so the screenshots show the layout users get on startup. */
  private static final double SCENE_WIDTH = 1295;

  private static final double SCENE_HEIGHT = 691;

  /** Throw-away user home for the isolated NlsService context so the persisted locale never rewrites the real {@code ~/.ide/ide.properties}. */
  @TempDir
  private static Path nlsUserHome;

  private final Locale originalLocale = Locale.getDefault();

  private Stage stage;

  private GuiStateManager guiStateManager;

  private MainWindowViewModel viewModel;

  private MainWindowView mainWindow;

  @Override
  public void start(Stage stage) {

    this.stage = stage;
    setTestContext("testProject", "project-0");
  }

  @AfterEach
  void restoreLocale() {

    Locale.setDefault(this.originalLocale);
  }

  @Test
  void welcome() throws Exception {

    showMainWindow(Locale.ENGLISH);
    takeScreenshot("01-welcome-en");
  }

  @Test
  void welcomeWithConsole() throws Exception {

    showMainWindow(Locale.ENGLISH);
    interact(() -> {
      this.viewModel.setConsoleVisible(true);
      log(IdeLogLevel.STEP, "Start: Install IntelliJ");
      log(IdeLogLevel.INFO, "Downloading intellij 2026.3 from https://download.jetbrains.com/idea/ideaIU-2026.3.zip");
      log(IdeLogLevel.DEBUG, "Extracting to C:\\projects\\project-1\\software\\intellij");
      log(IdeLogLevel.TRACE, "Created symlink software/intellij -> _ide/software/intellij/2026.3");
      log(IdeLogLevel.WARNING, "Version 2026.1 of java is outdated, latest is 2026.3");
      log(IdeLogLevel.ERROR, "Failed to download maven: connection timed out");
      log(IdeLogLevel.SUCCESS, "Successfully installed intellij in version 2026.3");
    });
    takeScreenshot("02-welcome-console-en");
  }

  @Test
  void launcherWithoutProject() throws Exception {

    showMainWindow(Locale.ENGLISH);
    interact(() -> this.viewModel.openLauncherTab());
    takeScreenshot("03-launcher-no-project-en");
  }

  @Test
  void launcherWithProject() throws Exception {

    showMainWindow(Locale.ENGLISH);
    selectProject("project-1");
    interact(() -> this.viewModel.openLauncherTab());
    takeScreenshot("04-launcher-project-en");
  }

  /**
   * Without a project, so the list stays empty. With a project selected the tool configuration loads the tool editions, which makes the GUI clone the complete
   * ide-urls repository from GitHub: that needs network access, takes long and keeps files locked that the next test has to delete.
   */
  @Test
  void toolConfigWithoutProject() throws Exception {

    showMainWindow(Locale.ENGLISH);
    interact(() -> this.viewModel.openToolConfigTab());
    takeScreenshot("05-tool-config-no-project-en");
  }

  @Test
  void statusBarWithRunningTask() throws Exception {

    showMainWindow(Locale.ENGLISH);
    ProgressBarTask task = new ProgressBarTask(this.guiStateManager.getTaskManager(), "task-1", "Installing intellij", 100, "MB", 1);
    this.guiStateManager.getTaskManager().addTask(task);
    task.stepBy(40);
    takeScreenshot("06-status-task-running-en");
  }

  @Test
  void welcomeGerman() throws Exception {

    showMainWindow(Locale.GERMAN);
    takeScreenshot("07-welcome-de");
  }

  @Test
  void launcherWithProjectGerman() throws Exception {

    showMainWindow(Locale.GERMAN);
    selectProject("project-1");
    interact(() -> this.viewModel.openLauncherTab());
    takeScreenshot("08-launcher-project-de");
  }

  /**
   * Builds a fresh main window in the given language, the same way {@link AppBaseTest} does. The locale is fixed for the lifetime of the NlsService, so it has
   * to be set before the state manager is created.
   */
  private void showMainWindow(Locale locale) {

    interact(() -> {
      Locale.setDefault(locale);
      IdeTestContext nlsContext = new IdeTestContext();
      nlsContext.setSystem(new IdeSystemTestImpl());
      nlsContext.setUserHome(nlsUserHome);
      this.guiStateManager = new GuiStateManager(getTestContext().getIdeRoot().toString(), nlsContext);
      this.viewModel = new MainWindowViewModel(this.guiStateManager);
      this.mainWindow = new MainWindowView(this.viewModel, this.guiStateManager);
      this.stage.setScene(new Scene(this.mainWindow, SCENE_WIDTH, SCENE_HEIGHT));
      this.stage.show();
    });
    waitForFxEvents();
  }

  /** Selects the given project in the sidebar; the GUI then selects its main workspace automatically. */
  private void selectProject(String project) {

    ComboBox<String> projects = FxHelper.lookup(this.mainWindow, "#projects");
    interact(() -> projects.getSelectionModel().select(project));
    waitForFxEvents();
  }

  private void log(IdeLogLevel level, String message) {

    this.guiStateManager.getEventBus().sendEvent(new LogEvent(new IdeLogEntry(level, message)));
  }

  /**
   * Renders the current scene and saves it as {@code <name>.png} in {@link #OUTPUT_DIR}. Fails if the image is blank, as that means the scene was not rendered.
   */
  private void takeScreenshot(String name) throws IOException {

    waitForFxEvents();
    WritableImage image = new WritableImage((int) SCENE_WIDTH, (int) SCENE_HEIGHT);
    interact(() -> this.mainWindow.getScene().snapshot(image));

    int width = (int) image.getWidth();
    int height = (int) image.getHeight();
    int[] argb = new int[width * height];
    image.getPixelReader().getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), argb, 0, width);
    assertThat(countColors(argb)).as("Screenshot %s looks blank", name).isGreaterThan(10);

    BufferedImage png = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    png.setRGB(0, 0, width, height, argb, 0, width);
    Files.createDirectories(OUTPUT_DIR);
    Path file = OUTPUT_DIR.resolve(name + ".png");
    ImageIO.write(png, "png", file.toFile());
    assertThat(file).isNotEmptyFile();
  }

  private static int countColors(int[] argb) {

    Set<Integer> colors = new HashSet<>();
    for (int pixel : argb) {
      colors.add(pixel);
    }
    return colors.size();
  }
}
