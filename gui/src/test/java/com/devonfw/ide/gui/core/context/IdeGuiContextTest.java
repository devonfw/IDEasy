package com.devonfw.ide.gui.core.context;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.devonfw.ide.gui.core.event.GuiEventBus;
import com.devonfw.tools.ide.cli.CliAbortException;
import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.commandlet.update.UpdateCommandlet;
import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.environment.IdeSystem;
import com.devonfw.tools.ide.git.GitContext;
import com.devonfw.tools.ide.migration.IdeMigrator;

/** Tests for command execution in the GUI. */
class IdeGuiContextTest extends AbstractIdeContextTest {

  private IdeGuiContext context;

  @BeforeEach
  void setUp() {

    IdeTestContext project = newContext("testProject", "project-0");
    project.setProjectVersion(new IdeMigrator().getTargetVersion());
    project.getSystem().getProperties().setProperty("user.home", project.getUserHome().toString());
    this.context = new IdeGuiContext(project.getStartContext(), project.getWorkspacePath(), new TaskManager(new GuiEventBus())) {
      @Override
      public IdeSystem getSystem() {
        return project.getSystem();
      }

      @Override
      public GitContext getGitContext() {
        return project.getGitContext();
      }
    };
  }

  @Test
  void testInteractiveInputAborts() {

    assertThatExceptionOfType(CliAbortException.class).isThrownBy(() -> this.context.askForInput("Choose a value", "default"));
    assertThatExceptionOfType(CliAbortException.class).isThrownBy(() -> this.context.askToContinue("Continue?"))
        .withMessageContaining("terminal");
  }

  @Test
  void testUpdateReportsFailedTemplateAndSucceedsOnRetry() throws IOException {

    this.context.getCommandletManager().getCommandlet(UpdateCommandlet.class).skipTools.setValue(true);
    Path template = this.context.getSettingsPath().resolve("templates/example.txt");
    Files.createDirectories(template.getParent());
    Files.writeString(template, "example");
    // A directory at the destination prevents this one template from being written.
    Path target = Files.createDirectory(this.context.getIdeHome().resolve("example.txt"));

    assertThatExceptionOfType(CliException.class).isThrownBy(() -> this.context.runCommandlet("update"))
        .withMessageContaining("Instantiate template");
    Files.delete(target);
    this.context.runCommandlet("update");
    assertThat(target).hasContent("example");
  }
}
