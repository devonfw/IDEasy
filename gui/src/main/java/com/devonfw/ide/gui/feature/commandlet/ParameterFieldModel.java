package com.devonfw.ide.gui.feature.commandlet;

import java.util.ArrayList;
import java.util.List;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import com.devonfw.tools.ide.property.BooleanProperty;
import com.devonfw.tools.ide.property.FileProperty;
import com.devonfw.tools.ide.property.FolderProperty;
import com.devonfw.tools.ide.property.PathProperty;
import com.devonfw.tools.ide.property.Property;
import com.devonfw.tools.ide.property.ToolProperty;
import com.devonfw.tools.ide.property.VersionProperty;

public class ParameterFieldModel {

  public enum FieldType {
    TEXT,
    FILE,
    FOLDER,
    CHECKBOX,
    VERSION,
    TOOL
  }

  private final Property<?> property;

  private final String displayName;

  private final boolean required;

  private final FieldType fieldType;

  private final StringProperty value = new SimpleStringProperty();

  private final ObservableList<String> versionCandidates = FXCollections.observableArrayList();

  public ParameterFieldModel(Property<?> property) {
    this.property = property;
    this.displayName = buildDisplayName(property);
    this.required = property.isRequired();
    this.fieldType = determineType(property);
  }

  public Property<?> getProperty() {
    return this.property;
  }

  public String getDisplayName() {
    return this.required ? this.displayName + " *" : this.displayName;
  }

  public StringProperty valueProperty() {
    return this.value;
  }

  public FieldType getType() {
    return this.fieldType;
  }

  private static FieldType determineType(Property<?> property) {

    if (property instanceof BooleanProperty) {
      return FieldType.CHECKBOX;
    }
    if (property instanceof FolderProperty) {
      return FieldType.FOLDER;
    }
    if (property instanceof FileProperty) {
      return FieldType.FILE;
    }
    if (property instanceof PathProperty) {
      return FieldType.FOLDER;
    }
    if (property instanceof ToolProperty) {
      return FieldType.TOOL;
    }
    if (property instanceof VersionProperty) {
      return FieldType.VERSION;
    }
    return FieldType.TEXT;
  }

  private String buildDisplayName(Property<?> property) {
    String name = property.getName();
    String alias = property.getAlias();
    if (property.isOption()) {
      if (alias != null && !alias.isEmpty()) {
        return name + " (" + alias + ")";
      }
      return name;
    }
    return property.getNameOrAlias();
  }

  public List<String> toCliArguments() {
    List<String> result = new ArrayList<>();
    String value = this.value.get();
    if (value == null || value.isBlank()) {
      return result;
    }
    if (this.property.isOption()) {
      if (this.fieldType == FieldType.CHECKBOX) {
        if (Boolean.parseBoolean(value)) {
          result.add(this.property.getName());
        }
      } else {
        result.add(this.property.getName());
        result.add(value);
      }
    } else if (this.property.isMultiValued()) {
      for (String arg : splitArgs(value)) {
        result.add(arg);
      }
    } else {
      result.add(value);
    }
    return result;
  }

  public ObservableList<String> getVersionCandidates() {
    return this.versionCandidates;
  }

  public void setVersionCandidates(List<String> version) {
    this.versionCandidates.setAll(version);
  }

  private List<String> splitArgs(String commandLine) {
    List<String> arguments = new ArrayList<>();
    StringBuilder current = new StringBuilder();
    boolean quoted = false;
    boolean hasToken = false;
    boolean escaped = false;
    for (int i = 0; i < commandLine.length(); i++) {
      char c = commandLine.charAt(i);
      if (escaped) {
        current.append(c);
        escaped = false;
      } else if (quoted && c == '\\' && i + 1 < commandLine.length()) {
        escaped = true;
      } else if (c == '"') {
        quoted = !quoted;
        hasToken = true;
      } else if (!quoted && Character.isWhitespace(c)) {
        if (hasToken) {
          arguments.add(current.toString());
          current.setLength(0);
          hasToken = false;
        }
      } else {
        current.append(c);
        hasToken = true;
      }
    }
    if (hasToken) {
      arguments.add(current.toString());
    }
    return arguments;
  }

  public boolean isRequired() {
    return this.required;
  }
}
