package com.devonfw.ide.gui.core.context;

import java.io.FileNotFoundException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.ide.gui.core.event.GuiEventBus;
import com.devonfw.ide.gui.core.factory.TabFactory;
import com.devonfw.ide.gui.core.progress.TaskListViewModel;
import com.devonfw.ide.gui.core.service.CommandletService;
import com.devonfw.ide.gui.core.service.NlsService;
import com.devonfw.ide.gui.core.service.ToolConfigurationService;
import com.devonfw.ide.gui.core.service.UpdateService;
import com.devonfw.ide.gui.core.service.UpgradeService;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.context.IdeContextConsole;
import com.devonfw.tools.ide.context.IdeStartContextImpl;
import com.devonfw.tools.ide.log.IdeLogLevel;
import com.devonfw.tools.ide.log.IdeLogListenerBuffer;
import com.devonfw.tools.ide.variable.IdeVariables;

/**
 * This class has the purpose of enabling the context state management for the IDEasy GUI. It is a thread-safe singleton implementation (Bill Pugh Singleton).
 */
public class GuiStateManager {

  private static final Logger LOG = LoggerFactory.getLogger(GuiStateManager.class);

  public static final String DEFAULT_WORKSPACE = "main";

  private final Path ideRootDir;

  private final CopyOnWriteArrayList<GuiContextChangeListener> listeners = new CopyOnWriteArrayList<>();

  private final StringProperty selectedProject = new SimpleStringProperty();

  private final StringProperty selectedWorkspace = new SimpleStringProperty();

  private final BooleanProperty workspaceSelected = new SimpleBooleanProperty(false);

  /**
   * Project context based on which project the user works in.
   */
  private volatile IdeGuiContext currentContext;

  private final IdeStartContextImpl startContext;

  private final TaskManager taskManager;

  private final TaskListViewModel taskListViewModel;

  private final GuiEventBus eventBus;

  private final NlsService nlsService;

  private final CommandletService commandletService;

  private final ToolConfigurationService toolConfigurationService;

  private final UpgradeService upgradeService;

  private final UpdateService updateService;

  private final TabFactory tabFactory;


  /**
   * Creates the state manager for the given root directory, deriving the {@link NlsService} context from the GUI's own start context.
   *
   * @param ideRoot the root directory of IDEasy. If <code>null</code>, the IDE_ROOT environment variable is used.
   */
  public GuiStateManager(String ideRoot) {

    // production derives the NlsService context from the GUI start context (which resolves the real user configuration); tests inject an isolated context
    this(ideRoot, null);
  }

  /**
   * Creates the state manager for the given root directory using the supplied {@link NlsService} context.
   *
   * @param ideRoot the root directory of IDEasy. If <code>null</code>, the IDE_ROOT environment variable is used.
   * @param nlsContext the {@link IdeContext} handed to the {@link NlsService}, or {@code null} to derive one from the GUI start context (production
   *     default). Injecting an isolated context (for example an {@link com.devonfw.tools.ide.context.IdeTestContext}) keeps the GUI test independent from the
   *     real user home and the {@code IDE_OPTIONS} environment variable.
   */
  public GuiStateManager(String ideRoot, IdeContext nlsContext) {

    String root = ideRoot != null ? ideRoot : System.getenv(IdeVariables.IDE_ROOT.getName());
    if (root == null) {
      throw new IllegalArgumentException("Root directory is null");
    }

    this.ideRootDir = Path.of(root);
    if (!Files.exists(this.ideRootDir)) {
      throw new IllegalArgumentException("Root directory does not exist");
    } else if (!Files.isDirectory(this.ideRootDir)) {
      throw new IllegalArgumentException("Root directory is not a directory");
    }

    //This specific ordering needs to be kept
    final IdeLogListenerBuffer buffer = new IdeLogListenerBuffer();
    IdeLogLevel logLevel = IdeLogLevel.INFO;
    startContext = new IdeStartContextImpl(logLevel, buffer);
    // a startup failure is logged by the uncaught-exception handler installed in App.start(), so the buffer must be flushed and disabled here
    startContext.activateLogging();

    this.eventBus = new GuiEventBus();
    this.taskManager = new TaskManager(eventBus);
    this.taskListViewModel = new TaskListViewModel(taskManager, eventBus);
    // inject an application-level context so NlsService never has to create one itself; binding the default to startContext keeps the GUI logging context
    IdeContext resolvedNlsContext = (nlsContext != null) ? nlsContext : new IdeContextConsole(startContext);
    this.nlsService = new NlsService(resolvedNlsContext, null);
    this.commandletService = new CommandletService(this);
    this.toolConfigurationService = new ToolConfigurationService();
    this.upgradeService = new UpgradeService(resolvedNlsContext);
    this.updateService = new UpdateService(this);
    this.tabFactory = new TabFactory(this);
    initializeIdeGuiContext();
  }

  /**
   * @param projectName name of the project folder
   * @param workspaceName name of the workspace folder
   * @return the new {@link IdeGuiContext} for the selected project and workspace.
   * @throws FileNotFoundException if workspace or project does not exist
   */
  public synchronized IdeGuiContext switchContext(String projectName, String workspaceName) throws FileNotFoundException {

    LOG.debug("Trying to switch context to project {} and workspace {}", projectName, workspaceName);

    Path projectPath = ideRootDir.resolve(projectName);
    Path workspacePath = projectPath.resolve("workspaces").resolve(workspaceName);

    if (!Files.exists(projectPath)) {
      throw new FileNotFoundException("Project " + projectPath + " does not exist!");
    } else if (!Files.exists(workspacePath)) {
      throw new FileNotFoundException("Workspace " + workspacePath + " does not exist!");
    }

    this.selectedProject.set(projectName);
    this.selectedWorkspace.set(workspaceName);
    this.workspaceSelected.set(true);

    this.currentContext = new IdeGuiContext(startContext, workspacePath, taskManager);
    listeners.forEach(listener -> listener.onContextChange(this.currentContext));

    return this.currentContext;
  }

  /**
   * Initializes the context used before any project is selected: it is based on {@link #getIdeRootDir() IDE_ROOT} alone, without any {@code IDE_HOME} or
   * workspace. Required by commandlets that need neither, e.g. {@code upgrade}.
   *
   * @return the initial {@link IdeGuiContext}.
   */
  public synchronized IdeGuiContext initializeIdeGuiContext() {

    this.currentContext = new IdeGuiContext(startContext, ideRootDir, taskManager);
    this.currentContext.setIdeRoot(ideRootDir);
    listeners.forEach(listener -> listener.onContextChange(this.currentContext));
    return this.currentContext;
  }

  /**
   * @return the current {@link IdeGuiContext} based on the selected project. is <code>null</code>, if no context has been set via switchContext.
   */
  public IdeGuiContext getCurrentContext() {

    return this.currentContext;
  }

  /**
   * @return the names of all IDEasy projects in the {@link #getIdeRootDir() IDE_ROOT}, using the core {@link IdeContext#findProjects(Path)} discovery logic.
   */
  public List<String> getProjectNames() {

    return IdeContext.findProjects(ideRootDir)
        .stream()
        .map(Path::getFileName)
        .map(Path::toString)
        .toList();
  }

  /**
   * @param projectName the name of the project whose workspaces to list.
   * @return the workspace names of the given project.
   */
  public List<String> getWorkspaceNames(String projectName) {

    Path workspacesDir = ideRootDir.resolve(projectName);
    return IdeContext.findWorkspaces(workspacesDir)
        .stream()
        .map(Path::getFileName)
        .map(Path::toString)
        .toList();
  }

  /**
   * @return the currently selected project name (app-wide, single selection).
   */
  public String getSelectedProject() {

    return this.selectedProject.get();
  }

  /**
   * @return the currently selected workspace name (app-wide, single selection).
   */
  public String getSelectedWorkspace() {

    return this.selectedWorkspace.get();
  }

  /**
   * @return the observable {@link StringProperty} holding the selected project (app-wide, single selection).
   */
  public StringProperty selectedProjectProperty() {

    return this.selectedProject;
  }

  /**
   * @return the observable {@link StringProperty} holding the selected workspace (app-wide, single selection).
   */
  public StringProperty selectedWorkspaceProperty() {

    return this.selectedWorkspace;
  }

  /**
   * @return whether a valid project/workspace selection is active.
   */
  public boolean isWorkspaceSelected() {

    return this.workspaceSelected.get();
  }

  /**
   * @return the observable {@link BooleanProperty} flagging whether a valid project/workspace selection is active.
   */
  public BooleanProperty workspaceSelectedProperty() {

    return this.workspaceSelected;
  }

  /**
   * @return the root directory of IDEasy used by the GUI.
   */
  public Path getIdeRootDir() {

    return this.ideRootDir;
  }

  /**
   * @return instance of {@link TaskManager}
   */
  public TaskManager getTaskManager() {

    return taskManager;
  }

  /**
   * @return the {@link TaskListViewModel} mirroring the {@link #getTaskManager() task manager} onto the JavaFX thread for all UI components displaying tasks.
   */
  public TaskListViewModel getTaskListViewModel() {

    return taskListViewModel;
  }

  /**
   * Add a listener to the context change events.
   *
   * @param listener the {@link GuiContextChangeListener} to attach to context updates.
   */
  public void addGuiContextChangeListener(GuiContextChangeListener listener) {
    listeners.add(listener);
  }

  /**
   * Remove a listener from the context change events.
   *
   * @param listener the {@link GuiContextChangeListener} to remove from context updates.
   */
  public void removeGuiContextChangeListener(GuiContextChangeListener listener) {
    listeners.remove(listener);
  }

  public GuiEventBus getEventBus() {
    return eventBus;
  }

  public NlsService getNlsService() {
    return nlsService;
  }

  public CommandletService getCommandletService() {
    return commandletService;
  }

  public ToolConfigurationService getToolConfigurationService() {
    return toolConfigurationService;
  }

  public UpgradeService getUpgradeService() {
    return upgradeService;
  }

  public UpdateService getUpdateService() {
    return updateService;
  }

  public TabFactory getTabFactory() {
    return tabFactory;
  }
}
