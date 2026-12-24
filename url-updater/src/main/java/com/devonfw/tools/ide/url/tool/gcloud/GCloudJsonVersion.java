package com.devonfw.tools.ide.url.tool.gcloud;

import com.devonfw.tools.ide.json.JsonVersionItem;

/**
 * A Google Cloud CLI version extracted from an archive prefix such as {@code google-cloud-sdk-590.0.1-}.
 */
public record GCloudJsonVersion(String version) implements JsonVersionItem {

}
