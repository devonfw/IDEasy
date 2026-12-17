package com.devonfw.tools.ide.property;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.devonfw.tools.ide.completion.CompletionCandidate;
import com.devonfw.tools.ide.completion.CompletionCandidateCollectorDefault;
import com.devonfw.tools.ide.context.IdeTestContext;

/**
 * Tests value auto-completion of a {@link FolderProperty} for an empty value (the {@code --project=} form, issue #2822) where the path has no file name.
 */
class FolderPropertyTest extends Assertions {

  @Test
  void testCompleteValueWithEmptyValueCompletesFolder() {

    // arrange
    IdeTestContext context = new IdeTestContext();
    FolderProperty property = new FolderProperty("--project", false, null, false);
    CompletionCandidateCollectorDefault collector = new CompletionCandidateCollectorDefault(context);
    // act - an empty value (a bare "--project=" the user is completing) must complete the current folder instead of crashing
    // assert - pre-fix this threw an NPE because Path.of("").getFileName() is null
    assertThatCode(() -> property.completeValue("", context, null, collector)).doesNotThrowAnyException();
  }

  /**
   * Tests that completing an existing folder (with or without a trailing slash) descends into it and offers its children, so the user can walk into
   * sub-folders by just pressing Tab (previously the trailing slash was dropped and the folder's own name was re-offered in its parent).
   */
  @Test
  void testCompleteValueDescendsIntoExistingFolder(@TempDir Path tempDir) throws Exception {

    // arrange
    Path root = Files.createDirectory(tempDir.resolve("root"));
    Files.createDirectory(root.resolve("alpha"));
    Files.createDirectory(root.resolve("beta"));
    FolderProperty property = new FolderProperty("--project", false, null, false);
    IdeTestContext context = new IdeTestContext();
    for (String arg : new String[] { root.toString() + "/", root.toString() }) {
      CompletionCandidateCollectorDefault collector = new CompletionCandidateCollectorDefault(context);
      // act
      property.completeValue(arg, context, null, collector);
      List<CompletionCandidate> candidates = collector.getCandidates();
      // assert - the children of the existing folder are offered (descending), not the folder's own name in its parent
      assertThat(candidates).extracting(CompletionCandidate::text).contains(root.resolve("alpha").toString(), root.resolve("beta").toString());
    }
  }

  /**
   * Tests that hidden (dot) entries are not offered when completing a folder, so the completion list is not polluted with {@code .git}, {@code .idea},
   * {@code .mvn}, etc.
   */
  @Test
  void testCompleteValueFiltersHiddenEntries(@TempDir Path tempDir) throws Exception {

    // arrange
    Path root = Files.createDirectory(tempDir.resolve("root"));
    Files.createDirectory(root.resolve("visible"));
    Files.createDirectory(root.resolve(".hidden"));
    FolderProperty property = new FolderProperty("--project", false, null, false);
    IdeTestContext context = new IdeTestContext();
    CompletionCandidateCollectorDefault collector = new CompletionCandidateCollectorDefault(context);
    // act
    property.completeValue(root.toString(), context, null, collector);
    List<CompletionCandidate> candidates = collector.getCandidates();
    // assert
    assertThat(candidates).extracting(CompletionCandidate::text)
        .contains(root.resolve("visible").toString())
        .doesNotContain(root.resolve(".hidden").toString());
  }

  /**
   * Tests that hidden entries are still offered when the user explicitly types a dot prefix (e.g. {@code --project=/.h<Tab>}), so the hidden-file filter
   * does not prevent completing them on purpose.
   */
  @Test
  void testCompleteValueOffersHiddenEntriesForDotPrefix(@TempDir Path tempDir) throws Exception {

    // arrange
    Path root = Files.createDirectory(tempDir.resolve("root"));
    Files.createDirectory(root.resolve(".hidden"));
    FolderProperty property = new FolderProperty("--project", false, null, false);
    IdeTestContext context = new IdeTestContext();
    CompletionCandidateCollectorDefault collector = new CompletionCandidateCollectorDefault(context);
    // act
    property.completeValue(root.toString() + "/.h", context, null, collector);
    // assert
    assertThat(collector.getCandidates()).extracting(CompletionCandidate::text).contains(root.resolve(".hidden").toString());
  }

  /**
   * Tests that completing a folder that cannot be read (e.g. no permission) does not crash the completion but degrades gracefully: no candidates, no
   * exception, and a completion warning telling the user why nothing was suggested (instead of the previous hard crash with a non-zero exit).
   */
  @Test
  void testCompleteValueOfUnreadableFolderDegradesGracefully(@TempDir Path tempDir) throws Exception {

    // arrange - a property whose folder listing fails (simulating an unreadable folder, e.g. no permission)
    Path root = Files.createDirectory(tempDir.resolve("root"));
    Files.createDirectory(root.resolve("child"));
    IdeTestContext context = new IdeTestContext();
    FolderProperty property = new FolderProperty("--project", false, null, false) {

      @Override
      protected java.util.stream.Stream<Path> listFolder(Path folder) throws java.io.IOException {

        throw new java.io.IOException("simulated unreadable folder");
      }
    };
    CompletionCandidateCollectorDefault collector = new CompletionCandidateCollectorDefault(context);
    // act + assert - no exception escapes (previously an IllegalStateException), no candidates, and a completion warning is emitted
    assertThatCode(() -> property.completeValue(root.toString(), context, null, collector)).doesNotThrowAnyException();
    assertThat(collector.getCandidates()).isEmpty();
    assertThat(context.drainCompletionWarnings()).isNotEmpty();
  }

}
