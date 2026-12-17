package com.devonfw.ide.gui.feature.ide.launcher;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.testfx.util.WaitForAsyncUtils;

import com.devonfw.ide.gui.UIBasedApplicationTest;
import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.context.IdeGuiContext;
import com.devonfw.ide.gui.core.mainwindow.MainWindowView;
import com.devonfw.ide.gui.core.mainwindow.MainWindowViewModel;
import com.devonfw.ide.gui.core.model.ToolConfiguration;
import com.devonfw.ide.gui.core.service.CommandletService;
import com.devonfw.tools.ide.tool.ide.IdeToolCommandlet;

/** Quickstart interactions in the launcher, using a copied project and a recording commandlet service. */
class IdeLauncherTabTest extends UIBasedApplicationTest {

  private final List<String> commands = new ArrayList<>();
  private Consumer<Runnable> finishCommand = Runnable::run;
  private GuiStateManager state;

  @Override
  public void start(Stage stage) {
    setTestContext("testProject", "project-0");
    this.state = new GuiStateManager(getTestContext().getIdeRoot().toString(), getTestContext()) {
      @Override
      public CommandletService getCommandletService() {
        return new CommandletService(this) {
          @Override
          public void runCommandlet(String commandlet, Runnable onFinished) {
            commands.add(commandlet);
            finishCommand.accept(onFinished);
          }
        };
      }
    };
    stage.setScene(new Scene(new MainWindowView(new MainWindowViewModel(this.state), this.state), 850, 600));
    stage.show();
  }

  @Test
  void testRecentIdeFollowsWorkspaceAndOpensItsSettings() throws Exception {
    IdeGuiContext context = this.state.switchContext("project-0", "main");
    context.getStartContext().setOfflineMode(true);
    Instant now = Instant.now();
    markLaunch(context, "intellij", now.minusSeconds(7200));
    markLaunch(context, "eclipse", now.minusSeconds(3600));

    interact(() -> this.state.getTabFactory().openLauncherTab());
    Label name = lookup("#recentName").queryAs(Label.class);
    WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> lookup("#recentCard").query().isVisible());
    Assertions.assertThat(name.getText()).isEqualTo("Eclipse");
    Assertions.assertThat(lookup("#lastUsed").queryAs(Label.class).getText()).contains("1");
    interact(() -> lookup("#recentRun").queryAs(Button.class).fire());
    Assertions.assertThat(this.commands).containsExactly("eclipse");

    interact(() -> this.state.switchContext("project-0", "foo-test-0"));
    Assertions.assertThat(lookup("#recentCard").query().isVisible()).isFalse();
    interact(() -> this.state.switchContext("project-0", "main"));
    WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> lookup("#recentCard").query().isVisible());

    interact(() -> lookup("#recentSettings").queryAs(Button.class).fire());
    ListView<ToolConfiguration> tools = lookup("#toolsList").queryListView();
    Assertions.assertThat(tools.getSelectionModel().getSelectedItem().getToolName()).isEqualTo("eclipse");
  }

  private void markLaunch(IdeGuiContext context, String name, Instant time) throws IOException {
    IdeToolCommandlet ide = (IdeToolCommandlet) context.getCommandletManager().getCommandlet(name);
    Path marker = ide.getLastLaunchFile();
    Files.createDirectories(marker.getParent());
    Files.createFile(marker);
    Files.setLastModifiedTime(marker, FileTime.from(time));
  }

  @Test
  void testUpdateAvailableForWorkspaceWithHintForOutdatedSettings() throws Exception {
    // The copied project has a settings repository and no recorded settings commit.
    this.state.switchContext("project-0", "main");
    IdeLauncherTab launcher = new IdeLauncherTab(this.state);
    interact(() -> this.state.getEventBus().sendEvent(launcher.createTabChangeEvent()));
    Button update = lookup("#updateButton").queryAs(Button.class);
    Label hint = lookup("#updateHint").queryAs(Label.class);
    WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, hint::isVisible);
    interact(update::fire);
    Assertions.assertThat(this.commands).containsExactly("update");

    interact(() -> this.state.switchContext("project-1", "main"));
    // The hint is also hidden while the new project's settings check is still pending.
    WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS,
        () -> WaitForAsyncUtils.asyncFx(() -> launcher.getViewModel().updateAvailableProperty().get() != null).get());
    Assertions.assertThat(lookup("#quickstart").query().isVisible()).isTrue();
    Assertions.assertThat(lookup("#updateCard").query().isVisible()).isTrue();
    Assertions.assertThat(hint.isVisible()).isFalse();
    interact(update::fire);
    Assertions.assertThat(this.commands).containsExactly("update", "update");
  }

  @Test
  void testQuickstartHiddenUntilWorkspaceSelected() throws Exception {
    Path main = this.state.getIdeRootDir().resolve("project-1/workspaces/main");
    Files.move(main, main.resolveSibling("dev"));
    ComboBox<String> projects = lookup("#projects").queryComboBox();
    ComboBox<String> workspaces = lookup("#workspaces").queryComboBox();
    interact(() -> projects.getSelectionModel().select("project-0"));
    interact(() -> this.state.getTabFactory().openLauncherTab());
    WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> lookup("#quickstart").query().isVisible());

    interact(() -> projects.getSelectionModel().select("project-1"));
    Assertions.assertThat(workspaces.getValue()).isNull();
    Assertions.assertThat(lookup("#quickstart").query().isVisible()).isFalse();

    interact(() -> projects.getSelectionModel().select("project-0"));
    WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> lookup("#quickstart").query().isVisible());
  }

  @Test
  void testReopenedLauncherBlocksUpdateUntilItFinishes() throws Exception {
    List<Runnable> pending = new ArrayList<>();
    this.finishCommand = pending::add;
    this.state.switchContext("project-0", "main");
    interact(() -> this.state.getTabFactory().openLauncherTab());
    WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> lookup("#updateCard").query().isVisible());
    interact(() -> lookup("#updateButton").queryAs(Button.class).fire());

    interact(() -> lookup("#tabPane").queryAs(TabPane.class).getTabs().clear());
    interact(() -> lookup("#openLauncherButton").queryAs(Button.class).fire());
    WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> lookup("#updateCard").query().isVisible());
    Button update = lookup("#updateButton").queryAs(Button.class);
    interact(update::fire);
    Assertions.assertThat(this.commands).containsExactly("update");
    Assertions.assertThat(update.isDisabled()).isTrue();

    interact(pending.getFirst()::run);
    Assertions.assertThat(update.isDisabled()).isFalse();
  }
}
