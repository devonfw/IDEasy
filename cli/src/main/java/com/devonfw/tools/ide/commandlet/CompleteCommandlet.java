package com.devonfw.tools.ide.commandlet;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.devonfw.tools.ide.cli.CliArguments;
import com.devonfw.tools.ide.completion.CompletionCandidate;
import com.devonfw.tools.ide.completion.CompletionCandidateCollector;
import com.devonfw.tools.ide.completion.CompletionCandidateCollectorDefault;
import com.devonfw.tools.ide.context.AbstractIdeContext;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.property.StringProperty;

/**
 * {@link AbstractCommandlet} for auto-completion.
 */
public final class CompleteCommandlet extends AbstractCommandlet {

  /** The name of the complete commandlet. */
  public static final String NAME = "complete";

  /** Hint printed after completion warnings: the output desynchronizes the line editor of the calling shell, so the input line must be cleared (Ctrl-C). */
  private static final String CONTINUATION_HINT = "Press Ctrl-C to clear the current input line and continue.";

  /** {@link StringProperty} with the current CLI arguments to complete. */
  public final StringProperty args;

  /**
   * The constructor.
   *
   * @param context the {@link IdeContext}.
   */
  public CompleteCommandlet(IdeContext context) {

    super(context);
    addKeyword(getName());
    this.args = add(new StringProperty("", false, true, "args"));
  }

  @Override
  public String getName() {

    return NAME;
  }

  @Override
  public boolean isIdeRootRequired() {

    return false;
  }

  @Override
  public boolean isProcessableOutput() {

    return true;
  }

  @Override
  protected void doRun() {
    String[] argsArray = this.args.asArray();
    CliArguments arguments = CliArguments.ofCompletion(argsArray);
    Set<String> alreadyProvided = new HashSet<>();
    for (int i = 0; i < argsArray.length - 1; i++) {
      alreadyProvided.add(argsArray[i]);
    }
    AbstractIdeContext abstractContext = (AbstractIdeContext) this.context;
    CompletionCandidateCollector collector = new CompletionCandidateCollectorDefault(this.context, alreadyProvided);
    List<CompletionCandidate> candidates = abstractContext.complete(arguments, collector, true);
    for (CompletionCandidate candidate : candidates) {
      System.out.print(candidate.text()); // checkstyle:ignore SystemOut - completion output must reach stdout even when logging is disabled
      System.out.print('\n'); // checkstyle:ignore SystemOut - raw newline (not println) avoids a CR char in bash completion on Windows
    }
    // completion warnings go to stderr (logging is suppressed here, see #2915); each warning on a fresh line, followed by the Ctrl-C hint because the
    // output desynchronizes the line editor of the calling shell
    List<String> warnings = abstractContext.drainCompletionWarnings();
    if (!warnings.isEmpty()) {
      for (String warning : warnings) {
        System.err.println(); // checkstyle:ignore SystemOut - start the warning on a fresh line
        System.err.println(abstractContext.formatCompletionWarning(warning)); // checkstyle:ignore SystemOut - warning to stderr, not stdout
      }
      System.err.println(CONTINUATION_HINT); // checkstyle:ignore SystemOut - hint to stderr, not stdout
    }
  }
}
