package com.devonfw.ide.gui.feature.ide.launcher;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.tools.ide.commandlet.Commandlet;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.tool.ide.IdeToolCommandlet;

/** The last IDE launched in a workspace, including launches from the CLI. */
record RecentIde(String name, Instant lastUsed) {

  private static final Logger LOG = LoggerFactory.getLogger(RecentIde.class);

  static RecentIde find(IdeContext context) {

    RecentIde recent = null;
    for (Commandlet commandlet : context.getCommandletManager().getCommandlets()) {
      if (commandlet instanceof IdeToolCommandlet ide) {
        Path marker = ide.getLastLaunchFile();
        if (Files.isRegularFile(marker)) {
          try {
            Instant time = Files.getLastModifiedTime(marker).toInstant();
            if ((recent == null) || time.isAfter(recent.lastUsed)) {
              recent = new RecentIde(ide.getName(), time);
            }
          } catch (IOException e) {
            LOG.warn("Could not read IDE launch time from {}", marker, e);
          }
        }
      }
    }
    return recent;
  }
}
