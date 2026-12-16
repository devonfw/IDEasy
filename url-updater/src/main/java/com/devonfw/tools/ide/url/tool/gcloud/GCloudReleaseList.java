package com.devonfw.tools.ide.url.tool.gcloud;

import java.util.List;

import com.devonfw.tools.ide.json.JsonObject;

/**
 * Release prefixes and optional continuation token from the Google Cloud Storage objects list API.
 */
public record GCloudReleaseList(List<String> prefixes, String nextPageToken) implements JsonObject {

}
