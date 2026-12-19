package com.devonfw.ide.gui.feature.tool.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javafx.scene.Group;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.util.WaitForAsyncUtils;

import com.devonfw.ide.gui.UIBasedApplicationTest;
import com.devonfw.ide.gui.core.context.GuiContextChangeListener;
import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.helper.FxHelper;
import com.devonfw.ide.gui.core.mainwindow.MainWindowView;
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
      this.stage.setScene(new Scene((Parent) tab.getContent(), 800, 600));
      viewModels.add(toolConfigTab.getViewModel());
    });
    return viewModels.getFirst();
  }

  private static ToolConfiguration tool(String name, boolean enabled) {

    ToolConfiguration tool = new ToolConfiguration(name);
    tool.setEnabled(enabled);
    tool.setConfiguredVersion("1.0.0");
    tool.setAvailableVersions(List.of("1.0.0", "2.0.0"));
    return tool;
  }

  /**
   * Refocusing Tool Configuration must keep only the original tab listening for workspace changes.
   */
  @Test
  void testRefocusingToolConfigKeepsOnlyTheOpenTabListening() {

    interact(() -> {
      AtomicInteger activeListeners = new AtomicInteger();
      GuiStateManager guiStateManager = new GuiStateManager(this.ideRoot.toString()) {
        @Override
        public void addGuiContextChangeListener(GuiContextChangeListener listener) {
          super.addGuiContextChangeListener(listener);
          activeListeners.incrementAndGet();
        }

        @Override
        public void removeGuiContextChangeListener(GuiContextChangeListener listener) {
          super.removeGuiContextChangeListener(listener);
          activeListeners.decrementAndGet();
        }
      };
      MainWindowViewModel mainWindowViewModel = new MainWindowViewModel(guiStateManager);
      MainWindowView window = new MainWindowView(mainWindowViewModel, guiStateManager);
      this.stage.getScene().setRoot(window);
      window.applyCss();
      TabPane tabPane = FxHelper.lookup(window, "#tabPane");
      mainWindowViewModel.openToolConfigTab();
      Tab original = tabPane.getSelectionModel().getSelectedItem();
      mainWindowViewModel.openLauncherTab();
      mainWindowViewModel.openToolConfigTab();

      assertThat(tabPane.getSelectionModel().getSelectedItem()).isSameAs(original);
      assertThat(tabPane.getTabs()).hasSize(2);
      assertThat(activeListeners.get()).isOne();
      tabPane.getTabs().remove(original);
      assertThat(activeListeners.get()).isZero();
    });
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
