package com.devonfw.tools.ide.tool.scalacli;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;

import com.devonfw.tools.ide.common.Tag;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.tool.AbstractLocalToolCommandlet;
import com.devonfw.tools.ide.tool.ToolInstallRequest;
import com.devonfw.tools.ide.util.FilenameUtil;

/**
 * {@link AbstractLocalToolCommandlet} for <a href="https://scala-cli.virtuslab.org/">Scala CLI</a>, the command-line tool for running and building Scala code.
 * <p>
 * Scala CLI is a self-contained native binary that bootstraps its own JVM via Coursier, so IDEasy does not install or manage a Java dependency for it.
 * <p>
 * The tool is exposed as {@code scala} (run via {@code ide scala <args>}, install via {@code ide install scala}), while the underlying binary keeps its
 * upstream name {@code scala-cli} (see {@link #getBinaryName()}) so it does not collide with the plain Scala {@code scala} REPL launcher.
 */
public class ScalaCli extends AbstractLocalToolCommandlet {

  /**
   * The constructor.
   *
   * @param context the {@link IdeContext}.
   */
  public ScalaCli(IdeContext context) {

    super(context, "scala", Set.of(Tag.SCALA));
  }

  @Override
  public String getBinaryName() {

    // the upstream binary is named "scala-cli" (VirtusLab/scala-cli releases); keep it so it does not shadow the Scala "scala" REPL
    return "scala-cli";
  }

  @Override
  public String getToolHelpArguments() {

    return "--help";
  }

  @Override
  protected boolean isExtract() {

    // scala-cli is published as a compressed single binary (a raw gzip on Linux/macOS and a zip on Windows), not as a folder archive,
    // so the base extraction cannot handle it and the payload is normalized in {@link #installDownloadedToolPayload}.
    return false;
  }

  @Override
  protected void installDownloadedToolPayload(ToolInstallRequest request, Path installationPath, Path downloadedToolFile) {

    // The payload is a single binary, compressed as raw gzip (scala-cli-<platform>.gz) on Linux/macOS and as a zip (scala-cli-<platform>.zip) on Windows.
    // Both must be normalized to the upstream binary name the launcher resolves (scala-cli / scala-cli.exe, see {@link #getBinaryName()}) and made executable.
    String binaryName = this.context.getSystemInfo().isWindows() ? "scala-cli.exe" : "scala-cli";
    Path target = installationPath.resolve(binaryName);
    // the base class only creates the parent of installationPath, so the tool version directory itself must be created before writing into it
    this.context.getFileAccess().mkdirs(installationPath);
    if ("zip".equals(FilenameUtil.getExtension(downloadedToolFile.getFileName().toString()))) {
      this.context.getFileAccess().extractZip(downloadedToolFile, installationPath);
    } else {
      gunzipInto(downloadedToolFile, target);
    }
    if (Files.notExists(target)) {
      // fail the install instead of letting makeExecutable silently log a warning: a payload whose entry name changed would otherwise only
      // break when the tool is launched later on
      throw new IllegalStateException("Failed to extract binary " + binaryName + " from " + downloadedToolFile);
    }
    this.context.getFileAccess().makeExecutable(target);
  }

  private void gunzipInto(Path gzipFile, Path target) {

    try (InputStream in = new GzipCompressorInputStream(Files.newInputStream(gzipFile));
        OutputStream out = new BufferedOutputStream(Files.newOutputStream(target))) {
      in.transferTo(out);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to decompress " + gzipFile + " to " + target, e);
    }
  }
}
