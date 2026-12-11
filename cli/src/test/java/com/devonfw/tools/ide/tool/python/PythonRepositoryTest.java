package com.devonfw.tools.ide.tool.python;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.version.VersionIdentifier;

/**
 * Test of {@link PythonRepository}.
 */
public class PythonRepositoryTest extends AbstractIdeContextTest {

  /** Canned {@code uv python list} entries (cpython plus a pypy that must be filtered out). */
  private static final List<PythonUvListEntry> ENTRIES = List.of(
      new PythonUvListEntry("3.14.6", "cpython"),
      new PythonUvListEntry("3.13.14", "cpython"),
      new PythonUvListEntry("3.11.4", "cpython"),
      new PythonUvListEntry("7.3.17", "pypy"));

  /**
   * Creates a {@link PythonRepository} whose {@code uv python list} interaction is stubbed via the {@link PythonRepository#fetchUvPythonList()} seam.
   *
   * @param context the test {@link IdeContext}.
   * @return the {@link PythonRepository}.
   */
  private PythonRepository repositoryWithVersions(IdeTestContext context) {

    return new PythonRepository(context) {
      @Override
      protected List<PythonUvListEntry> fetchUvPythonList() {

        return ENTRIES;
      }
    };
  }

  @Test
  public void testGetSortedVersionsComesFromUvAndDropsNonCpython() {

    // arrange
    IdeTestContext context = newContext(PROJECT_BASIC);

    // act
    List<VersionIdentifier> versions = repositoryWithVersions(context).getSortedVersions("python", "python", null);

    // assert
    assertThat(versions).containsExactly(
        VersionIdentifier.ofRequired("3.14.6"),
        VersionIdentifier.ofRequired("3.13.14"),
        VersionIdentifier.ofRequired("3.11.4"));
    // PyPy must not leak in as a python version
    assertThat(versions).doesNotContain(VersionIdentifier.ofRequired("7.3.17"));
  }

  @Test
  public void testResolveVersionPatternFindsPlatformSpecificBuild() {

    // arrange
    IdeTestContext context = newContext(PROJECT_BASIC);

    // act
    VersionIdentifier resolved = repositoryWithVersions(context).resolveVersion("python", "python", VersionIdentifier.ofRequired("3.14*"), null);

    // assert
    assertThat(resolved).isEqualTo(VersionIdentifier.ofRequired("3.14.6"));
  }

  @Test
  public void testGetSortedVersionsIsEmptyWhenUvNotInstalled() {

    // arrange: a plain context where uv is not installed. The real fetchUvPythonList() hits the isInstalled() guard and yields nothing.
    IdeTestContext context = newContext(PROJECT_BASIC);
    PythonRepository repository = new PythonRepository(context);

    // act
    List<VersionIdentifier> versions = repository.getSortedVersions("python", "python", null);

    // assert: no candidates (a warning is logged instead) and no (auto-)install was triggered
    assertThat(versions).isEmpty();
  }

  /**
   * Tests that the missing {@code uv} is reported as a <em>completion warning</em> and not only as a log message: the {@code complete} commandlet suppresses
   * logging (processable output), so a plain {@code LOG.warn} never reaches the user while auto-completing. See <a href=
   * "https://github.com/devonfw/IDEasy/issues/2915">#2915</a>.
   */
  @Test
  public void testGetSortedVersionsEmitsCompletionWarningWhenUvNotInstalled() {

    // arrange
    IdeTestContext context = newContext(PROJECT_BASIC);
    PythonRepository repository = new PythonRepository(context);

    // act
    List<VersionIdentifier> versions = repository.getSortedVersions("python", "python", null);

    // assert
    assertThat(versions).isEmpty();
    assertThat(context.drainCompletionWarnings())
        .anySatisfy(warning -> assertThat(warning).contains("uv").contains("ide install uv"));
  }

  /**
   * Tests that a collected completion warning is drained only once, so the {@code complete} commandlet cannot emit it twice.
   */
  @Test
  public void testCompletionWarningsAreDrainedOnlyOnce() {

    // arrange
    IdeTestContext context = newContext(PROJECT_BASIC);
    new PythonRepository(context).getSortedVersions("python", "python", null);

    // act
    List<String> first = context.drainCompletionWarnings();
    List<String> second = context.drainCompletionWarnings();

    // assert
    assertThat(first).isNotEmpty();
    assertThat(second).isEmpty();
  }

  @Test
  public void testGetSortedEditionsIsToolNameOnly() {

    // arrange
    IdeTestContext context = newContext(PROJECT_BASIC);
    PythonRepository repository = new PythonRepository(context);

    // act & assert
    assertThat(repository.getSortedEditions("python")).containsExactly("python");
  }
}
