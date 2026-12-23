package com.devonfw.ide.gui.feature.tool.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javafx.scene.Group;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.util.WaitForAsyncUtils;

import com.devonfw.ide.gui.UIBasedApplicationTest;
import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.event.TabChangeEvent;
import com.devonfw.ide.gui.core.mainwindow.MainWindowViewModel;
import com.devonfw.ide.gui.core.model.ToolConfiguration;

/**
 * Tests for {@link ToolConfigTab} together with its {@link ToolConfigViewModel} and {@link ToolConfigView}.
 * <p>
 * No project is selected, so no background lookup against the tool repository is triggered.
 */
class ToolConfigTabTest extends UIBasedApplicationTest {

  @TempDir
  Path ideRoot;

  private Stage stage;

  private Tab toolConfigTab;

  private final List<Tab> emittedTabs = new ArrayList<>();

  @Override
  public void start(Stage stage) {

    this.stage = stage;
    stage.setScene(new Scene(new Group()));
    stage.show();
  }

  private ToolConfigViewModel showToolConfigTab() {

    List<ToolConfigViewModel> viewModels = new ArrayList<>();
    interact(() -> {
      ToolConfigTab toolConfigTab = new ToolConfigTab(new GuiStateManager(this.ideRoot.toString()));
      Tab tab = toolConfigTab.createTabChangeEvent().tab();
      this.toolConfigTab = tab;
      this.stage.setScene(new Scene((Parent) tab.getContent(), 800, 600));
      viewModels.add(toolConfigTab.getViewModel());
    });
    return viewModels.getFirst();
  }

  /**
   * Changing a tool marks the tab as modified; reloading the configuration clears the indicator.
   */
  @Test
  void testChangingToolMarksTabModifiedAndReloadClearsModifiedState() {

    // Arrange
    ToolConfigViewModel viewModel = showToolConfigTab();
    ToolConfiguration intellij = tool("intellij", true);
    interact(() -> viewModel.getTools().setAll(intellij));

    // Act
    interact(() -> viewModel.changeEnabled(intellij, false));

    // Assert
    assertThat(viewModel.isModified()).isTrue();
    assertThat(this.toolConfigTab.getText()).endsWith(" *");

    // Act
    interact(viewModel::load);

    // Assert
    assertThat(viewModel.isModified()).isFalse();
    assertThat(this.toolConfigTab.getText()).doesNotEndWith(" *");
  }

  private static ToolConfiguration tool(String name, boolean enabled) {

    ToolConfiguration tool = new ToolConfiguration(name);
    tool.setEnabled(enabled);
    tool.setConfiguredVersion("1.0.0");
    tool.setAvailableVersions(List.of("1.0.0", "2.0.0"));
    return tool;
  }

  /**
   * Opening the tool config tab twice must publish the same, closable tab.
   */
  @Test
  @Disabled("The TabFactory no longer caches the tab. Re-enable once the generic handling of already open tabs is implemented, see #2837.")
  void testOpeningTwiceReusesTheSameTab() {

    interact(() -> {
      GuiStateManager guiStateManager = new GuiStateManager(this.ideRoot.toString());
      // like the main window: show the published tab in a tab pane unless it is already there
      TabPane tabPane = new TabPane();
      guiStateManager.getEventBus().addListener(TabChangeEvent.class, event -> {
        this.emittedTabs.add(event.tab());
        if (!tabPane.getTabs().contains(event.tab())) {
          tabPane.getTabs().add(event.tab());
        }
      });
      MainWindowViewModel mainWindowViewModel = new MainWindowViewModel(guiStateManager);
      mainWindowViewModel.openToolConfigTab();
      mainWindowViewModel.openToolConfigTab();
    });

    assertThat(this.emittedTabs).hasSize(2);
    assertThat(this.emittedTabs.get(1)).isSameAs(this.emittedTabs.getFirst());
    assertThat(this.emittedTabs.getFirst().getUserData()).isEqualTo("tab.tool_config");
    assertThat(this.emittedTabs.getFirst().isClosable()).isTrue();
  }

  /**
   * Rendering tools and entering an invalid version must disable saving until the version is fixed.
   */
  @Test
  void testInvalidVersionDisablesSaveUntilFixed() {

    ToolConfigViewModel viewModel = showToolConfigTab();
    ToolConfiguration intellij = tool("intellij", true);
    intellij.setSupportsEdition(true);
    intellij.setAvailableEditions(List.of("intellij", "ultimate"));
    intellij.setConfiguredEdition("intellij");
    ToolConfiguration mvn = tool("mvn", false);

    interact(() -> viewModel.getTools().setAll(intellij, mvn));
    WaitForAsyncUtils.waitForFxEvents();
    assertThat(viewModel.saveDisabledProperty().get()).isFalse();

    interact(() -> viewModel.changeVersion(intellij, "9.9.9", () -> {
    }));
    assertThat(viewModel.isInvalid(intellij)).isTrue();
    assertThat(viewModel.saveDisabledProperty().get()).isTrue();

    interact(() -> viewModel.changeVersion(intellij, "", () -> {
    }));
    assertThat(intellij.getConfiguredVersion()).isEqualTo("*");
    assertThat(viewModel.saveDisabledProperty().get()).isFalse();
  }

  /**
   * The controls of a rendered row must write back to the {@link ToolConfiguration}.
   */
  @Test
  void testRowControlsUpdateTheToolConfiguration() {

    ToolConfigViewModel viewModel = showToolConfigTab();
    ToolConfiguration intellij = tool("intellij", true);
    intellij.setSupportsEdition(true);
    intellij.setAvailableEditions(List.of("intellij", "ultimate"));
    intellij.setConfiguredEdition("intellij");
    interact(() -> viewModel.getTools().setAll(intellij));
    WaitForAsyncUtils.waitForFxEvents();

    List<ComboBox<String>> comboBoxes = new ArrayList<>();
    for (ComboBox<?> comboBox : lookup(".combo-box").queryAllAs(ComboBox.class)) {
      comboBoxes.add(asStringComboBox(comboBox));
    }
    assertThat(comboBoxes).hasSize(2);
    ComboBox<String> edition = comboBoxes.stream().filter(c -> c.getItems().contains("ultimate")).findFirst().orElseThrow();
    ComboBox<String> version = comboBoxes.stream().filter(c -> c != edition).findFirst().orElseThrow();

    // edition change
    interact(() -> edition.setValue("ultimate"));
    assertThat(intellij.getConfiguredEdition()).isEqualTo("ultimate");

    // lazy loading of the versions when the dropdown opens
    interact(() -> {
      version.show();
      version.hide();
    });
    assertThat(version.getItems()).containsExactly("1.0.0", "2.0.0");

    // validation when the version field loses focus
    interact(() -> {
      version.requestFocus();
      version.setValue("2.0.0");
      edition.requestFocus();
    });
    assertThat(intellij.getConfiguredVersion()).isEqualTo("2.0.0");

    // disabling the tool
    CheckBox enabled = lookup(".check-box").queryAs(CheckBox.class);
    interact(enabled::fire);
    assertThat(intellij.isEnabled()).isFalse();
  }

  @SuppressWarnings("unchecked")
  private static ComboBox<String> asStringComboBox(ComboBox<?> comboBox) {

    return (ComboBox<String>) comboBox;
  }

}
