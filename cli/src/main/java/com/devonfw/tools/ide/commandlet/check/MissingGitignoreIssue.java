package com.devonfw.tools.ide.commandlet.check;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.devonfw.tools.ide.context.IdeContext;

/**
 * A {@link CheckIssue} reporting that the repository root has no {@code .gitignore} file. When fixed, creates
 * a minimal {@code .gitignore} containing the rules ({@code .*} and {@code !.gitignore}).
 */
public class MissingGitignoreIssue extends CheckIssue {

  /** The file name of the git-ignore file. */
  public static final String GITIGNORE = ".gitignore";

  private final Set<String> additionalPatterns;

  /**
   * The constructor.
   *
   * @param repositoryRoot the {@link Path} to the (missing) {@code .gitignore} file in the repository root.
   * @param additionalPatterns additional patterns recommended for detected ecosystems.
   */
  public MissingGitignoreIssue(Path repositoryRoot, Set<String> additionalPatterns) {
    super(repositoryRoot.resolve(GITIGNORE), "No " + GITIGNORE + " found in repository root.");
    this.additionalPatterns = Set.copyOf(additionalPatterns);
  }

  @Override
  public boolean isFixable() {
    return true;
  }

  @Override
  public boolean fix(IdeContext context) {

    List<String> lines = new ArrayList<>(List.of(".*", "!" + GITIGNORE));
    lines.addAll(this.additionalPatterns);
    context.getFileAccess().writeFileLines(lines, getPath());
    return true;
  }
}
