package com.devonfw.tools.ide.url.model.folder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

import com.devonfw.tools.ide.cli.CliException;
import com.devonfw.tools.ide.os.OperatingSystem;
import com.devonfw.tools.ide.os.SystemArchitecture;
import com.devonfw.tools.ide.tool.ToolCommandlet;
import com.devonfw.tools.ide.url.model.AbstractUrlFolderWithParent;
import com.devonfw.tools.ide.url.model.file.UrlChecksum;
import com.devonfw.tools.ide.url.model.file.UrlDownloadFile;
import com.devonfw.tools.ide.url.model.file.UrlFile;
import com.devonfw.tools.ide.version.VersionIdentifier;
import com.devonfw.tools.ide.version.VersionParseMode;

/**
 * An {@link UrlFolder} representing the actual version of an {@link UrlEdition}. Examples for the {@link #getName() name} of such version could be "1.6.2" or
 * "17.0.5_8".
 */
public class UrlVersion extends AbstractUrlFolderWithParent<UrlEdition, UrlFile<?>> {

  /** The {@link #getName() filename} of the status file. Must stay in sync with {@code UrlStatusFile.STATUS_JSON} in the url-updater module. */
  private static final String STATUS_JSON = "status.json";

  private VersionIdentifier versionIdentifier;

  /**
   * The constructor.
   *
   * @param parent the {@link #getParent() parent folder}.
   * @param name the {@link #getName() filename}.
   */
  public UrlVersion(UrlEdition parent, String name) {

    super(parent, name);
  }

  /**
   * @return the {@link UrlDownloadFile} {@link #getName() named} "urls". Will be created if it does not exist.
   */
  public UrlDownloadFile getOrCreateUrls() {

    return getOrCreateUrls(null, null);
  }

  /**
   * @param os the optional {@link OperatingSystem}.
   * @return the {@link UrlDownloadFile} {@link #getName() named} "«os».urls". Will be created if it does not exist.
   */
  public UrlDownloadFile getOrCreateUrls(OperatingSystem os) {

    return getOrCreateUrls(os, null);
  }

  /**
   * @param os the optional {@link OperatingSystem}.
   * @param arch the optional {@link SystemArchitecture}.
   * @return the {@link UrlDownloadFile} {@link #getName() named} "«os»_«arch».urls". Will be created if it does not exist.
   */
  public UrlDownloadFile getOrCreateUrls(OperatingSystem os, SystemArchitecture arch) {

    return (UrlDownloadFile) getOrCreateChild(getUrlsFileName(os, arch));
  }

  /**
   * @return the {@link UrlDownloadFile} {@link #getName() named} "urls".
   */
  public UrlDownloadFile getUrls() {

    return getUrls(null, null);
  }

  /**
   * @param os the optional {@link OperatingSystem}.
   * @return the {@link UrlDownloadFile} {@link #getName() named} "«os».urls".
   */
  public UrlDownloadFile getUrls(OperatingSystem os) {

    return getUrls(os, null);
  }

  /**
   * @param os the optional {@link OperatingSystem}.
   * @param arch the optional {@link SystemArchitecture}.
   * @return the {@link UrlDownloadFile} {@link #getName() named} "«os»_«arch».urls".
   */
  public UrlDownloadFile getUrls(OperatingSystem os, SystemArchitecture arch) {

    return (UrlDownloadFile) getChild(getUrlsFileName(os, arch));
  }

  /**
   * Finds the existing {@link UrlDownloadFile} child matching the given {@link OperatingSystem} and {@link SystemArchitecture} of the current machine.
   *
   * @param os the current {@link OperatingSystem}.
   * @param arch the current {@link SystemArchitecture}.
   * @return the matching {@link UrlDownloadFile}.
   */
  public UrlDownloadFile getMatchingUrls(OperatingSystem os, SystemArchitecture arch) {

    Objects.requireNonNull(os);
    Objects.requireNonNull(arch);
    UrlDownloadFile urls = getUrls(os, arch);
    if (urls == null) {
      urls = getUrls(os);
      if (urls == null) {
        urls = getUrls();
        if (urls == null) {
          if ((os == OperatingSystem.MAC) && (arch == SystemArchitecture.ARM64)) {
            // fallback for MacOS to use x64 using rosetta emulation
            urls = getUrls(os, SystemArchitecture.X64);
          }
          if (urls == null) {
            throw new CliException("No download was found for OS " + os + "@" + arch + " in " + getPath());
          }
        }
      }
    }
    return urls;
  }

  /**
   * @param os the optional {@link OperatingSystem}.
   * @param arch the optional {@link SystemArchitecture}.
   * @return String of the format "«os»_«arch».urls".
   */
  public static String getUrlsFileName(OperatingSystem os, SystemArchitecture arch) {

    if ((os == null) && (arch == null)) {
      return UrlDownloadFile.NAME_URLS;
    }
    return os + "_" + SystemArchitecture.orDefault(arch) + UrlDownloadFile.EXTENSION_URLS;
  }

  /**
   * @return the {@link VersionIdentifier}
   */
  public VersionIdentifier getVersionIdentifier() {

    if (this.versionIdentifier == null) {
      this.versionIdentifier = VersionIdentifier.ofOptional(getName(), getVersionParseMode());
    }
    return this.versionIdentifier;
  }

  private VersionParseMode getVersionParseMode() {

    UrlTool urlTool = getUrlTool();
    if (urlTool != null) {
      ToolCommandlet toolCommandlet = urlTool.getToolCommandlet();
      if (toolCommandlet != null) {
        return toolCommandlet.getVersionParseMode();
      }
    }
    return VersionParseMode.DEFAULT;
  }

  private UrlTool getUrlTool() {

    UrlEdition urlEdition = getParent();
    if (urlEdition == null) {
      return null;
    }
    return urlEdition.getParent();
  }

  /**
   * @param urlsFilename the {@link #getName() filename} of the URLs file.
   * @return String of {@link #getName() filename} of the URLs file with added extension.
   */
  public String getChecksumFilename(String urlsFilename) {

    return urlsFilename + UrlChecksum.EXTENSION;
  }

  /**
   * @param urlsFilename the {@link #getName() filename} of the URLs file.
   * @return the existing or newly created and added {@link UrlChecksum} file.
   */
  public UrlChecksum getOrCreateChecksum(String urlsFilename) {

    return (UrlChecksum) getOrCreateChild(getChecksumFilename(urlsFilename));
  }

  /**
   * @param urlsFilename the {@link #getName() filename} of the URLs file.
   * @return the existing {@link UrlChecksum} file.
   */
  public UrlChecksum getChecksum(String urlsFilename) {

    return (UrlChecksum) getChild(getChecksumFilename(urlsFilename));
  }

  /**
   * This method is used to add new children to the children collection of an instance from this class.
   *
   * @param name The name of the {@link UrlFile} object that should be created.
   */
  @Override
  protected UrlFile<?> newChild(String name) {

    if (name.endsWith(UrlChecksum.EXTENSION)) {
      return new UrlChecksum(this, name);
    }
    return new UrlDownloadFile(this, name);
  }

  @Override
  protected boolean isAllowedChild(String name, boolean folder) {

    return !STATUS_JSON.equals(name);
  }

  @Override
  public void save() {

    if (getChildCount() == 0) {
      return;
    }
    Path path = getPath();
    try {
      Files.createDirectories(path);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to create directory " + path, e);
    }
    super.save();
  }

}
