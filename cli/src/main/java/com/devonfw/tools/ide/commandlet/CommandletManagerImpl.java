package com.devonfw.tools.ide.commandlet;

import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.tools.ide.cli.CliArgument;
import com.devonfw.tools.ide.cli.CliArguments;
import com.devonfw.tools.ide.commandlet.check.CheckCommandlet;
import com.devonfw.tools.ide.commandlet.cleanup.CleanupCommandlet;
import com.devonfw.tools.ide.commandlet.update.UpdateCommandlet;
import com.devonfw.tools.ide.completion.CompletionCandidateCollector;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.git.repository.RepositoryCommandlet;
import com.devonfw.tools.ide.property.KeywordProperty;
import com.devonfw.tools.ide.property.Property;
import com.devonfw.tools.ide.tool.BuildTool;
import com.devonfw.tools.ide.tool.IdeasyCommandlet;
import com.devonfw.tools.ide.tool.agy.Agy;
import com.devonfw.tools.ide.tool.androidstudio.AndroidStudio;
import com.devonfw.tools.ide.tool.ansible.Ansible;
import com.devonfw.tools.ide.tool.aws.Aws;
import com.devonfw.tools.ide.tool.az.Azure;
import com.devonfw.tools.ide.tool.cdk.Cdk;
import com.devonfw.tools.ide.tool.claude.Claude;
import com.devonfw.tools.ide.tool.copilot.Copilot;
import com.devonfw.tools.ide.tool.corepack.Corepack;
import com.devonfw.tools.ide.tool.dart.Dart;
import com.devonfw.tools.ide.tool.docker.Docker;
import com.devonfw.tools.ide.tool.dotnet.DotNet;
import com.devonfw.tools.ide.tool.eclipse.Eclipse;
import com.devonfw.tools.ide.tool.flutter.Flutter;
import com.devonfw.tools.ide.tool.gcloganalyzer.GcLogAnalyzer;
import com.devonfw.tools.ide.tool.gcviewer.GcViewer;
import com.devonfw.tools.ide.tool.gemini.Gemini;
import com.devonfw.tools.ide.tool.gh.Gh;
import com.devonfw.tools.ide.tool.go.Go;
import com.devonfw.tools.ide.tool.graalvm.GraalVm;
import com.devonfw.tools.ide.tool.gradle.Gradle;
import com.devonfw.tools.ide.tool.gui.Gui;
import com.devonfw.tools.ide.tool.helm.Helm;
import com.devonfw.tools.ide.tool.inso.Inso;
import com.devonfw.tools.ide.tool.intellij.Intellij;
import com.devonfw.tools.ide.tool.jasypt.Jasypt;
import com.devonfw.tools.ide.tool.java.Java;
import com.devonfw.tools.ide.tool.jmc.Jmc;
import com.devonfw.tools.ide.tool.jq.Jq;
import com.devonfw.tools.ide.tool.just.Just;
import com.devonfw.tools.ide.tool.kotlinc.Kotlinc;
import com.devonfw.tools.ide.tool.kotlinc.KotlincNative;
import com.devonfw.tools.ide.tool.kubectl.KubeCtl;
import com.devonfw.tools.ide.tool.kubelinter.KubeLinter;
import com.devonfw.tools.ide.tool.lazydocker.LazyDocker;
import com.devonfw.tools.ide.tool.mn.Micronaut;
import com.devonfw.tools.ide.tool.msvc.Msvc;
import com.devonfw.tools.ide.tool.mvn.Mvn;
import com.devonfw.tools.ide.tool.mvnd.Mvnd;
import com.devonfw.tools.ide.tool.nest.Nest;
import com.devonfw.tools.ide.tool.ng.Ng;
import com.devonfw.tools.ide.tool.node.Node;
import com.devonfw.tools.ide.tool.npm.Npm;
import com.devonfw.tools.ide.tool.obsidian.Obsidian;
import com.devonfw.tools.ide.tool.oc.Oc;
import com.devonfw.tools.ide.tool.ollama.Ollama;
import com.devonfw.tools.ide.tool.pandoc.Pandoc;
import com.devonfw.tools.ide.tool.pgadmin.PgAdmin;
import com.devonfw.tools.ide.tool.pip.Pip;
import com.devonfw.tools.ide.tool.pycharm.Pycharm;
import com.devonfw.tools.ide.tool.python.Python;
import com.devonfw.tools.ide.tool.quarkus.Quarkus;
import com.devonfw.tools.ide.tool.ruby.Ruby;
import com.devonfw.tools.ide.tool.ruff.Ruff;
import com.devonfw.tools.ide.tool.rust.Rust;
import com.devonfw.tools.ide.tool.snyk.Snyk;
import com.devonfw.tools.ide.tool.soapui.SoapUi;
import com.devonfw.tools.ide.tool.sonar.Sonar;
import com.devonfw.tools.ide.tool.spring.Spring;
import com.devonfw.tools.ide.tool.spyder.Spyder;
import com.devonfw.tools.ide.tool.squirrelsql.SquirrelSql;
import com.devonfw.tools.ide.tool.task.Task;
import com.devonfw.tools.ide.tool.terraform.Terraform;
import com.devonfw.tools.ide.tool.tomcat.Tomcat;
import com.devonfw.tools.ide.tool.uv.Uv;
import com.devonfw.tools.ide.tool.vscode.Vscode;
import com.devonfw.tools.ide.tool.yarn.Yarn;

/**
 * Implementation of {@link CommandletManager}.
 */
public class CommandletManagerImpl implements CommandletManager {

  private static final Logger LOG = LoggerFactory.getLogger(CommandletManagerImpl.class);

  private final IdeContext context;

  private final Map<Class<? extends AbstractCommandlet>, AbstractCommandlet> commandletTypeMap;

  private final Map<String, AbstractCommandlet> commandletNameMap;

  private final Map<String, AbstractCommandlet> firstKeywordMap;

  private final Collection<AbstractCommandlet> commandlets;

  /**
   * The constructor.
   *
   * @param context the {@link IdeContext}.
   */
  public CommandletManagerImpl(IdeContext context) {

    super();
    this.context = context;
    this.commandletTypeMap = new LinkedHashMap<>();
    this.commandletNameMap = new HashMap<>();
    this.firstKeywordMap = new HashMap<>();
    this.commandlets = Collections.unmodifiableCollection(this.commandletTypeMap.values());
    add(new Agy(context));
    add(new AndroidStudio(context));
    add(new Ansible(context));
    add(new Aws(context));
    add(new Azure(context));
    add(new BuildCommandlet(context));
    add(new Cdk(context));
    add(new CheckCommandlet(context));
    add(new Claude(context));
    add(new CleanupCommandlet(context));
    add(new CompleteCommandlet(context));
    add(new Copilot(context));
    add(new Corepack(context));
    add(new CreateCommandlet(context));
    add(new Dart(context));
    add(new Docker(context));
    add(new DotNet(context));
    add(new Eclipse(context));
    add(new EditionGetCommandlet(context));
    add(new EditionListCommandlet(context));
    add(new EditionSetCommandlet(context));
    add(new EnvironmentCommandlet(context));
    add(new Flutter(context));
    add(new GcLogAnalyzer(context));
    add(new GcViewer(context));
    add(new Gemini(context));
    add(new Gh(context));
    add(new Go(context));
    add(new GraalVm(context));
    add(new Gradle(context));
    add(new Gui(context));
    add(new Helm(context));
    add(new HelpCommandlet(context));
    add(new IdeasyCommandlet(context));
    add(new Inso(context));
    add(new InstallCommandlet(context));
    add(new InstallPluginCommandlet(context));
    add(new Intellij(context));
    add(new Jasypt(context));
    add(new Java(context));
    add(new Jmc(context));
    add(new Just(context));
    add(new Kotlinc(context));
    add(new KotlincNative(context));
    add(new KubeCtl(context));
    add(new KubeLinter(context));
    add(new LazyDocker(context));
    add(new LnCommandlet(context));
    add(new Micronaut(context));
    add(new Msvc(context));
    add(new Mvn(context));
    add(new Mvnd(context));
    add(new Nest(context));
    add(new Ng(context));
    add(new Node(context));
    add(new Npm(context));
    add(new Obsidian(context));
    add(new Oc(context));
    add(new Ollama(context));
    add(new Pandoc(context));
    add(new PgAdmin(context));
    add(new Pip(context));
    add(new Pycharm(context));
    add(new Python(context));
    add(new Quarkus(context));
    add(new ReleaseCommandlet(context));
    add(new RepositoryCommandlet(context));
    add(new RewriteCommandlet(context));
    add(new Ruby(context));
    add(new Ruff(context));
    add(new Rust(context));
    add(new Kotlinc(context));
    add(new KotlincNative(context));
    add(new KubeCtl(context));
    add(new KubeLinter(context));
    add(new Tomcat(context));
    add(new Task(context));
    add(new Vscode(context));
    add(new Azure(context));
    add(new Aws(context));
    add(new Jmc(context));
    add(new Jq(context));
    add(new DotNet(context));
    add(new Inso(context));
    add(new Intellij(context));
    add(new Jasypt(context));
    add(new Docker(context));
    add(new ShellCommandlet(context));
    add(new Snyk(context));
    add(new SoapUi(context));
    add(new Sonar(context));
    add(new Spring(context));
    add(new Spyder(context));
    add(new SquirrelSql(context));
    add(new StatusCommandlet(context));
    add(new Task(context));
    add(new Terraform(context));
    add(new Tomcat(context));
    add(new TruststoreCommandlet(context));
    add(new UninstallCommandlet(context));
    add(new UninstallPluginCommandlet(context));
    add(new UnpackCommandlet(context));
    add(new UpdateCommandlet(context));
    add(new UpgradeCommandlet(context));
    add(new UpgradeSettingsCommandlet(context));
    add(new Uv(context));
    add(new VersionCommandlet(context));
    add(new VersionGetCommandlet(context));
    add(new VersionListCommandlet(context));
    add(new VersionSetCommandlet(context));
    add(new Vscode(context));
    add(new Yarn(context));
  }

  /**
   * @param commandlet the {@link AbstractCommandlet} to add.
   */
  protected void add(AbstractCommandlet commandlet) {

    commandlet.initialize();
    boolean hasRequiredProperty = false;
    List<Property<?>> properties = commandlet.getProperties();
    int propertyCount = properties.size();
    KeywordProperty keyword = commandlet.getFirstKeyword();
    if (keyword != null) {
      String name = keyword.getName();
      registerKeyword(name, commandlet);
      String optionName = keyword.getOptionName();
      if (!optionName.equals(name)) {
        registerKeyword(optionName, commandlet);
      }
      String alias = keyword.getAlias();
      if (alias != null) {
        registerKeyword(alias, commandlet);
      }
    }
    for (int i = 0; i < propertyCount; i++) {
      Property<?> property = properties.get(i);
      if (property.isRequired()) {
        hasRequiredProperty = true;
        break;
      }
    }
    if (!hasRequiredProperty) {
      throw new IllegalStateException("Commandlet " + commandlet + " must have at least one mandatory property!");
    }
    this.commandletTypeMap.put(commandlet.getClass(), commandlet);
    AbstractCommandlet duplicate = this.commandletNameMap.put(commandlet.getName(), commandlet);
    if (duplicate != null) {
      throw new IllegalStateException("Commandlet " + commandlet + " has the same name as " + duplicate);
    }
  }

  private void registerKeyword(String keyword, AbstractCommandlet commandlet) {

    AbstractCommandlet duplicate = this.firstKeywordMap.putIfAbsent(keyword, commandlet);
    if (duplicate != null) {
      LOG.debug("Duplicate keyword {} already used by {} so it cannot be associated also with {}", keyword, duplicate, commandlet);
    }
  }

  @Override
  public Collection<AbstractCommandlet> getCommandlets() {

    return this.commandlets;
  }

  @Override
  public <C extends AbstractCommandlet> C getCommandlet(Class<C> commandletType) {

    AbstractCommandlet commandlet = this.commandletTypeMap.get(commandletType);
    if (commandlet == null) {
      throw new IllegalStateException("Commandlet for type " + commandletType + " is not registered!");
    }
    return commandletType.cast(commandlet);
  }

  @Override
  public AbstractCommandlet getCommandlet(String name) {

    return this.commandletNameMap.get(name);
  }

  @Override
  public AbstractCommandlet getCommandletByFirstKeyword(String keyword) {

    return this.firstKeywordMap.get(keyword);
  }

  @Override
  public Iterator<AbstractCommandlet> findCommandlet(CliArguments arguments, CompletionCandidateCollector collector) {

    CliArgument current = arguments.current();
    if (current.isEnd()) {
      return Collections.emptyIterator();
    }
    String keyword = current.get();
    AbstractCommandlet commandlet = getCommandletByFirstKeyword(keyword);
    if ((commandlet != null) && commandlet.isInternal()) {
      commandlet = null;
    }
    if ((commandlet == null) && (collector == null)) {
      return Collections.emptyIterator();
    }
    return new CommandletFinder(commandlet, arguments.copy(), collector);
  }

  @Override
  public BuildTool findBuildTool(Path buildPath) {

    if (buildPath == null) {
      return null;
    }
    for (Commandlet commandlet : getCommandlets()) {
      if ((commandlet instanceof BuildTool buildTool) && (buildTool.findBuildDescriptor(buildPath) != null)) {
        return buildTool;
      }
    }
    return null;
  }

  private final class CommandletFinder implements Iterator<AbstractCommandlet> {

    private final AbstractCommandlet firstCandidate;

    private final Iterator<AbstractCommandlet> commandletIterator;

    private final CliArguments arguments;

    private final CompletionCandidateCollector collector;

    private AbstractCommandlet next;

    private CommandletFinder(AbstractCommandlet firstCandidate, CliArguments arguments, CompletionCandidateCollector collector) {

      this.firstCandidate = firstCandidate;
      this.commandletIterator = getCommandlets().iterator();
      this.arguments = arguments;
      this.collector = collector;
      if (isSuitable(firstCandidate)) {
        this.next = firstCandidate;
      } else {
        this.next = findNext();
      }
    }

    @Override
    public boolean hasNext() {

      return this.next != null;
    }

    @Override
    public AbstractCommandlet next() {

      if (this.next == null) {
        throw new NoSuchElementException();
      }
      AbstractCommandlet result = this.next;
      this.next = findNext();
      return result;
    }

    private boolean isSuitable(AbstractCommandlet commandlet) {

      return (commandlet != null) && !commandlet.isInternal() && (!commandlet.isIdeHomeRequired() || (context.getIdeHome() != null));
    }

    private AbstractCommandlet findNext() {

      while (this.commandletIterator.hasNext()) {
        AbstractCommandlet cmd = this.commandletIterator.next();
        if ((cmd != this.firstCandidate) && isSuitable(cmd)) {
          List<Property<?>> properties = cmd.getProperties();
          // validation should already be done in add method and could be removed here...
          if (properties.isEmpty()) {
            assert false : cmd.getClass().getSimpleName() + " has no properties!";
          } else {
            Property<?> property = properties.getFirst();
            if (property instanceof KeywordProperty) {
              boolean matches = property.apply(arguments.copy(), context, cmd, this.collector);
              if (matches) {
                return cmd;
              }
            } else {
              assert false : cmd.getClass().getSimpleName() + " is invalid as first property must be keyword property but is " + property;
            }
          }
        }
      }
      return null;
    }
  }
}
