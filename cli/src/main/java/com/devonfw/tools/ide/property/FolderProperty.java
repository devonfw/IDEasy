package com.devonfw.tools.ide.property;

import java.nio.file.Path;

import com.devonfw.tools.ide.commandlet.AbstractCommandlet;
import com.devonfw.tools.ide.completion.CompletionCandidateCollector;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.validation.PropertyValidator;

/**
 * {@link PathProperty} for a folder (directory).
 */
public class FolderProperty extends PathProperty {

  /**
   * The constructor.
   *
   * @param name the {@link #getName() property name}.
   * @param required the {@link #isRequired() required flag}.
   * @param alias the {@link #getAlias() property alias}.
   * @param mustExist the {@link #isPathRequiredToExist() required to exist flag}.
   */
  public FolderProperty(String name, boolean required, String alias, boolean mustExist) {

    this(name, required, alias, mustExist, null);
  }

  /**
   * The constructor.
   *
   * @param name the {@link #getName() property name}.
   * @param required the {@link #isRequired() required flag}.
   * @param alias the {@link #getAlias() property alias}.
   * @param mustExist the {@link #isPathRequiredToExist() required to exist flag}.
   * @param validator the {@link PropertyValidator} used to {@link #validate() validate} the {@link #getValue() value}.
   */
  public FolderProperty(String name, boolean required, String alias, boolean mustExist, PropertyValidator<Path> validator) {

    super(name, required, alias, mustExist, validator);
  }

  @Override
  public Path parse(String valueAsString, IdeContext context) {

    return Path.of(expandTilde(valueAsString, context));
  }

  @Override
  protected void completeValue(String arg, IdeContext context, AbstractCommandlet commandlet, CompletionCandidateCollector collector) {

    super.completeValue(expandTilde(arg, context), context, commandlet, collector);
  }

  /**
   * Expands a leading {@code ~} against the user home directory; shells do not expand {@code ~} inside an argument value (e.g. {@code --project=~/foo}), so
   * this is resolved here for both parsing and auto-completion.
   *
   * @param path the path to expand.
   * @param context the {@link IdeContext}.
   * @return the path with a leading {@code ~} resolved against the user home, or the given path unchanged.
   */
  private static String expandTilde(String path, IdeContext context) {

    if ((path == null) || path.isEmpty()) {
      return path;
    }
    if ("~".equals(path) || path.startsWith("~/")) {
      return context.getUserHome() + path.substring(1);
    }
    return path;
  }

  @Override
  protected boolean isPathRequiredToBeFolder() {

    return true;
  }

}
