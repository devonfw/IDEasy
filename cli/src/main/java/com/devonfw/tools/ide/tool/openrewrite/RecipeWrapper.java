package com.devonfw.tools.ide.tool.openrewrite;

import java.util.Map;

/**
 * The OpenRewrite recipe configuration as defined in one {@code *.properties} file per recipe in the
 * {@code openrewrite/} folder of the {@code ide-settings} settings folder.
 */
public class RecipeWrapper {

  /** The official OpenRewrite recipe id, or {@code null} if the properties file does not define one. */
  public String id;

  public String description;

  public String url;

  /** The properties passed to the OpenRewrite Maven plugin as {@code -D} options, excluding the reserved {@code recipe.*} keys. */
  public Map<String, String> properties;

  public RecipeWrapper(String id, String description, String url, Map<String, String> properties) {

    this.id = id;
    this.description = description;
    this.url = url;
    this.properties = properties;
  }

}
