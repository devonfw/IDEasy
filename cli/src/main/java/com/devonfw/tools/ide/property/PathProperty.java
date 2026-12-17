package com.devonfw.tools.ide.property;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import com.devonfw.tools.ide.commandlet.AbstractCommandlet;
import com.devonfw.tools.ide.completion.CompletionCandidateCollector;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.validation.PropertyValidator;
import com.devonfw.tools.ide.validation.ValidationResult;
import com.devonfw.tools.ide.validation.ValidationState;

/**
 * {@link Property} with {@link Path} as {@link #getValueType() value type}.
 */
public class PathProperty extends Property<Path> {

  private final boolean mustExist;

  /**
   * The constructor.
   *
   * @param name the {@link #getName() property name}.
   * @param required the {@link #isRequired() required flag}.
   * @param mustExist the {@link #isPathRequiredToExist() required to exist flag}.
   * @param alias the {@link #getAlias() property alias}.
   */
  public PathProperty(String name, boolean required, String alias, boolean mustExist) {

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
  public PathProperty(String name, boolean required, String alias, boolean mustExist, PropertyValidator<Path> validator) {

    super(name, required, alias, false, validator);
    this.mustExist = mustExist;
  }

  @Override
  public Class<Path> getValueType() {

    return Path.class;
  }

  @Override
  public Path parse(String valueAsString, IdeContext context) {

    return Path.of(valueAsString);
  }

  @Override
  public ValidationResult validate() {
    ValidationState state = new ValidationState(this.getNameOrAlias());
    for (Path path : this.value) {
      if (path != null && Files.exists(path)) {
        if (isPathRequiredToBeFile() && !Files.isRegularFile(path)) {
          state.addErrorMessage("Path " + path + " is not a file.");
        } else if (isPathRequiredToBeFolder() && !Files.isDirectory(path)) {
          state.addErrorMessage("Path " + path + " is not a folder.");
        }
      } else if (isPathRequiredToExist()) {
        state.addErrorMessage("Path " + path + " does not exist.");
      }
    }
    state.add(super.validate());
    return state;
  }

  /**
   * @return {@code true} if the {@link Path} {@link #getValue() value} must {@link Files#exists(Path, java.nio.file.LinkOption...) exist} if set, {@code false}
   *     otherwise.
   */
  protected boolean isPathRequiredToExist() {

    return this.mustExist;
  }

  /**
   * @return {@code true} if the {@link Path} {@link #getValue() value} must be a {@link Files#isDirectory(Path, java.nio.file.LinkOption...) folder} if it
   *     exists, {@code false} otherwise.
   */
  protected boolean isPathRequiredToBeFolder() {

    return false;
  }

  /**
   * @return {@code true} if the {@link Path} {@link #getValue() value} must be a {@link Files#isRegularFile(Path, java.nio.file.LinkOption...) file} if it
   *     exists, {@code false} otherwise.
   */
  protected boolean isPathRequiredToBeFile() {

    return false;
  }

  @Override
  protected void completeValue(String arg, IdeContext context, AbstractCommandlet commandlet, CompletionCandidateCollector collector) {

    Path path = Path.of(arg);
    // an existing directory is descended into (its children are offered); a non-existing or partial path is completed in its parent folder
    if (Files.isDirectory(path)) {
      completeValuesFromFolder(path, "", context, commandlet, collector);
    }
    else {
      Path parent = path.getParent();
      //set a default parent directory when unable to obtain the parent directory
      if (parent == null) {
        parent = Path.of(".");
      }
      Path fileName = path.getFileName();
      // an empty value (a bare option like "--project=" being completed) has no file name - complete all entries of the parent folder
      String filename = (fileName != null) ? fileName.toString() : "";
      completeValuesFromFolder(parent, filename, context, commandlet, collector);
    }
  }

  /**
   * @param folder the {@link Path} to the directory where to search for the file.
   * @param filename the filename (prefix) to complete.
   * @param context the {@link IdeContext}.
   * @param commandlet the owning {@link AbstractCommandlet}.
   * @param collector the {@link CompletionCandidateCollector}.
   */
  protected void completeValuesFromFolder(Path folder, String filename, IdeContext context, AbstractCommandlet commandlet,
      CompletionCandidateCollector collector) {

    if (Files.isDirectory(folder)) {
      try (Stream<Path> children = listFolder(folder)) {
        children.filter(child -> isValidPath(child, filename))
            .forEach(child -> collector.add(getPathForCompletion(child, context, commandlet), null, this, commandlet));
      } catch (IOException e) {
        // an unreadable folder must not crash the completion (non-zero exit, no output): degrade gracefully and warn the user (#2915)
        context.addCompletionWarning("Cannot read folder " + folder + " for auto-completion: " + e.getMessage());
      }
    }
  }

  /**
   * @param folder the {@link Path} to the folder to list.
   * @return the {@link Stream} of the folder's children.
   * @throws IOException if the folder cannot be read.
   */
  protected Stream<Path> listFolder(Path folder) throws IOException {

    return Files.list(folder);
  }

  /**
   * @param path the {@link Path} that has been found via completion.
   * @param context the {@link IdeContext}.
   * @param commandlet the owning {@link AbstractCommandlet}.
   * @return the {@link String} to {@link CompletionCandidateCollector#add(String, String, Property, AbstractCommandlet) add} as completion candidate.
   */
  protected String getPathForCompletion(Path path, IdeContext context, AbstractCommandlet commandlet) {

    return path.toString();
  }

  private boolean isValidPath(Path path, String filename) {

    if (isPathRequiredToBeFile() && !Files.isRegularFile(path)) {
      return false;
    } else if (isPathRequiredToBeFolder() && !Files.isDirectory(path)) {
      return false;
    }
    // hidden (dot) entries are filtered out unless the user explicitly completes a name starting with a dot
    String name = path.getFileName().toString();
    if (name.startsWith(".") && !filename.startsWith(".")) {
      return false;
    }
    return name.startsWith(filename);
  }

}
