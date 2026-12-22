package com.devonfw.ide.gui.feature.home;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javafx.scene.Group;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.stage.Stage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.devonfw.ide.gui.UIBasedApplicationTest;
import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.event.TabChangeEvent;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.environment.IdeSystemTestImpl;

/**
 * Tests for {@link HomeTab}.
 */
class HomeTabTest extends UIBasedApplicationTest {

  @TempDir
  Path ideRoot;

  @TempDir
  Path userHome;

  private final Locale originalLocale = Locale.getDefault();

  private final List<Tab> emittedTabs = new ArrayList<>();

  private GuiStateManager guiStateManager;

  private Tab tab;

  @Override
  public void start(Stage stage) {

    stage.setScene(new Scene(new Group()));
    stage.show();
  }

  @AfterEach
  void restoreLocale() {

    Locale.setDefault(this.originalLocale);
  }

  private void createHomeTab(Locale locale) {

    interact(() -> {
      Locale.setDefault(locale);
      IdeTestContext nlsContext = new IdeTestContext();
      nlsContext.setSystem(new IdeSystemTestImpl());
      nlsContext.setUserHome(this.userHome);
      this.guiStateManager = new GuiStateManager(this.ideRoot.toString(), nlsContext);
      this.guiStateManager.getEventBus().addListener(TabChangeEvent.class, event -> this.emittedTabs.add(event.tab()));
      this.tab = new HomeTab(this.guiStateManager).createTabChangeEvent().tab();
    });
  }

  private Button button(String id) {

    Parent content = (Parent) ((ScrollPane) this.tab.getContent()).getContent();
    return (Button) content.lookup("#" + id);
  }

  @Test
  void testHomeTabIsTitledAndNotClosable() {

    createHomeTab(Locale.ENGLISH);

    assertThat(this.tab.getUserData()).isEqualTo("tab.home");
    assertThat(this.tab.getText()).isEqualTo("Home");
    assertThat(this.tab.isClosable()).isFalse();
  }

  @Test
  void testHomeTabIsTranslatedToGerman() {

    createHomeTab(Locale.GERMAN);

    assertThat(this.tab.getText()).isEqualTo("Start");
    assertThat(button("homeOpenLauncherButton").getText()).isEqualTo("IDE-Launcher öffnen");
    assertThat(button("homeOpenToolConfigButton").getText()).isEqualTo("Tools konfigurieren");
  }

  @Test
  void testLauncherButtonOpensTheLauncherTab() {

    createHomeTab(Locale.ENGLISH);

    interact(() -> button("homeOpenLauncherButton").fire());

    assertThat(this.emittedTabs).extracting(Tab::getUserData).containsExactly("tab.ide_launcher");
  }

  @Test
  void testToolConfigButtonFollowsTheWorkspaceSelection() {

    createHomeTab(Locale.ENGLISH);
    assertThat(button("homeOpenToolConfigButton").isDisabled()).isTrue();

    interact(() -> this.guiStateManager.workspaceSelectedProperty().set(true));
    assertThat(button("homeOpenToolConfigButton").isDisabled()).isFalse();

    interact(() -> button("homeOpenToolConfigButton").fire());
    assertThat(this.emittedTabs).extracting(Tab::getUserData).containsExactly("tab.tool_config");
  }
}
