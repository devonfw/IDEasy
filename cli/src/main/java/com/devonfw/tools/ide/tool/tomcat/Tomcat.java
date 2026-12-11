package com.devonfw.tools.ide.tool.tomcat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import com.devonfw.tools.ide.common.Tag;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.process.EnvironmentContext;
import com.devonfw.tools.ide.process.ProcessErrorHandling;
import com.devonfw.tools.ide.process.ProcessMode;
import com.devonfw.tools.ide.process.ProcessResult;
import com.devonfw.tools.ide.tool.AbstractLocalToolCommandlet;
import com.devonfw.tools.ide.tool.ToolInstallRequest;
import com.devonfw.tools.ide.tool.ToolInstallation;
import com.devonfw.tools.ide.version.GenericVersionRange;

/**
 * {@link AbstractToolCommandlet} for <a href="https://tomcat.apache.org/">tomcat</a>.
 */
public class Tomcat extends AbstractLocalToolCommandlet {

  private static final Logger LOG = LoggerFactory.getLogger(Tomcat.class);

  private static final String CATALINA = "catalina";
  private static final String CATALINA_BAT = CATALINA + ".bat";
  private static final String CATALINA_BASH_SCRIPT = CATALINA + ".sh";

  /**
   * The constructor.
   *
   * @param context the {@link IdeContext}.
   */
  public Tomcat(IdeContext context) {

    super(context, "tomcat", Set.of(Tag.JAVA));
  }

  @Override
  protected String getBinaryName() {

    if (this.context.getSystemInfo().isWindows()) {
      return CATALINA_BAT;
    } else {
      return CATALINA_BASH_SCRIPT;
    }
  }

  @Override
  public ProcessResult runTool(ProcessMode processMode, GenericVersionRange toolVersion, ProcessErrorHandling errorHandling, List<String> args) {

    if (args.isEmpty()) {
      args.add("run");
    }
    String first = args.getFirst();
    boolean startup = first.equals("start") || first.equals("run");
    if (startup) {
      processMode = ProcessMode.BACKGROUND;
    }
    ProcessResult processResult = super.runTool(processMode, toolVersion, errorHandling, args);
    if (processResult.isSuccessful() && startup) {
      printTomcatPort();
    }
    return processResult;
  }

  @Override
  public void setEnvironment(EnvironmentContext environmentContext, ToolInstallation toolInstallation, ToolInstallRequest request) {

    super.setEnvironment(environmentContext, toolInstallation, request);
    environmentContext.withEnvVar("CATALINA_HOME", toolInstallation.linkDir().toString());
  }

  private void printTomcatPort() {

    String portNumber = findTomcatPort();
    if (!portNumber.isEmpty()) {
      LOG.info("Tomcat is running at localhost on HTTP port {}:", portNumber);
      LOG.info("http://localhost:{}", portNumber);
    }
  }

  private String findTomcatPort() {

    String portNumber = "";
    Path tomcatPropertiesPath = getToolPath().resolve("conf/server.xml");
    if (Files.exists(tomcatPropertiesPath)) {
      try {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document document = builder.parse(tomcatPropertiesPath.toFile());
        NodeList connectorNodes = document.getElementsByTagName("Connector");
        if (connectorNodes.getLength() > 0) {
          Element ConnectorElement = (Element) connectorNodes.item(0);
          portNumber = ConnectorElement.getAttribute("port");
        } else {
          LOG.warn("Port element not found in server.xml");
        }
      } catch (ParserConfigurationException | IOException | SAXException e) {
        LOG.error(e.toString(), e);
      }
    }
    if (portNumber.isEmpty()) {
      LOG.warn("Could not find HTTP port in {}", tomcatPropertiesPath);
    }
    return portNumber;
  }

}
