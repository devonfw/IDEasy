package com.devonfw.ide.gui.core.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.devonfw.ide.gui.UIBasedApplicationTest;
import com.devonfw.ide.gui.core.context.GuiStateManager;

/**
 * Test of {@link UpdateService}.
 */
class UpdateServiceTest extends UIBasedApplicationTest {

  private GuiStateManager guiStateManager;

  @BeforeEach
  void setUp() {

    setTestContext("testProject", "project-1");
    this.guiStateManager = new GuiStateManager(getTestContext().getIdeRoot().toString());
  }

  /**
   * Creates a service that answers with the stubbed results, consumed in order for the settings check first and the migration check second. The last result is
   * repeated for further calls.
   */
  private UpdateService newService(List<Boolean> results) {

    return new UpdateService(this.guiStateManager) {

      @Override
      protected boolean determineSettingsUpdateRequired() {

        return next(results);
      }

      @Override
      protected boolean determineMigrationRequired() {

        return next(results);
      }
    };
  }

  private static boolean next(List<Boolean> results) {

    return results.size() > 1 ? results.remove(0) : results.get(0);
  }

  @Test
  void testSettingsRequiringAnUpdateOfferUpdate() {

    // arrange
    UpdateService service = newService(new ArrayList<>(List.of(Boolean.TRUE)));

    // act
    boolean available = service.checkForUpdate();

    // assert
    assertThat(available).isTrue();
    assertThat(service.isUpdateAvailable()).isTrue();
  }

  @Test
  void testUpToDateSettingsDoNotOfferUpdate() {

    // arrange
    UpdateService service = newService(new ArrayList<>(List.of(Boolean.FALSE)));

    // act
    boolean available = service.checkForUpdate();

    // assert
    assertThat(available).isFalse();
    assertThat(service.isUpdateAvailable()).isFalse();
  }

  /** A migration to a newer IDEasy version is an update even when the settings repository itself is up-to-date. */
  @Test
  void testRequiredMigrationOffersUpdate() {

    // arrange
    UpdateService service = newService(new ArrayList<>(List.of(Boolean.FALSE, Boolean.TRUE)));

    // act
    boolean available = service.checkForUpdate();

    // assert
    assertThat(available).isTrue();
  }

  /** A failing settings check must not hide a required migration, and vice versa. */
  @Test
  void testFailingSettingsCheckStillOffersMigration() {

    // arrange
    UpdateService service = new UpdateService(this.guiStateManager) {

      @Override
      protected boolean determineSettingsUpdateRequired() {

        throw new IllegalStateException("offline");
      }

      @Override
      protected boolean determineMigrationRequired() {

        return true;
      }
    };

    // act
    boolean available = service.checkForUpdate();

    // assert
    assertThat(available).isTrue();
  }

  /** Before any project is selected there is the IDE_ROOT context without any settings, so nothing could be updated. */
  @Test
  void testNoIdeHomeNeverOffersUpdate() {

    // arrange: a service on a manager whose context has no IDE_HOME
    UpdateService service = new UpdateService(this.guiStateManager) {

      @Override
      protected boolean hasProject() {

        return false;
      }

      @Override
      protected boolean determineSettingsUpdateRequired() {

        throw new IllegalStateException("must not be evaluated without a project");
      }

      @Override
      protected boolean determineMigrationRequired() {

        throw new IllegalStateException("must not be evaluated without a project");
      }
    };

    // act
    boolean available = service.checkForUpdate();

    // assert
    assertThat(available).isFalse();
    assertThat(service.isUpdateAvailable()).isFalse();
  }

  /** The service is not bound to a project: it has to re-read the currently selected one on every check. */
  @Test
  void testContextIsReadOnEveryCheck() throws Exception {

    // arrange
    List<Boolean> results = new ArrayList<>(List.of(Boolean.TRUE, Boolean.FALSE));
    UpdateService service = new UpdateService(this.guiStateManager) {

      @Override
      protected boolean determineSettingsUpdateRequired() {

        return results.remove(0);
      }

      @Override
      protected boolean determineMigrationRequired() {

        return false;
      }
    };

    String project = this.guiStateManager.getProjectNames().getFirst();
    this.guiStateManager.switchContext(project, "main");
    boolean first = service.checkForUpdate();

    // assert
    assertThat(first).isTrue();
    assertThat(this.guiStateManager.getCurrentContext().getWorkspacePath()).endsWith(Path.of("workspaces", "main"));

    // arrange + act: switching the workspace has to be picked up by the next check
    this.guiStateManager.switchContext(project, "foo-test-0");
    boolean second = service.checkForUpdate();

    // assert
    assertThat(second).isFalse();
    assertThat(this.guiStateManager.getCurrentContext().getWorkspacePath()).endsWith(Path.of("workspaces", "foo-test-0"));
  }
}
