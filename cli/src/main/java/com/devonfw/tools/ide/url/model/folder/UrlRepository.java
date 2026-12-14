package com.devonfw.tools.ide.url.model.folder;

import java.nio.file.Path;

import com.devonfw.tools.ide.context.IdeContext;

/**
 * An instance of this class represents the folder that starts an url-file repository, having {@link UrlTool} objects as children.
 */
public class UrlRepository extends AbstractUrlFolder<UrlTool> {

  private final IdeContext context;

  /**
   * The constructor.
   *
   * @param path the {@link #getPath() path}.
   * @param context the {@link IdeContext}.
   */
  public UrlRepository(Path path, IdeContext context) {

    super(path, "urls");
    this.context = context;
  }

  /**
   * @param path the {@link #getPath() path} of the {@link UrlRepository} to load.
   * @param context the {@link IdeContext}.
   * @return the {@link UrlRepository} with all its children loaded from the given {@link Path}.
   */
  public static UrlRepository load(Path path, IdeContext context) {

    UrlRepository repository = new UrlRepository(path, context);
    repository.load(true);
    return repository;
  }

  /**
   * This method is used to add new children to the children collection of an instance from this class.
   *
   * @param name The name of the {@link UrlTool} object that should be created.
   */
  @Override
  protected UrlTool newChild(String name) {

    return new UrlTool(this, name);
  }

  /**
   * @return the owning {@link IdeContext}.
   */
  protected IdeContext getContext() {

    return context;
  }
}
