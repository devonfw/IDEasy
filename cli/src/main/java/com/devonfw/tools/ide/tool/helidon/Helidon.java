package com.devonfw.tools.ide.tool.helidon;

import java.util.Set;

import com.devonfw.tools.ide.common.Tag;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.tool.AbstractLocalToolCommandlet;

/**
 * {@link AbstractLocalToolCommandlet} for <a href="https://helidon.io/">Helidon</a>, the microservice framework and CLI by Oracle.
 */
public class Helidon extends AbstractLocalToolCommandlet {

  /**
   * The constructor.
   *
   * @param context the {@link IdeContext}
   */
  public Helidon(IdeContext context) {

    super(context, "helidon", Set.of(Tag.JAVA, Tag.FRAMEWORK));
  }

  @Override
  public String getToolHelpArguments() {

    return "--help";
  }
}
