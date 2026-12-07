package com.devonfw.tools.ide.tool.pip;

import java.util.List;

import com.devonfw.tools.ide.json.JsonObject;

/**
 * {@link JsonObject} for PyPI package JSON API response.
 *
 * @param releases the map of version strings to release information.
 */
public record PypiObject(List<String> releases) implements JsonObject {

  static final String PROPERTY_RELEASES = "releases";

}
