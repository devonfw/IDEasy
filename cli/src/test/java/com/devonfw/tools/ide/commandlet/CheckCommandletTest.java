package com.devonfw.tools.ide.commandlet;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.commandlet.check.CheckCommandlet;
import com.devonfw.tools.ide.commandlet.check.ecosystem.Ecosystem;
import com.devonfw.tools.ide.commandlet.check.ecosystem.EcosystemDetector;
import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.io.FileAccess;
import com.devonfw.tools.ide.log.IdeLogEntry;

/**
 * Test of {@link CheckCommandlet}
 */
public class CheckCommandletTest extends AbstractIdeContextTest {

  /**
   * Test that {@code ide check} does not fail if the CWD is not inside a git repository.
   */
  @Test
  void testCheckWithoutGitRepoOnlyWarns(@TempDir Path tempDir) {

    IdeTestContext context = newContext(tempDir);
    CheckCommandlet check = new CheckCommandlet(context);

    check.run();

    assertThat(context).log().hasEntries(
        IdeLogEntry.ofWarning("This does not seem to be a git repository (no .git folder found in " + tempDir + " or any parent directory).")
    );
  }

  /**
   * Test that {@code ide check} reports a missing .gitignore and fails (exit code 1) without --fix.
   */
  @Test
  void testCheckMissingGitignoreWithoutFix(@TempDir Path tempDir) throws IOException {

    Files.createDirectory(tempDir.resolve(".git"));
    IdeTestContext context = newContext(tempDir);
    CheckCommandlet check = new CheckCommandlet(context);

    assertThrows(CliException.class, check::run);
    // findRepositoryRoot resolves symlinks, so /var and /private/var must not be compared as different paths.
    Path gitignore = context.getFileAccess().toRealPath(tempDir).resolve(".gitignore");
    assertThat(gitignore).doesNotExist();
    assertThat(context).log().hasEntries(IdeLogEntry.ofWarning(gitignore + ": No .gitignore found in repository root."));
  }

  /**
   * Test that {@code ide check --fix} creates a missing .gitignore with rules.
   */
  @Test
  void testCheckMissingGitignoreWithFix(@TempDir Path tempDir) throws IOException {

    Files.createDirectory(tempDir.resolve(".git"));
    IdeTestContext context = newContext(tempDir);
    CheckCommandlet check = new CheckCommandlet(context);
    check.fix.setValue(true);

    check.run();

    Path gitignore = tempDir.resolve(".gitignore");
    assertThat(gitignore).exists();
    List<String> lines = Files.readAllLines(gitignore);
    assertThat(lines).contains(".*", "!.gitignore");
  }

  /**
   * Test that {@code ide check} detects missing rules in an existing .gitignore and fails without --fix.
   */
  @Test
  void testCheckExistingGitignoreMissingRulesWithoutFix(@TempDir Path tempDir) throws IOException {

    Files.createDirectory(tempDir.resolve(".git"));
    Files.writeString(tempDir.resolve(".gitignore"), "target/\n");
    IdeTestContext context = newContext(tempDir);
    CheckCommandlet check = context.getCommandletManager().getCommandlet(CheckCommandlet.class);

    assertThrows(CliException.class, check::run);
    List<String> lines = Files.readAllLines(tempDir.resolve(".gitignore"));
    assertThat(lines).containsExactly("target/");
  }

  /**
   * Test that {@code ide check --fix} appends missing rules to an existing .gitignore.
   */
  @Test
  void testCheckExistingGitignoreMissingRulesWithFix(@TempDir Path tempDir) throws IOException {

    Files.createDirectory(tempDir.resolve(".git"));
    Files.writeString(tempDir.resolve(".gitignore"), "target/\n");
    IdeTestContext context = newContext(tempDir);
    CheckCommandlet check = context.getCommandletManager().getCommandlet(CheckCommandlet.class);
    check.fix.setValue(true);

    check.run();

    List<String> lines = Files.readAllLines(tempDir.resolve(".gitignore"));
    assertThat(lines).contains("target/", ".*", "!.gitignore");
  }

  /**
   * Test that {@code ide check} passes without issues if the .gitignore already has both baseline rule
   */
  @Test
  void testCheckPassesWhenGitignoreAlreadyValid(@TempDir Path tempDir) throws IOException {

    Files.createDirectory(tempDir.resolve(".git"));
    Files.writeString(tempDir.resolve(".gitignore"), ".*\n!.gitignore\n");
    IdeTestContext context = newContext(tempDir);
    CheckCommandlet check = context.getCommandletManager().getCommandlet(CheckCommandlet.class);
    check.fix.setValue(true);

    check.run();

    assertThat(context).log().hasEntries(IdeLogEntry.ofSuccess("No issues found."));
  }

  /**
   * Test that {@code ide check --all} detects all repositories across all workspaces and fails without --fix if they lack a .gitignore.
   */
  @Test
  void testCheckAllDetectsAllRepositoriesAcrossWorkspaces(@TempDir Path tempDir) throws IOException {

    Path ideHome = tempDir;
    Path repoA = ideHome.resolve("workspaces").resolve("main").resolve("testRepoA");
    Path repoB = ideHome.resolve("workspaces").resolve("dev").resolve("testRepoB");
    Path settings = ideHome.resolve("settings");
    newGitRepo(repoA);
    newGitRepo(repoB);
    newGitRepo(settings);

    Path cwd = repoA;
    IdeTestContext context = newContext(cwd);
    context.setCwd(cwd, IdeContext.WORKSPACE_MAIN, ideHome);
    CheckCommandlet check = new CheckCommandlet(context);
    check.all.setValue(true);

    assertThrows(CliException.class, check::run);
    assertThat(context).logAtWarning().hasMessageContaining(repoA.resolve(".gitignore").toString());
    assertThat(context).logAtWarning().hasMessageContaining(repoB.resolve(".gitignore").toString());
  }

  /**
   * Test that {@code ide check --all --fix} creates a .gitignore in every detected repository and does not touch repositories above the CWD (e.g. the settings
   * repository).
   */
  @Test
  void testCheckAllWithFixCreatesGitignoreInAllRepositories(@TempDir Path tempDir) throws IOException {

    Path ideHome = tempDir;
    Path repoA = ideHome.resolve("workspaces").resolve("main").resolve("testRepoA");
    Path repoB = ideHome.resolve("workspaces").resolve("dev").resolve("testRepoB");
    Path settings = ideHome.resolve("settings");
    newGitRepo(repoA);
    newGitRepo(repoB);
    newGitRepo(settings);
    Files.writeString(repoA.resolve("pom.xml"), "<project/>");
    Files.writeString(repoA.resolve("Main.java"), "class Main {}");

    Path cwd = repoA;
    IdeTestContext context = newContext(cwd);
    context.setCwd(cwd, IdeContext.WORKSPACE_MAIN, ideHome);
    CheckCommandlet check = new CheckCommandlet(context);
    check.all.setValue(true);
    check.fix.setValue(true);

    check.run();

    assertThat(repoA.resolve(".gitignore")).exists();
    assertThat(repoB.resolve(".gitignore")).exists();
    assertThat(settings.resolve(".gitignore")).doesNotExist();
    assertThat(Files.readAllLines(repoA.resolve(".gitignore"))).contains("target/", "release.properties", "*.class");
  }

  /**
   * Test that {@code ide check --all} succeeds without issues if no repository is found.
   */
  @Test
  void testCheckAllWithoutRepositoriesSucceeds(@TempDir Path tempDir) throws IOException {

    Path ideHome = tempDir;
    Path cwd = ideHome.resolve("workspaces").resolve("main").resolve("empty");
    Files.createDirectories(cwd);
    IdeTestContext context = newContext(cwd);
    context.setCwd(cwd, IdeContext.WORKSPACE_MAIN, ideHome);
    CheckCommandlet check = new CheckCommandlet(context);
    check.all.setValue(true);

    check.run();

    assertThat(context).log().hasEntries(IdeLogEntry.ofSuccess("No issues found."));
  }

  /**
   * Test that {@code ide check --all} scans the IDEasy workspaces when the CWD is outside them.
   */
  @Test
  void testCheckAllFromOutsideWorkspacesScansWorkspaces(@TempDir Path tempDir) throws IOException {

    Path ideHome = tempDir.resolve("ide");
    Path repoA = ideHome.resolve("workspaces").resolve("main").resolve("testRepoA");
    Path repoB = ideHome.resolve("workspaces").resolve("dev").resolve("testRepoB");
    Path externalRepo = tempDir.resolve("externalRepo");
    newGitRepo(repoA);
    newGitRepo(repoB);
    newGitRepo(externalRepo);

    IdeTestContext context = newContext(externalRepo);
    context.setCwd(externalRepo, IdeContext.WORKSPACE_MAIN, ideHome);
    CheckCommandlet check = new CheckCommandlet(context);
    check.all.setValue(true);
    check.fix.setValue(true);

    check.run();

    assertThat(repoA.resolve(".gitignore")).exists();
    assertThat(repoB.resolve(".gitignore")).exists();
    assertThat(externalRepo.resolve(".gitignore")).doesNotExist();
    assertThat(context).logAtInfo().hasMessage("Found 2 repository root(s) to check.");
  }

  /**
   * Test that {@code ide check --all} uses the CWD if no workspaces base path is available.
   */
  @Test
  void testCheckAllUsesCwdAsFallback(@TempDir Path tempDir) throws IOException {

    Path repo = tempDir.resolve("repository");
    newGitRepo(repo);

    IdeTestContext context = newContext(repo);
    CheckCommandlet check = new CheckCommandlet(context);
    check.all.setValue(true);
    check.fix.setValue(true);

    check.run();

    assertThat(repo.resolve(".gitignore")).exists();
    assertThat(context).logAtInfo().hasMessage("Found 1 repository root(s) to check.");
  }

  /**
   * Test that detected ecosystems contribute their recommended patterns to the .gitignore check.
   */
  @Test
  void testCheckReportsMissingPatternsForDetectedEcosystems(@TempDir Path tempDir) throws IOException {

    Files.createDirectory(tempDir.resolve(".git"));
    Path sourceFolder = Files.createDirectories(tempDir.resolve("src"));
    Files.writeString(tempDir.resolve("pom.xml"), "<project/>");
    Files.writeString(sourceFolder.resolve("Main.java"), "class Main {}");
    Files.writeString(sourceFolder.resolve("app.js"), "");
    Files.writeString(sourceFolder.resolve("app.ts"), "");
    Files.writeString(sourceFolder.resolve("app.py"), "");
    Files.writeString(tempDir.resolve(".gitignore"), ".*\n!.gitignore\ntarget/\n");
    IdeTestContext context = newContext(tempDir);
    CheckCommandlet check = context.getCommandletManager().getCommandlet(CheckCommandlet.class);

    assertThrows(CliException.class, check::run);

    assertThat(context).logAtInfo().hasMessageContaining("Detected ecosystem Java.");
    assertThat(context).logAtInfo().hasMessageContaining("Detected ecosystem JavaScript.");
    assertThat(context).logAtInfo().hasMessageContaining("Detected ecosystem TypeScript.");
    assertThat(context).logAtInfo().hasMessageContaining("Detected ecosystem Python.");
    assertThat(context).logAtInfo().hasMessageContaining("Detected ecosystem Maven.");
    assertThat(context).logAtWarning().hasMessageContaining("Missing rule \"*.class\" in .gitignore.");
    assertThat(context).logAtWarning().hasMessageContaining("Missing rule \"node_modules/\" in .gitignore.");
    assertThat(context).logAtWarning().hasMessageContaining("Missing rule \"__pycache__/\" in .gitignore.");
    assertThat(context).logAtWarning().hasMessageContaining("Missing rule \"*.pyc\" in .gitignore.");
    assertThat(context).logAtWarning().hasMessageContaining("Missing rule \"*.pyo\" in .gitignore.");
    assertThat(context).logAtWarning().hasMessageContaining("Missing rule \"release.properties\" in .gitignore.");
  }

  /**
   * Test that {@code ide check --fix} adds patterns recommended for detected ecosystems.
   */
  @Test
  void testFixAddsPatternsForDetectedEcosystems(@TempDir Path tempDir) throws IOException {

    Files.createDirectory(tempDir.resolve(".git"));
    Files.writeString(tempDir.resolve("pom.xml"), "<project/>");
    Files.writeString(tempDir.resolve("Main.java"), "class Main {}");
    IdeTestContext context = newContext(tempDir);
    CheckCommandlet check = context.getCommandletManager().getCommandlet(CheckCommandlet.class);
    check.fix.setValue(true);

    check.run();

    List<String> lines = Files.readAllLines(tempDir.resolve(".gitignore"));
    assertThat(lines).contains(".*", "!.gitignore", "target/", "release.properties", "*.class", "*.jar", "*.hprof", "*.war", "*.ear");

    check.fix.setValue(false);
    check.run();
    assertThat(context).logAtSuccess().hasMessage("No issues found.");
  }

  /**
   * Test that ecosystem detection stops traversing once all supported ecosystems have been found.
   */
  @Test
  void testEcosystemDetectionStopsAfterFindingAllSupportedEcosystems(@TempDir Path tempDir) throws IOException {

    Path javaFile = Files.createFile(tempDir.resolve("Example.java"));
    Path javascriptFile = Files.createFile(tempDir.resolve("app.js"));
    Path typescriptFile = Files.createFile(tempDir.resolve("app.ts"));
    Path pythonFile = Files.createFile(tempDir.resolve("app.py"));
    Path mavenFile = Files.createFile(tempDir.resolve("pom.xml"));
    Path unvisitedDirectory = Files.createDirectory(tempDir.resolve("unvisited"));

    FileAccess fileAccess = org.mockito.Mockito.mock(FileAccess.class);
    when(fileAccess.listChildren(eq(tempDir), any()))
        .thenReturn(List.of(javaFile, javascriptFile, typescriptFile, pythonFile, mavenFile, unvisitedDirectory));

    Set<Ecosystem> detected = EcosystemDetector.detect(tempDir, fileAccess);

    assertThat(detected).extracting(Ecosystem::getName)
        .containsExactlyInAnyOrder("Java", "JavaScript", "TypeScript", "Python", "Maven");
    verify(fileAccess, never()).listChildren(eq(unvisitedDirectory), any());
  }

  /**
   * Test that ecosystem detection ignores files inside directories recommended for exclusion.
   */
  @Test
  void testEcosystemDetectionIgnoresIgnoredDirectories(@TempDir Path tempDir) throws IOException {

    Path targetDirectory = Files.createDirectories(tempDir.resolve("target/site"));
    Files.createFile(targetDirectory.resolve("generated.js"));
    Path hiddenDirectory = Files.createDirectories(tempDir.resolve(".generated"));
    Files.createFile(hiddenDirectory.resolve("hidden.js"));

    Set<Ecosystem> detected = EcosystemDetector.detect(tempDir, newContext(tempDir).getFileAccess());

    assertThat(detected).extracting(Ecosystem::getName).doesNotContain("JavaScript");
  }


  /**
   * Creates a fake git repository at the given directory (i.e. creates the directory along with a {@code .git} sub-directory).
   *
   * @param repositoryRoot the {@link Path} of the repository to create.
   * @return the {@link Path} of the created {@code .git} folder.
   * @throws IOException if the directories could not be created.
   */
  private Path newGitRepo(Path repositoryRoot) throws IOException {

    return Files.createDirectories(repositoryRoot.resolve(".git"));
  }
}
