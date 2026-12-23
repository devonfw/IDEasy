package com.devonfw.ide.gui.feature.commandlet;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import com.devonfw.ide.gui.core.context.GuiContextChangeListener;
import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.context.IdeGuiContext;
import com.devonfw.ide.gui.core.helper.FxHelper;
import com.devonfw.ide.gui.core.service.CommandletService;
import com.devonfw.ide.gui.core.service.ToolConfigurationService;
import com.devonfw.ide.gui.core.tab.TabViewModel;
import com.devonfw.tools.ide.commandlet.AbstractCommandlet;
import com.devonfw.tools.ide.property.KeywordProperty;
import com.devonfw.tools.ide.property.Property;
import com.devonfw.tools.ide.property.ToolProperty;
import com.devonfw.tools.ide.tool.AbstractToolCommandlet;

/**
 * View model of the commandlet tab. It exposes the available commandlets, the selected commandlet, the entered parameters and the execute button state.
 */
public class CommandletViewModel extends TabViewModel {

  private static final String TAB_TITLE_KEY = "tab.commandlet";

  private final CommandletService commandletService;

  private final ToolConfigurationService toolConfigurationService;

  private final List<String> allCommandlets = new ArrayList<>();

  private final StringProperty query = new SimpleStringProperty("");

  private final ObservableList<ParameterFieldModel> parameters = FXCollections.observableArrayList();

  private String loadedCommandlet;

  private final BooleanProperty isExecuteButtonDisabled = new SimpleBooleanProperty();

  private final GuiContextChangeListener contextChangeListener = _ -> load();

  private final ObservableList<String> suggestions = FXCollections.observableArrayList();

  private final BooleanProperty requiredFieldsMissing = new SimpleBooleanProperty(false);

  private final javafx.beans.value.ChangeListener<String> queryListener = (_, _, newText) -> loadPropertiesForm(newText);

  /**
   * Creates the view model and loads the commandlets of the currently selected project.
   *
   * @param guiStateManager the app-wide selection and context holder.
   */
  public CommandletViewModel(GuiStateManager guiStateManager) {
    super(guiStateManager);
    this.commandletService = guiStateManager.getCommandletService();
    this.toolConfigurationService = this.guiStateManager.getToolConfigurationService();

    this.query.addListener(this.queryListener);

    // The execute button stays disabled until a project/workspace is selected, mirroring the IDE launcher.
    this.isExecuteButtonDisabled.bind(
        this.guiStateManager.workspaceSelectedProperty().not()
            .or(this.query.isEmpty())
            .or(commandletIsUnknown())
            .or(requiredFieldsMissing));
    this.guiStateManager.addGuiContextChangeListener(this.contextChangeListener);
    load();
  }

  private BooleanBinding commandletIsUnknown() {
    return Bindings.createBooleanBinding(() -> this.query.get().trim().isEmpty()
        || !this.allCommandlets.contains(this.query.get().trim()), this.query);
  }

  private void reevaluateRequiredFields() {
    boolean missing = false;
    for (ParameterFieldModel field : this.parameters) {
      String value = field.valueProperty().get();
      if (field.isRequired() && (value == null || value.isBlank())) {
        missing = true;
        break;
      }
    }
    this.requiredFieldsMissing.set(missing);
  }

  /**
   * Loads the commandlets of the currently selected project. If no workspace is selected yet, the list is cleared and filled again once a workspace becomes
   * available (via the context-change listener).
   */
  public void load() {
    IdeGuiContext context = this.guiStateManager.getCurrentContext();
    this.allCommandlets.clear();
    if (context == null) {
      this.parameters.clear();
      return;
    }
    for (AbstractCommandlet commandlet : context.getCommandletManager().getCommandlets()) {
      this.allCommandlets.add(commandlet.getName());
    }
    updateSuggestions(this.query.get());
    loadPropertiesForm(this.query.get());
  }

  private void loadPropertiesForm(String commandlet) {
    commandlet = (commandlet == null) ? "" : commandlet.trim();
    if (commandlet.equals(this.loadedCommandlet)) {
      return;
    }
    this.loadedCommandlet = commandlet;
    this.parameters.clear();
    IdeGuiContext context = this.guiStateManager.getCurrentContext();
    AbstractCommandlet commandletObj = (context != null) ? context.getCommandletManager().getCommandlet(commandlet) : null;
    if (commandletObj == null) {
      return;
    }

    ParameterFieldModel toolField = null;
    ParameterFieldModel versionField = null;
    for (Property<?> property : commandletObj.getProperties()) {
      if (property instanceof KeywordProperty) {
        continue;
      }
      ParameterFieldModel field = new ParameterFieldModel(property);
      if (field.getType() == ParameterFieldModel.FieldType.CHECKBOX) {
        field.valueProperty().set(String.valueOf(((com.devonfw.tools.ide.property.BooleanProperty) property).isTrue()));
      } else if (property.getValueAsString() != null) {
        field.valueProperty().set(property.getValueAsString());
      }
      if (property instanceof ToolProperty) {
        toolField = field;
      } else if (field.getType() == ParameterFieldModel.FieldType.VERSION) {
        versionField = field;
      }

      field.valueProperty().addListener((_, _, _) -> reevaluateRequiredFields());
      this.parameters.add(field);
    }
    wireVersionField(toolField, versionField);
    reevaluateRequiredFields();
  }

  void updateSuggestions(String text) {
    this.suggestions.setAll(filter(text));
  }

  private List<String> filter(String text) {
    if (text == null || text.isBlank()) {
      return this.allCommandlets;
    }

    String needle = text.trim().toLowerCase();
    List<String> matches = new ArrayList<>();
    for (String commandlet : this.allCommandlets) {
      if (commandlet.toLowerCase().contains(needle)) {
        matches.add(commandlet);
      }
    }

    matches.sort((a, b) -> {
      boolean aExact = a.equalsIgnoreCase(text.trim());
      boolean bExact = b.equalsIgnoreCase(text.trim());
      return Boolean.compare(bExact, aExact);
    });
    return matches;
  }

  /**
   * Releases the resources of this view model, i.e. removes the context-change listener that reloads the commandlet list. Called when the tab is closed.
   */
  public void dispose() {
    this.guiStateManager.removeGuiContextChangeListener(this.contextChangeListener);
    this.query.removeListener(this.queryListener);
  }

  @Override
  public String getTabTitleKey() {
    return TAB_TITLE_KEY;
  }

  public BooleanProperty isExecuteButtonDisabledProperty() {
    return this.isExecuteButtonDisabled;
  }

  /**
   * Builds the argument array for the CLI from the selected commandlet and the user's space-separated parameters.
   *
   * @param commandlet the selected commandlet name.
   * @return the command-line arguments (commandlet name followed by the individual parameters).
   */
  public String[] buildArguments(String commandlet) {
    List<String> arguments = new ArrayList<>();
    arguments.add(commandlet);
    IdeGuiContext context = this.guiStateManager.getCurrentContext();

    if (context != null) {
      AbstractCommandlet commandletObj = context.getCommandletManager().getCommandlet(commandlet);
      if (commandletObj != null) {
        boolean firstKeyword = true;
        for (Property<?> property : commandletObj.getProperties()) {
          if (property instanceof KeywordProperty) {
            if (!firstKeyword) {
              arguments.add(((KeywordProperty) property).getOptionName());
            }
            firstKeyword = false;
          }
        }
      }
    }
    for (ParameterFieldModel field : this.parameters) {
      arguments.addAll(field.toCliArguments());
    }
    return arguments.toArray(new String[0]);
  }

  /**
   * Executes the selected commandlet with the entered parameters in the currently selected project/workspace context.
   */
  public void execute() {
    String commandlet = this.query.get().trim();
    if (commandlet.isEmpty()) {
      return;
    }
    this.commandletService.runCommandlet(buildArguments(commandlet));
  }

  public ObservableList<String> getSuggestions() {
    return this.suggestions;
  }

  public void selectSuggestion(String commandlet) {
    this.query.set(commandlet);
  }

  public ObservableList<ParameterFieldModel> getParameters() {
    return this.parameters;
  }

  public Path getWorkingDirectory() {
    IdeGuiContext context = this.guiStateManager.getCurrentContext();
    return (context != null) ? context.getCwd() : null;
  }

  private void wireVersionField(ParameterFieldModel toolField, ParameterFieldModel versionField) {
    if (versionField == null) {
      return;
    }
    if (toolField != null) {
      toolField.valueProperty().addListener((_, _, toolName) -> loadVersionCandidates(toolName, toolField, versionField));
    }
    loadVersionCandidates(toolField != null ? toolField.valueProperty().get() : null, toolField, versionField);
  }

  private void loadVersionCandidates(String toolName, ParameterFieldModel toolField, ParameterFieldModel versionField) {
    if (toolName == null || toolName.isBlank()) {
      return;
    }
    final String requestedTool = toolName.trim();
    final List<String> loadedVersions = new ArrayList<>();
    FxHelper.runInBackground(
        () -> loadedVersions.addAll(fetchVersions(requestedTool)),
        () -> {
          String currentTool = (toolField != null) ? toolField.valueProperty().get() : requestedTool;
          if (this.parameters.contains(versionField) && Objects.equals(currentTool, requestedTool)) {
            versionField.setVersionCandidates(loadedVersions);
          }
        });
  }

  private List<String> fetchVersions(String toolName) {
    IdeGuiContext context = this.guiStateManager.getCurrentContext();
    if (context == null) {
      return List.of();
    }
    AbstractToolCommandlet tool = context.getCommandletManager().getToolCommandlet(toolName);
    if (tool == null) {
      return List.of();
    }
    List<String> editions = this.toolConfigurationService.loadEditionsForTool(toolName, context);
    if (editions.isEmpty()) {
      return List.of();
    }
    String edition = editions.getFirst();
    String configuredEdition = tool.getConfiguredEdition();
    if (configuredEdition != null && editions.contains(configuredEdition)) {
      edition = configuredEdition;
    }
    return this.toolConfigurationService.loadVersionsForSelectedEdition(toolName, edition, context);
  }
}
