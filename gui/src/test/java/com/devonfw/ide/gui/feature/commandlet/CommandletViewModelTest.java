package com.devonfw.ide.gui.feature.commandlet;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.devonfw.ide.gui.UIBasedApplicationTest;
import com.devonfw.ide.gui.core.context.GuiStateManager;

/**
 * Tests for {@link CommandletViewModel}.
 * <p>
 * The project/workspace is a synthetic structure in a temp directory so that no real IDEasy installation is required.
 */
public class CommandletViewModelTest extends UIBasedApplicationTest {

  private static final String PROJECT = "testProject";

  private static final String WORKSPACE = "main";

  @TempDir
  Path ideRoot;

  private GuiStateManager guiStateManager;

  private CommandletViewModel viewModel;

  @BeforeEach
  void setUp() throws Exception {
    Files.createDirectories(ideRoot.resolve(PROJECT).resolve("workspaces").resolve(WORKSPACE));
    this.guiStateManager = new GuiStateManager(ideRoot.toString());
    this.guiStateManager.switchContext(PROJECT, WORKSPACE);
    this.viewModel = new CommandletViewModel(this.guiStateManager);
  }

  @Test
  void testExecuteButtonDisabledUntilWorkspaceSelected() throws Exception {
    GuiStateManager manager = new GuiStateManager(ideRoot.toString());
    CommandletViewModel model = new CommandletViewModel(manager);
    assertThat(model.isExecuteButtonDisabledProperty().get()).isTrue();
    manager.switchContext(PROJECT, WORKSPACE);
    assertThat(model.isExecuteButtonDisabledProperty().get()).isFalse();
  }

  @Test
  void testSuggestionsFilteredByQuery() {
    this.viewModel.updateSuggestions("");
    assertThat(this.viewModel.getSuggestions()).isNotEmpty();
    this.viewModel.updateSuggestions("install");
    assertThat(this.viewModel.getSuggestions()).contains("install").hasSize(4);
    this.viewModel.updateSuggestions("zzz");
    assertThat(this.viewModel.getSuggestions()).isEmpty();
  }

  @Test
  void testSelectToolCommandletShowsArgumentsField() {
    this.viewModel.selectSuggestion("mvn");
    assertThat(this.viewModel.getParameters()).hasSize(1);
    assertThat(this.viewModel.getParameters().getFirst().getType()).isEqualTo(ParameterFieldModel.FieldType.TEXT);
  }

  @Test
  void testSelectInstallShowsToolAndVersionField() {
    this.viewModel.selectSuggestion("install");
    assertThat(this.viewModel.getParameters()).hasSize(2);
    assertThat(this.viewModel.getParameters().get(0).getType()).isEqualTo(ParameterFieldModel.FieldType.TOOL);
    assertThat(this.viewModel.getParameters().get(1).getType()).isEqualTo(ParameterFieldModel.FieldType.VERSION);
  }

  @Test
  void testBuildArgumentsPrefixesCommandletName() {
    this.viewModel.selectSuggestion("install");
    assertThat(this.viewModel.buildArguments("install")).containsExactly("install");
  }

  @Test
  void testBuildArgumentsAppendsFieldValues() {
    this.viewModel.selectSuggestion("install");
    this.viewModel.getParameters().get(0).valueProperty().set("intellij");
    this.viewModel.getParameters().get(1).valueProperty().set("2025.1");
    assertThat(this.viewModel.buildArguments("install")).containsExactly("install", "intellij", "2025.1");
  }

  @Test
  void testBuildArgumentsSplitsMultivaluedToolArguments() {
    this.viewModel.selectSuggestion("mvn");
    this.viewModel.getParameters().getFirst().valueProperty().set("clean test");
    assertThat(this.viewModel.buildArguments("mvn")).containsExactly("mvn", "clean", "test");
  }
}
