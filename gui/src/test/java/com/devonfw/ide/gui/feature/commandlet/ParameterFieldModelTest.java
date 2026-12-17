package com.devonfw.ide.gui.feature.commandlet;

import java.util.List;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.property.BooleanProperty;
import com.devonfw.tools.ide.property.FileProperty;
import com.devonfw.tools.ide.property.FolderProperty;
import com.devonfw.tools.ide.property.PathProperty;
import com.devonfw.tools.ide.property.StringProperty;
import com.devonfw.tools.ide.property.ToolProperty;
import com.devonfw.tools.ide.property.VersionProperty;

/**
 * Unit test of {@link ParameterFieldModel}.
 */
public class ParameterFieldModelTest extends Assertions {

  @Test
  public void testFieldTypeDetection() {
    assertThat(new ParameterFieldModel(new BooleanProperty("--force", false, "-f")).getType())
        .isEqualTo(ParameterFieldModel.FieldType.CHECKBOX);
    assertThat(new ParameterFieldModel(new FolderProperty("", true, "folder", false)).getType())
        .isEqualTo(ParameterFieldModel.FieldType.FOLDER);
    assertThat(new ParameterFieldModel(new FileProperty("", true, "file", false)).getType())
        .isEqualTo(ParameterFieldModel.FieldType.FILE);
    assertThat(new ParameterFieldModel(new PathProperty("", false, "path", false)).getType())
        .isEqualTo(ParameterFieldModel.FieldType.FOLDER);
    assertThat(new ParameterFieldModel(new ToolProperty("", true, "tool")).getType())
        .isEqualTo(ParameterFieldModel.FieldType.TOOL);
    assertThat(new ParameterFieldModel(new VersionProperty("", false, "version")).getType())
        .isEqualTo(ParameterFieldModel.FieldType.VERSION);
    assertThat(new ParameterFieldModel(new StringProperty("", false, "value")).getType())
        .isEqualTo(ParameterFieldModel.FieldType.TEXT);
  }

  @Test
  public void testDisplayName() {
    assertThat(new ParameterFieldModel(new StringProperty("", true, "value")).getDisplayName())
        .isEqualTo("value *");
    assertThat(new ParameterFieldModel(new StringProperty("", false, "value")).getDisplayName())
        .isEqualTo("value");
    assertThat(new ParameterFieldModel(new BooleanProperty("--force", false, "-f")).getDisplayName())
        .isEqualTo("--force (-f)");
  }

  @Test
  public void testToCliArgumentsValue() {
    ParameterFieldModel field = new ParameterFieldModel(new StringProperty("", true, "value"));
    field.valueProperty().set("3.9.4");
    assertThat(field.toCliArguments()).containsExactly("3.9.4");
  }

  @Test
  public void testToCliArgumentsBlankValue() {
    ParameterFieldModel field = new ParameterFieldModel(new StringProperty("", true, "value"));
    field.valueProperty().set("  ");
    assertThat(field.toCliArguments()).isEmpty();
  }

  @Test
  public void testToCliArgumentsOptionWithValue() {
    ParameterFieldModel field = new ParameterFieldModel(new StringProperty("-edition", false, "-e"));
    field.valueProperty().set("2025.1");
    assertThat(field.toCliArguments()).containsExactly("-edition", "2025.1");
  }

  @Test
  public void testToCliArgumentsOptionUnchecked() {
    ParameterFieldModel field = new ParameterFieldModel(new StringProperty("-edition", false, "-e"));
    field.valueProperty().set("");
    assertThat(field.toCliArguments()).isEmpty();
  }

  @Test
  public void testToCliArgumentsCheckboxChecked() {
    ParameterFieldModel field = new ParameterFieldModel(new BooleanProperty("--force", false, "-f"));
    field.valueProperty().set("true");
    assertThat(field.toCliArguments()).containsExactly("--force");
  }

  @Test
  public void testToCliArgumentsCheckboxUnchecked() {
    ParameterFieldModel field = new ParameterFieldModel(new BooleanProperty("--force", false, "-f"));
    field.valueProperty().set("false");
    assertThat(field.toCliArguments()).isEmpty();
  }

  @Test
  public void testVersionCandidates() {
    ParameterFieldModel field = new ParameterFieldModel(new VersionProperty("", false, "version"));
    assertThat(field.getVersionCandidates()).isEmpty();
    field.setVersionCandidates(List.of("2025.1", "2024.3"));
    assertThat(field.getVersionCandidates()).containsExactly("2025.1", "2024.3");
  }
}
