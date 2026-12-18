package com.devonfw.tools.ide.io;

import static com.devonfw.tools.ide.io.FileAccessImpl.generatePermissionString;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream;
import org.assertj.core.api.AbstractPathAssert;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import com.devonfw.tools.ide.context.AbstractIdeContextTest;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.context.IdeTestContext;
import com.devonfw.tools.ide.os.SystemInfoImpl;
import com.devonfw.tools.ide.os.SystemInfoMock;
import com.devonfw.tools.ide.process.ProcessContext;

/**
 * Test of {@link FileAccessImpl}.
 */
class FileAccessImplTest extends AbstractIdeContextTest {

  /**
   * Test of {@link FileAccessImpl#symlink(Path, Path, boolean)} with "relative = false". Passing absolute paths as source.
   */
  @Test
  void testSymlinkAbsolute(@TempDir Path tempDir) {

    // relative links are checked in testRelativeLinksWorkAfterMoving

    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = new FileAccessImpl(context);
    Path dir = tempDir.resolve("parent");
    createDirs(fileAccess, dir);
    boolean readLinks = !context.getSystemInfo().isWindows();
    boolean relative = false;

    // act
    createSymlinks(fileAccess, dir, relative);

    // assert
    assertSymlinksExist(dir);
    assertSymlinksWork(dir, readLinks);
  }

  /**
   * Test of {@link FileAccessImpl#symlink(Path, Path, boolean)} with "relative = false". Passing relative paths as source.
   */
  @Test
  void testSymlinkAbsolutePassingRelativeSource(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = new FileAccessImpl(context);
    Path dir = tempDir.resolve("parent");
    createDirs(fileAccess, dir);
    boolean readLinks = !context.getSystemInfo().isWindows();
    boolean relative = false;

    // act
    createSymlinksByPassingRelativeSource(fileAccess, dir, relative);

    // assert
    assertSymlinksExist(dir);
    assertSymlinksWork(dir, readLinks);
  }

  /**
   * Test of {@link FileAccessImpl#symlink(Path, Path, boolean)} with "relative = true". But Windows junctions are used and therefore the fallback from relative
   * to absolute paths is tested.
   */
  @Test
  @EnabledOnOs(OS.WINDOWS)
  void testSymlinkFallback(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = new FileAccessImpl(context);
    Path dir = tempDir.resolve("parent");
    createDirs(fileAccess, dir);
    boolean readLinks = false; // bc windows junctions are used, which can't be read with Files.readSymbolicLink(link);
    boolean relative = true; // set to true, such that the fallback to absolute paths is used since junctions are used

    // act
    createSymlinks(fileAccess, dir, relative);

    // assert
    assertSymlinksExist(dir);
    assertSymlinksWork(dir, readLinks);
  }

  /**
   * Test of {@link FileAccessImpl#symlink(Path, Path, boolean)} with "relative = false". Furthermore, it is tested that the links are broken after moving
   * them.
   */
  @Test
  void testSymlinkAbsoluteBreakAfterMoving(@TempDir Path tempDir) throws IOException {

    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = new FileAccessImpl(context);
    Path dir = tempDir.resolve("parent");
    createDirs(fileAccess, dir);
    boolean relative = false;
    createSymlinks(fileAccess, dir, relative);
    boolean readLinks = !context.getSystemInfo().isWindows();

    // act
    Path sibling = dir.resolveSibling("parent2");
    fileAccess.move(dir, sibling);

    // assert
    assertSymlinksExist(sibling);
    assertSymlinksAreBroken(sibling, readLinks);
  }

  /**
   * Test of {@link FileAccessImpl#symlink(Path, Path, boolean)} with "relative = true". Furthermore, it is tested that the links still work after moving them.
   * Passing relative paths as source.
   */
  @Test
  @DisabledOnOs(OS.WINDOWS)
  void testSymlinkRelativeWorkAfterMovingPassingRelativeSource(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = new FileAccessImpl(context);
    Path dir = tempDir.resolve("parent");
    createDirs(fileAccess, dir);
    boolean relative = true;
    createSymlinksByPassingRelativeSource(fileAccess, dir, relative);
    boolean readLinks = true; // junctions are not used, so links can be read with Files.readSymbolicLink(link);

    // act
    Path sibling = dir.resolveSibling("parent2");
    fileAccess.move(dir, sibling);

    // assert
    assertSymlinksExist(sibling);
    assertSymlinksWork(sibling, readLinks);
  }

  /**
   * Test of {@link FileAccessImpl#symlink(Path, Path, boolean)} with "relative = true". Furthermore, it is tested that the links still work after moving them.
   */
  @Test
  @DisabledOnOs(OS.WINDOWS)
  void testSymlinkRelativeWorkAfterMoving(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = new FileAccessImpl(context);
    Path dir = tempDir.resolve("parent");
    createDirs(fileAccess, dir);
    boolean relative = true;
    createSymlinks(fileAccess, dir, relative);
    boolean readLinks = true; // junctions are not used, so links can be read with Files.readSymbolicLink(link);

    // act
    Path sibling = dir.resolveSibling("parent2");
    fileAccess.move(dir, sibling);

    // assert
    assertSymlinksExist(sibling);
    assertSymlinksWork(sibling, readLinks);
  }

  /**
   * Test of {@link FileAccessImpl#symlink(Path, Path, boolean)} when Windows junctions are used and the source is a file.
   */
  @Test
  @EnabledOnOs(OS.WINDOWS)
  void testSymlinkWindowsJunctionsCanNotPointToFiles(@TempDir Path tempDir) throws IOException {

    // arrange
    WindowsSymlinkTestHelper.assumeSymlinksSupported();
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = context.getFileAccess();
    Path file = tempDir.resolve("file");
    Files.createFile(file);
    Path linkToFile = tempDir.resolve("linkToFile");

    // act
    fileAccess.symlink(file, linkToFile);

    // assert
    assertThat(linkToFile.toRealPath()).isEqualTo(file.toRealPath());
  }

  /**
   * Test of {@link FileAccessImpl#symlink(Path, Path, boolean)} and whether the source paths are simplified correctly by
   * lexical normalization.
   */
  @Test
  void testSymlinkShortcutPaths(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = new FileAccessImpl(context);
    Path dir = tempDir.resolve("parent");
    createDirs(fileAccess, dir);
    fileAccess.mkdirs(dir.resolve("d3"));
    fileAccess.mkdirs(dir.resolve("links"));
    boolean readLinks = !context.getSystemInfo().isWindows();

    // act
    fileAccess.symlink(dir.resolve("d3/../d1"), dir.resolve("link1"), false);
    fileAccess.symlink(Path.of("d3/../d1"), dir.resolve("link2"), false);
    fileAccess.symlink(dir.resolve("d3/../d1"), dir.resolve("link3"), true);
    fileAccess.symlink(Path.of("d3/../d1"), dir.resolve("link4"), true);
    fileAccess.symlink(dir.resolve("d3/../d1"), dir.resolve("links/../link5"), false);
    fileAccess.symlink(Path.of("d3/../d1"), dir.resolve("links/../link6"), true);
    fileAccess.delete(dir.resolve("d3"));

    // assert
    assertSymlinkToRealPath(dir.resolve("link1"), dir.resolve("d1"));
    assertSymlinkToRealPath(dir.resolve("link2"), dir.resolve("d1"));
    assertSymlinkToRealPath(dir.resolve("link3"), dir.resolve("d1"));
    assertSymlinkToRealPath(dir.resolve("link4"), dir.resolve("d1"));
    assertSymlinkToRealPath(dir.resolve("link5"), dir.resolve("d1"));
    assertSymlinkToRealPath(dir.resolve("link6"), dir.resolve("d1"));
    if (readLinks) {
      assertSymlinkRead(dir.resolve("link1"), dir.resolve("d1"));
      assertSymlinkRead(dir.resolve("link2"), dir.resolve("d1"));
      assertSymlinkRead(dir.resolve("link3"), dir.resolve("d1"));
      assertSymlinkRead(dir.resolve("link4"), dir.resolve("d1"));
      assertSymlinkRead(dir.resolve("link5"), dir.resolve("d1"));
      assertSymlinkRead(dir.resolve("link6"), dir.resolve("d1"));
    }
  }

  @Test
  @DisabledOnOs(OS.WINDOWS)
  void testLinkWithSymlinkTargetCreatedLater(@TempDir Path tempDir) throws IOException {

    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = new FileAccessImpl(context);
    Path framework = tempDir.resolve("Electron Framework.framework");
    Path versions = framework.resolve("Versions");
    Path versionA = versions.resolve("A");
    fileAccess.mkdirs(versionA);

    Path frameworkLink = framework.resolve("Electron Framework");
    Path source = Path.of("Versions/Current/Electron Framework");

    // act - Current is another symlink that does not exist yet
    fileAccess.link(new PathLink(source, frameworkLink, PathLinkType.SYMBOLIC_LINK));

    // assert - raw target preserved, so the bundle stays portable
    assertThat(frameworkLink).existsNoFollowLinks();
    assertThat(Files.readSymbolicLink(frameworkLink)).isEqualTo(source);

    Files.writeString(versionA.resolve("Electron Framework"), "binary");
    Files.createSymbolicLink(versions.resolve("Current"), Path.of("A"));

    assertThat(frameworkLink).hasContent("binary");
    assertThat(frameworkLink.toRealPath()).isEqualTo(realPath(versionA.resolve("Electron Framework")));
  }

  /**
   * Tests that {@link FileAccessImpl#extractDmg(Path, Path)} preserves application bundle symbolic links. Disabled on Windows, where DMG extraction is not
   * supported.
   *
   * @param tempDir the temporary directory.
   * @throws IOException on test setup failure.
   */
  @Test
  @DisabledOnOs(OS.WINDOWS)
  void testExtractDmgPreservesSymbolicLinks(@TempDir Path tempDir) throws IOException {

    // arrange
    WindowsSymlinkTestHelper.assumeSymlinksSupported();
    IdeTestContext context = newContext(tempDir);
    context.setIdeHome(tempDir);
    context.setSystemInfo(SystemInfoMock.MAC_X64);
    ProcessContext processContext = Mockito.mock(ProcessContext.class, Mockito.RETURNS_SELF);
    context.setProcessContext(processContext);
    Path appPath = tempDir.resolve(IdeContext.FOLDER_UPDATES).resolve(IdeContext.FOLDER_VOLUME).resolve("MyApp.app");
    Path versions = appPath.resolve("Contents/Frameworks/My.framework/Versions");
    Path sourceFile = versions.resolve("A/My");
    Files.createDirectories(sourceFile.getParent());
    Files.writeString(sourceFile, "x".repeat(1024));
    context.getFileAccess().makeExecutable(sourceFile);
    Files.createSymbolicLink(versions.resolve("Current"), Path.of("A"));
    Path target = tempDir.resolve("target");

    // act
    context.getFileAccess().extractDmg(tempDir.resolve("MyApp.dmg"), target);

    // assert
    Path copiedLink = target.resolve("MyApp.app/Contents/Frameworks/My.framework/Versions/Current");
    assertThat(copiedLink).isSymbolicLink();
    assertThat(Files.readSymbolicLink(copiedLink)).isEqualTo(Path.of("A"));
    assertThat(copiedLink.resolve("My")).hasSameTextualContentAs(sourceFile);
    assertThat(copiedLink.resolve("My")).isExecutable();
  }

  private void createDirs(FileAccess fileAccess, Path dir) {

    fileAccess.mkdirs(dir.resolve("d1/d11/d111/d1111"));
    fileAccess.mkdirs(dir.resolve("d2/d22/d222"));
  }

  /**
   * Creates the symlinks with passing relative paths as source. This is used by the tests of {@link FileAccessImpl#symlink(Path, Path, boolean)}.
   *
   * @param fa the {@link FileAccess} to use.
   * @param dir the {@link Path} to the directory where the symlinks shall be created.
   * @param relative - {@code true} if the symbolic link shall be relative, {@code false} if it shall be absolute.
   */
  private void createSymlinksByPassingRelativeSource(FileAccess fa, Path dir, boolean relative) {

    fa.symlink(Path.of("."), dir.resolve("d1/d11/link_to_d1"), relative);
    // test if symbolic links or junctions can be overwritten with symlink()
    fa.symlink(Path.of(".."), dir.resolve("d1/d11/link_to_d1"), relative);

    fa.symlink(Path.of("."), dir.resolve("d1/d11/link_to_d11"), relative);
    fa.symlink(Path.of("d111"), dir.resolve("d1/d11/link_to_d111"), relative);
    fa.symlink(Path.of("d111/d1111"), dir.resolve("d1/d11/link_to_d1111"), relative);
    fa.symlink(Path.of("../../d1/../d2"), dir.resolve("d1/d11/link_to_d2"), relative);
    fa.symlink(Path.of("../../d2/d22"), dir.resolve("d1/d11/link_to_d22"), relative);
    fa.symlink(Path.of("../../d2/d22/d222"), dir.resolve("d1/d11/link_to_d222"), relative);

    fa.symlink(Path.of("../../d1/d11/link_to_d1"), dir.resolve("d2/d22/link_to_link_to_d1"), relative);
    fa.symlink(Path.of("../d1/d11/link_to_d1"), dir.resolve("d2/another_link_to_link_to_d1"), relative);
    fa.symlink(Path.of("d2/another_link_to_link_to_d1"), dir.resolve("link_to_another_link_to_link_to_d1"), relative);
  }

  /**
   * Creates the symlinks with passing absolute paths as source. This is used by the tests of {@link FileAccessImpl#symlink(Path, Path, boolean)}.
   *
   * @param fa the {@link FileAccess} to use.
   * @param dir the {@link Path} to the directory where the symlinks shall be created.
   * @param relative - {@code true} if the symbolic link shall be relative, {@code false} if it shall be absolute.
   */
  private void createSymlinks(FileAccess fa, Path dir, boolean relative) {

    fa.symlink(dir.resolve("d1/d11"), dir.resolve("d1/d11/link_to_d1"), relative);
    // test if symbolic links or junctions can be overwritten with symlink()
    fa.symlink(dir.resolve("d1"), dir.resolve("d1/d11/link_to_d1"), relative);

    fa.symlink(dir.resolve("d1/d11"), dir.resolve("d1/d11/link_to_d11"), relative);
    fa.symlink(dir.resolve("d1/d11/d111"), dir.resolve("d1/d11/link_to_d111"), relative);
    fa.symlink(dir.resolve("d1/d11/d111/d1111"), dir.resolve("d1/d11/link_to_d1111"), relative);
    fa.symlink(dir.resolve("d1/../d2"), dir.resolve("d1/d11/link_to_d2"), relative);
    fa.symlink(dir.resolve("d2/d22"), dir.resolve("d1/d11/link_to_d22"), relative);
    fa.symlink(dir.resolve("d2/d22/d222"), dir.resolve("d1/d11/link_to_d222"), relative);

    fa.symlink(dir.resolve("d1/d11/link_to_d1"), dir.resolve("d2/d22/link_to_link_to_d1"), relative);
    fa.symlink(dir.resolve("d1/d11/link_to_d1"), dir.resolve("d2/another_link_to_link_to_d1"), relative);
    fa.symlink(dir.resolve("d2/another_link_to_link_to_d1"), dir.resolve("link_to_another_link_to_link_to_d1"),
        relative);
  }

  /**
   * Checks if the symlinks exist. This is used by the tests of {@link FileAccessImpl#symlink(Path, Path, boolean)}.
   *
   * @param dir the {@link Path} to the directory where the symlinks are expected.
   */
  private void assertSymlinksExist(Path dir) {

    assertThat(dir.resolve("d1/d11/link_to_d1")).existsNoFollowLinks();
    assertThat(dir.resolve("d1/d11/link_to_d11")).existsNoFollowLinks();
    assertThat(dir.resolve("d1/d11/link_to_d111")).existsNoFollowLinks();
    assertThat(dir.resolve("d1/d11/link_to_d1111")).existsNoFollowLinks();
    assertThat(dir.resolve("d1/d11/link_to_d2")).existsNoFollowLinks();
    assertThat(dir.resolve("d1/d11/link_to_d22")).existsNoFollowLinks();
    assertThat(dir.resolve("d1/d11/link_to_d222")).existsNoFollowLinks();
    assertThat(dir.resolve("d2/d22/link_to_link_to_d1")).existsNoFollowLinks();
    assertThat(dir.resolve("d2/another_link_to_link_to_d1")).existsNoFollowLinks();
    assertThat(dir.resolve("link_to_another_link_to_link_to_d1")).existsNoFollowLinks();
  }

  /**
   * Checks if the symlinks are broken. This is used by the tests of {@link FileAccessImpl#symlink(Path, Path, boolean)}.
   *
   * @param dir the {@link Path} to the directory where the symlinks are expected.
   * @param readLinks - {@code true} if the symbolic link shall be read with {@link Files#readSymbolicLink(Path)}, this does not work for Windows
   *     junctions.
   */
  private void assertSymlinksAreBroken(Path dir, boolean readLinks) throws IOException {

    assertSymlinkIsBroken(dir.resolve("d1/d11/link_to_d1"), readLinks);
    assertSymlinkIsBroken(dir.resolve("d1/d11/link_to_d11"), readLinks);
    assertSymlinkIsBroken(dir.resolve("d1/d11/link_to_d111"), readLinks);
    assertSymlinkIsBroken(dir.resolve("d1/d11/link_to_d1111"), readLinks);
    assertSymlinkIsBroken(dir.resolve("d1/d11/link_to_d2"), readLinks);
    assertSymlinkIsBroken(dir.resolve("d1/d11/link_to_d22"), readLinks);
    assertSymlinkIsBroken(dir.resolve("d1/d11/link_to_d222"), readLinks);
    assertSymlinkIsBroken(dir.resolve("d2/d22/link_to_link_to_d1"), readLinks);
    assertSymlinkIsBroken(dir.resolve("d2/another_link_to_link_to_d1"), readLinks);
    assertSymlinkIsBroken(dir.resolve("link_to_another_link_to_link_to_d1"), readLinks);
  }

  /**
   * Checks if the symlink is broken. This is used by the tests of {@link FileAccessImpl#symlink(Path, Path, boolean)}.
   *
   * @param link the {@link Path} to the link.
   * @param readLinks - {@code true} if the symbolic link shall be read with {@link Files#readSymbolicLink(Path)}, this does not work for Windows
   *     junctions.
   */
  private void assertSymlinkIsBroken(Path link, boolean readLinks) throws IOException {

    try {
      Path realPath = link.toRealPath();
      if (Files.exists(realPath)) {
        fail("The link target " + realPath + " (from toRealPath) should not exist");
      }
    } catch (IOException e) { // toRealPath() throws exception for junctions
      assertThat(e).isInstanceOf(NoSuchFileException.class);
    }
    if (readLinks) {
      Path readPath = Files.readSymbolicLink(link);
      if (Files.exists(readPath)) {
        fail("The link target " + readPath + " (from readSymbolicLink) should not exist");
      }
    }
  }

  /**
   * Checks if the symlinks work. This is used by the tests of {@link FileAccessImpl#symlink(Path, Path, boolean)}.
   *
   * @param dir the {@link Path} to the directory where the symlinks are expected.
   * @param readLinks - {@code true} if the symbolic link shall be read with {@link Files#readSymbolicLink(Path)}, this does not work for Windows
   *     junctions.
   */
  private void assertSymlinksWork(Path dir, boolean readLinks) {

    assertSymlinkToRealPath(dir.resolve("d1/d11/link_to_d1"), dir.resolve("d1"));
    assertSymlinkToRealPath(dir.resolve("d1/d11/link_to_d11"), dir.resolve("d1/d11"));
    assertSymlinkToRealPath(dir.resolve("d1/d11/link_to_d111"), dir.resolve("d1/d11/d111"));
    assertSymlinkToRealPath(dir.resolve("d1/d11/link_to_d1111"), dir.resolve("d1/d11/d111/d1111"));
    assertSymlinkToRealPath(dir.resolve("d1/d11/link_to_d2"), dir.resolve("d2"));
    assertSymlinkToRealPath(dir.resolve("d1/d11/link_to_d22"), dir.resolve("d2/d22"));
    assertSymlinkToRealPath(dir.resolve("d1/d11/link_to_d222"), dir.resolve("d2/d22/d222"));
    assertSymlinkToRealPath(dir.resolve("d2/d22/link_to_link_to_d1"), dir.resolve("d1"));
    assertSymlinkToRealPath(dir.resolve("d2/another_link_to_link_to_d1"), dir.resolve("d1"));
    assertSymlinkToRealPath(dir.resolve("link_to_another_link_to_link_to_d1"), dir.resolve("d1"));

    if (readLinks) {
      assertSymlinkRead(dir.resolve("d1/d11/link_to_d1"), dir.resolve("d1"));
      assertSymlinkRead(dir.resolve("d1/d11/link_to_d11"), dir.resolve("d1/d11"));
      assertSymlinkRead(dir.resolve("d1/d11/link_to_d111"), dir.resolve("d1/d11/d111"));
      assertSymlinkRead(dir.resolve("d1/d11/link_to_d1111"), dir.resolve("d1/d11/d111/d1111"));
      assertSymlinkRead(dir.resolve("d1/d11/link_to_d2"), dir.resolve("d2"));
      assertSymlinkRead(dir.resolve("d1/d11/link_to_d22"), dir.resolve("d2/d22"));
      assertSymlinkRead(dir.resolve("d1/d11/link_to_d222"), dir.resolve("d2/d22/d222"));
      assertSymlinkRead(dir.resolve("d2/d22/link_to_link_to_d1"), dir.resolve("d1/d11/link_to_d1"));
      assertSymlinkRead(dir.resolve("d2/another_link_to_link_to_d1"), dir.resolve("d1/d11/link_to_d1"));
      assertSymlinkRead(dir.resolve("link_to_another_link_to_link_to_d1"),
          dir.resolve("d2/another_link_to_link_to_d1"));
    }
  }

  /**
   * Checks if the symlink works by checking {@link Path#toRealPath(LinkOption...)}} against the {@code trueTarget}. . This is used by the tests of
   * {@link FileAccessImpl#symlink(Path, Path, boolean)}.
   *
   * @param link the {@link Path} to the link.
   * @param trueTarget the {@link Path} to the true target.
   */
  private void assertSymlinkToRealPath(Path link, Path trueTarget) {

    Path realPath = null;
    try {
      realPath = link.toRealPath();
    } catch (IOException e) {
      fail("In method assertSymlinkToRealPath() could not call toRealPath() on link " + link, e);
    }
    assertThat(realPath).exists();
    assertThat(realPath).existsNoFollowLinks();
    assertThat(realPath).isEqualTo(realPath(trueTarget));
  }

  private static Path realPath(Path path) {

    try {
      return path.toRealPath();
    } catch (IOException e) {
      throw new IllegalStateException("Failed to get real path of " + path, e);
    }
  }

  /**
   * Checks if the symlink works by checking {@link Files#readSymbolicLink(Path)} against the {@code trueTarget}. This is used by the tests of
   * {@link FileAccessImpl#symlink(Path, Path, boolean)}. Only call this method if junctions are not used, since junctions can not be read with
   * {@link Files#readSymbolicLink(Path)}.
   *
   * @param link the {@link Path} to the link.
   * @param trueTarget the {@link Path} to the true target.
   */
  private void assertSymlinkRead(Path link, Path trueTarget) {

    Path readPath = null;
    try {
      readPath = Files.readSymbolicLink(link);
    } catch (IOException e) {
      fail("In method assertSymlinkRead() could not call readSymbolicLink() on link " + link, e);
    }
    assertThat(link.resolveSibling(readPath)).existsNoFollowLinks();
    assertThat(link.resolveSibling(readPath)).exists();
    try {
      assertThat(link.resolveSibling(readPath).toRealPath(LinkOption.NOFOLLOW_LINKS)).isEqualTo(trueTarget);
    } catch (IOException e) {
      fail("In method assertSymlinkRead() could not call toRealPath() on link.resolveSibling(readPath) for link " + link
          + " and readPath " + readPath, e);
    }
  }

  /**
   * Test of {@link FileAccessImpl#extractZip(Path, Path)}
   */
  @Test
  void testUnzip(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();

    // act
    context.getFileAccess()
        .extractZip(Path.of("src/test/resources/com/devonfw/tools/ide/io/executable_and_non_executable.zip"),
            tempDir);

    // assert
    assertThat(tempDir.resolve("executableFile.txt")).exists();
    assertThat(tempDir.resolve("nonExecutableFile.txt")).exists();
  }

  /**
   * Test of {@link FileAccessImpl#extractTar(Path, Path, TarCompression)} with {@link TarCompression#NONE} and checks if file permissions are preserved on
   * Unix.
   */
  @Test
  void testUntarWithNoneCompressionWithFilePermissions(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();
    if (context.getSystemInfo().isWindows()) {
      return;
    }

    // act
    context.getFileAccess()
        .extractTar(Path.of("src/test/resources/com/devonfw/tools/ide/io").resolve("executable_and_non_executable.tar"),
            tempDir, TarCompression.NONE);

    // assert
    assertPosixFilePermissions(tempDir.resolve("executableFile.txt"), "rwxrwxr-x");
    assertPosixFilePermissions(tempDir.resolve("nonExecutableFile.txt"), "rw-rw-r--");
  }

  /**
   * Test of {@link FileAccessImpl#extractTar(Path, Path, TarCompression)} with {@link TarCompression#GZ} and checks if file permissions are preserved on Unix.
   */
  @Test
  void testUntarWithGzCompressionWithFilePermissions(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();
    if (context.getSystemInfo().isWindows()) {
      return;
    }

    // act
    context.getFileAccess().extractTar(
        Path.of("src/test/resources/com/devonfw/tools/ide/io").resolve("executable_and_non_executable.tar.gz"), tempDir,
        TarCompression.GZ);

    // assert
    assertPosixFilePermissions(tempDir.resolve("executableFile.txt"), "rwxrwxr-x");
    assertPosixFilePermissions(tempDir.resolve("nonExecutableFile.txt"), "rw-rw-r--");
  }

  /**
   * Test of {@link FileAccessImpl#extractTar(Path, Path, TarCompression)} with {@link TarCompression#BZIP2} and checks if file permissions are preserved on
   * Unix.
   */
  @Test
  void testUntarWithBzip2CompressionWithFilePermissions(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();
    new IdeTestContext();
    if (context.getSystemInfo().isWindows()) {
      return;
    }

    // act
    context.getFileAccess().extractTar(
        Path.of("src/test/resources/com/devonfw/tools/ide/io").resolve("executable_and_non_executable.tar.bz2"),
        tempDir, TarCompression.BZIP2);

    // assert
    assertPosixFilePermissions(tempDir.resolve("executableFile.txt"), "rwxrwxr-x");
    assertPosixFilePermissions(tempDir.resolve("nonExecutableFile.txt"), "rw-rw-r--");
  }

  private void assertPosixFilePermissions(Path file, String permissions) {

    try {
      Set<PosixFilePermission> posixPermissions = Files.getPosixFilePermissions(file);
      String permissionStr = PosixFilePermissions.toString(posixPermissions);
      assertThat(permissions).isEqualTo(permissionStr);
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  @Test
  void testUntarWithGzipCompressionWithSymbolicLink(@TempDir Path tempDir) {

    // arrange
    WindowsSymlinkTestHelper.assumeSymlinksSupported();
    IdeTestContext context = new IdeTestContext();
    Path linkTarGz = Path.of("src/test/resources/com/devonfw/tools/ide/io/link.tar.gz");
    FileAccess fileAccess = context.getFileAccess();

    // act
    fileAccess.extractTar(linkTarGz, tempDir, TarCompression.GZ);

    // assert
    Path link = tempDir.resolve("link");
    assertThat(link).hasContent("hi");
    assertThat(fileAccess.toRealPath(link)).isEqualTo(realPath(tempDir.resolve("file")));
  }

  /**
   * Tests that a TAR with a hard-link entry whose linkName is stored as a path relative to the ARCHIVE ROOT (instead of relative to the directory of the link)
   * is extracted correctly. This is the layout produced by Node.js's tar library, e.g. used for pnpm archives, where a link entry
   * {@code dist/node_modules/which/LICENSE} stores the linkName {@code dist/node_modules/nopt/LICENSE}.
   */
  @Test
  void testUntarWithHardLinkWithRootRelativeTarget(@TempDir Path tempDir) throws IOException {

    // arrange
    IdeTestContext context = new IdeTestContext();
    Path archiveDir = tempDir.resolve("archive");
    Files.createDirectories(archiveDir);
    Path tarGz = archiveDir.resolve("hardlink_root_relative.tar.gz");
    assertThat(tarGz).doesNotExist();
    try (GzipCompressorOutputStream gzipOut = new GzipCompressorOutputStream(Files.newOutputStream(tarGz));
        TarArchiveOutputStream tarOut = new TarArchiveOutputStream(gzipOut)) {

      TarArchiveEntry target = new TarArchiveEntry("dist/node_modules/nopt/LICENSE");
      byte[] content = "hi\n".getBytes();
      target.setSize(content.length);
      tarOut.putArchiveEntry(target);
      tarOut.write(content);
      tarOut.closeArchiveEntry();

      TarArchiveEntry linkEntry = new TarArchiveEntry("dist/node_modules/which/LICENSE", (byte) TarArchiveEntry.LF_LINK);
      linkEntry.setLinkName("dist/node_modules/nopt/LICENSE");
      tarOut.putArchiveEntry(linkEntry);
      tarOut.closeArchiveEntry();
    }

    // act
    context.getFileAccess().extractTar(tarGz, tempDir.resolve("installation"), TarCompression.GZ);

    // assert
    Path installation = tempDir.resolve("installation");
    Path targetFile = installation.resolve("dist/node_modules/nopt/LICENSE");
    Path hardLink = installation.resolve("dist/node_modules/which/LICENSE");
    assertThat(targetFile).hasContent("hi\n");
    assertThat(hardLink).hasContent("hi\n");
    // the hard link must point to the target file inside the installation, not to a doubled path
    assertThat(Files.isSameFile(hardLink, targetFile)).isTrue();
  }

  /**
   * Test of {@link FileAccessImpl#extractTar(Path, Path, TarCompression)} with a TAR containing a hard-link entry whose linkName follows the POSIX convention
   * and is relative to the directory containing the link.
   */
  @Test
  void testUntarWithHardLinkWithDirectoryRelativeTarget(@TempDir Path tempDir) throws IOException {

    // arrange
    IdeTestContext context = new IdeTestContext();
    Path archiveDir = tempDir.resolve("archive");
    Files.createDirectories(archiveDir);
    Path tarGz = archiveDir.resolve("hardlink_directory_relative.tar.gz");
    try (GzipCompressorOutputStream gzipOut = new GzipCompressorOutputStream(Files.newOutputStream(tarGz));
        TarArchiveOutputStream tarOut = new TarArchiveOutputStream(gzipOut)) {

      TarArchiveEntry target = new TarArchiveEntry("bin/node");
      byte[] content = "node".getBytes();
      target.setSize(content.length);
      tarOut.putArchiveEntry(target);
      tarOut.write(content);
      tarOut.closeArchiveEntry();

      TarArchiveEntry linkEntry = new TarArchiveEntry("lib/node", (byte) TarArchiveEntry.LF_LINK);
      linkEntry.setLinkName("../bin/node");
      tarOut.putArchiveEntry(linkEntry);
      tarOut.closeArchiveEntry();
    }

    // act
    context.getFileAccess().extractTar(tarGz, tempDir.resolve("installation"), TarCompression.GZ);

    // assert
    Path installation = tempDir.resolve("installation");
    Path targetFile = installation.resolve("bin/node");
    Path hardLink = installation.resolve("lib/node");
    assertThat(hardLink).hasContent("node");
    assertThat(Files.isSameFile(hardLink, targetFile)).isTrue();
  }

  @Test
  void testUnzipWithSymbolicLink(@TempDir(cleanup = CleanupMode.NEVER) Path tempDir) {

    // arrange
    WindowsSymlinkTestHelper.assumeSymlinksSupported();
    IdeTestContext context = new IdeTestContext();
    Path linkZip = Path.of("src/test/resources/com/devonfw/tools/ide/io/link.zip");
    FileAccess fileAccess = context.getFileAccess();

    // act
    fileAccess.extractZip(linkZip, tempDir);

    // assert
    Path link = tempDir.resolve("link");
    assertThat(link).hasContent("hi");
    assertThat(fileAccess.toRealPath(link)).isEqualTo(realPath(tempDir.resolve("file")));
  }

  /**
   * Test of {@link FileAccessImpl#extractZip(Path, Path)} and checks if file permissions are preserved on Unix.
   */
  @Test
  void testUnzipWithFilePermissions(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();
    if (context.getSystemInfo().isWindows()) {
      return;
    }

    // act
    context.getFileAccess()
        .extractZip(Path.of("src/test/resources/com/devonfw/tools/ide/io/executable_and_non_executable.zip"), tempDir);

    // assert
    assertPosixFilePermissions(tempDir.resolve("executableFile.txt"), "rwxrwxr-x");
    assertPosixFilePermissions(tempDir.resolve("nonExecutableFile.txt"), "rw-rw-r--");
  }

  /**
   * Test of {@link FileAccessImpl#extractZip(Path, Path)} with a symlink entry that appears before its target in the ZIP.
   * Specifically validates the two-phase extraction: symlinks are collected first and created only after all regular files are written.
   */
  @Test
  void testUnzipWithSymbolicLinkBeforeTarget(@TempDir Path tempDir) {

    // arrange
    WindowsSymlinkTestHelper.assumeSymlinksSupported();
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = context.getFileAccess();

    // act
    fileAccess.extractZip(Path.of("src/test/resources/com/devonfw/tools/ide/io/link_reversed.zip"), tempDir);

    // assert - symlink must resolve correctly even though its entry preceded the target entry in the ZIP
    Path link = tempDir.resolve("link");
    assertThat(link).hasContent("hi");
    assertThat(fileAccess.toRealPath(link)).isEqualTo(realPath(tempDir.resolve("file")));
  }

  /**
   * Test of {@link FileAccessImpl#extractZip(Path, Path)} with a ZIP that carries no Unix attributes (as produced by Windows tools).
   * Verifies that extraction succeeds without exceptions and files are written with correct content.
   */
  @Test
  void testUnzipWithoutUnixAttributes(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();

    // act - must not throw even though unix mode is 0 for every entry
    context.getFileAccess()
        .extractZip(Path.of("src/test/resources/com/devonfw/tools/ide/io/no_unix_attrs.zip"), tempDir);

    // assert
    assertThat(tempDir.resolve("file.txt")).hasContent("content");
  }

  /**
   * Test of {@link FileAccessImpl#extractZip(Path, Path)} with a ZIP containing both an executable file and a symlink pointing to it.
   * Verifies that file permissions and symlink resolution work correctly together.
   */
  @Test
  void testUnzipWithSymbolicLinkToExecutable(@TempDir Path tempDir) {

    // arrange
    WindowsSymlinkTestHelper.assumeSymlinksSupported();
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = context.getFileAccess();

    // act
    fileAccess.extractZip(Path.of("src/test/resources/com/devonfw/tools/ide/io/executable_and_symlink.zip"), tempDir);

    // assert - symlink resolves to the executable
    Path link = tempDir.resolve("link");
    assertThat(fileAccess.toRealPath(link)).isEqualTo(realPath(tempDir.resolve("executable.sh")));

    // assert - executable permission preserved (Unix only)
    if (!context.getSystemInfo().isWindows()) {
      assertPosixFilePermissions(tempDir.resolve("executable.sh"), "rwxr-xr-x");
    }
  }

  /**
   * Test of {@link FileAccessImpl#extractZip(Path, Path)} with a symlink that points to a directory.
   */
  @Test
  void testUnzipWithSymbolicLinkToDirectory(@TempDir Path tempDir) {

    // arrange
    WindowsSymlinkTestHelper.assumeSymlinksSupported();
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = context.getFileAccess();

    // act
    fileAccess.extractZip(Path.of("src/test/resources/com/devonfw/tools/ide/io/symlink_to_dir.zip"), tempDir);

    // assert
    Path dirlink = tempDir.resolve("dirlink");
    assertThat(dirlink).isSymbolicLink();
    assertThat(fileAccess.toRealPath(dirlink)).isEqualTo(realPath(tempDir.resolve("subdir")));
    assertThat(dirlink.resolve("file.txt")).hasContent("hello");
  }

  /**
   * Test of {@link FileAccessImpl#extractZip(Path, Path)} with a symlink that uses a relative {@code ../} path to point to a file in a parent directory.
   */
  @Test
  void testUnzipWithRelativeParentSymbolicLink(@TempDir Path tempDir) {

    // arrange
    WindowsSymlinkTestHelper.assumeSymlinksSupported();
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = context.getFileAccess();

    // act
    fileAccess.extractZip(Path.of("src/test/resources/com/devonfw/tools/ide/io/symlink_relative_parent.zip"), tempDir);

    // assert
    Path link = tempDir.resolve("subdir").resolve("link");
    assertThat(link).hasContent("hi");
    assertThat(fileAccess.toRealPath(link)).isEqualTo(realPath(tempDir.resolve("file")));
  }

  /**
   * Test of {@link FileAccessImpl#extractZip(Path, Path)} with a simulated Mac OS.
   * Verifies that file permissions are applied on macOS (same non-Windows code path as Linux).
   * Disabled on actual Windows because {@link java.nio.file.Files#getPosixFilePermissions} is unavailable there.
   */
  @Test
  @DisabledOnOs(OS.WINDOWS)
  void testUnzipFilePermissionsOnSimulatedMac(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();
    context.setSystemInfo(SystemInfoMock.MAC_X64);

    // act
    context.getFileAccess()
        .extractZip(Path.of("src/test/resources/com/devonfw/tools/ide/io/executable_and_non_executable.zip"), tempDir);

    // assert - permissions from ZIP are applied on macOS just like on Linux
    assertPosixFilePermissions(tempDir.resolve("executableFile.txt"), "rwxrwxr-x");
    assertPosixFilePermissions(tempDir.resolve("nonExecutableFile.txt"), "rw-rw-r--");
  }

  /**
   * Test of {@link FileAccessImpl#extractZip(Path, Path)} with a simulated Windows OS.
   * Verifies that the {@code isWindows()} guard in onFileCopiedFromZip suppresses the POSIX
   * permission call, so the executable bit stored in the ZIP is NOT applied to the extracted file.
   * <p>
   * This test intentionally runs only on Linux/Mac: the whole point is to verify the guard from a machine where POSIX
   * permissions are observable via {@link java.nio.file.Files#getPosixFilePermissions}. On actual Windows that API is
   * unavailable and the guard is trivially always active, so there is nothing meaningful to assert.
   */
  @Test
  @DisabledOnOs(OS.WINDOWS)
  void testUnzipFilePermissionsSkippedOnSimulatedWindows(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();
    context.setSystemInfo(SystemInfoMock.WINDOWS_X64);

    // act
    context.getFileAccess()
        .extractZip(Path.of("src/test/resources/com/devonfw/tools/ide/io/executable_and_non_executable.zip"), tempDir);

    // assert - execute bit must NOT be set: the isWindows() guard suppressed setPosixFilePermissions,
    // and Files.copy never adds execute bits on its own
    try {
      Set<PosixFilePermission> perms = Files.getPosixFilePermissions(tempDir.resolve("executableFile.txt"));
      assertThat(perms).doesNotContain(PosixFilePermission.OWNER_EXECUTE);
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  /**
   * Test of {@link FileAccessImpl#compress(Path, java.io.OutputStream, String)} / {@link FileAccessImpl#extractZip(Path, Path)} with a full
   * compress → extract round-trip, checking that the executable bit survives on Unix.
   * <p>
   * This is the regression guard for the runtime zip path used when a tool archive is served by the mock repository: previously the executable bit was
   * silently dropped for zip entries (unlike tar entries), so on Linux/Mac the extracted launcher (e.g. {@code bin/dart}) would no longer be executable.
   */
  @Test
  @DisabledOnOs(OS.WINDOWS)
  void testCompressAndExtractZipPreservesExecutableBit(@TempDir Path tempDir) throws IOException {

    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = new FileAccessImpl(context);
    Path srcDir = tempDir.resolve("sdk");
    fileAccess.mkdirs(srcDir);
    Path exe = srcDir.resolve("launcher");
    Path plain = srcDir.resolve("data.txt");
    Files.writeString(exe, "executable content");
    Files.writeString(plain, "plain content");
    Files.setPosixFilePermissions(exe, PosixFilePermissions.fromString("rwxr-xr-x"));
    Files.setPosixFilePermissions(plain, PosixFilePermissions.fromString("rw-r--r--"));

    // act - compress the directory to a zip and extract it again
    Path zipFile = tempDir.resolve("sdk.zip");
    try (OutputStream out = Files.newOutputStream(zipFile)) {
      fileAccess.compress(srcDir, out, "sdk.zip");
    }
    Path targetDir = tempDir.resolve("extracted");
    fileAccess.extractZip(zipFile, targetDir);

    // assert - the executable bit must survive the round-trip, while the plain file stays non-executable
    assertPosixFilePermissions(targetDir.resolve("launcher"), "rwxr-xr-x");
    assertPosixFilePermissions(targetDir.resolve("data.txt"), "rw-r--r--");
  }

  /**
   * Test of {@link FileAccessImpl#extractDmg(Path, Path)} with a progress bar for copying the mounted app.
   */
  @Test
  void testExtractDmgWithProgressBar(@TempDir Path tempDir) throws IOException {

    // arrange
    IdeTestContext context = newContext(tempDir);
    context.setIdeHome(tempDir);
    context.setSystemInfo(SystemInfoMock.MAC_X64);
    ProcessContext processContext = Mockito.mock(ProcessContext.class);
    context.setProcessContext(processContext);
    Path appPath = context.getIdeHome().resolve(IdeContext.FOLDER_UPDATES).resolve(IdeContext.FOLDER_VOLUME).resolve("MyApp.app");
    Path resourceFile = appPath.resolve("Contents/Resources/resource.txt");
    Path executableFile = appPath.resolve("Contents/MacOS/myapp");
    Files.createDirectories(resourceFile.getParent());
    Files.createDirectories(executableFile.getParent());
    Files.writeString(resourceFile, "x".repeat(150_000));
    Files.writeString(executableFile, "#!/bin/sh\necho myapp\n");
    boolean posix = !SystemInfoImpl.INSTANCE.isWindows();
    if (posix) {
      Files.setPosixFilePermissions(executableFile, PosixFilePermissions.fromString("rwxr-xr-x"));
    }
    long appSize = Files.size(resourceFile) + Files.size(executableFile);
    Path target = tempDir.resolve("target");
    Path targetApp = target.resolve(appPath.getFileName());

    // act
    context.getFileAccess().extractDmg(tempDir.resolve("MyApp.dmg"), target);

    // assert
    assertThat(targetApp.resolve(appPath.relativize(resourceFile))).hasSameBinaryContentAs(resourceFile);
    assertThat(targetApp.resolve(appPath.relativize(executableFile))).hasSameBinaryContentAs(executableFile);
    if (posix) {
      assertPosixFilePermissions(targetApp.resolve(appPath.relativize(executableFile)), "rwxr-xr-x");
    }
    IdeProgressBarTestImpl progressBar = context.getProgressBarMap().get(IdeProgressBar.TITLE_COPYING);
    assertThat(progressBar).isNotNull();
    assertThat(progressBar.getMaxSize()).isEqualTo(appSize);
    assertThat(progressBar.getCurrentProgress()).isEqualTo(appSize);
    assertThat(progressBar.getEventList()).hasSizeGreaterThan(2);
  }

  /**
   * Test of {@link FileAccessImpl#generatePermissionString(int)}.
   */
  @Test
  void testGeneratePermissionString() {

    assertThat(generatePermissionString(0)).isEqualTo("---------");
    assertThat(generatePermissionString(436)).isEqualTo("rw-rw-r--");
    assertThat(generatePermissionString(948)).isEqualTo("rw-rw-r--");
    assertThat(generatePermissionString(509)).isEqualTo("rwxrwxr-x");
    assertThat(generatePermissionString(511)).isEqualTo("rwxrwxrwx");
  }

  /**
   * Tests if extract was called with disabled extract param, the archive will be moved.
   *
   * @param tempDir temporary directory to use.
   */
  @Test
  void testDisabledExtractMovesArchive(@TempDir Path tempDir) {
    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccessImpl fileAccess = new FileAccessImpl(context);
    Path downloadArchive = tempDir.resolve("downloaded.zip");
    fileAccess.touch(downloadArchive);
    Path installationPath = tempDir.resolve("installation");
    Path targetPath = installationPath.resolve("downloaded.zip");
    boolean extract = false;
    // act
    fileAccess.extract(downloadArchive, installationPath, f -> {
    }, extract);
    // assert
    assertThat(targetPath).exists();
  }

  /**
   * Tests if a tgz archive with a sub folder can be extracted to a target folder properly.
   *
   * @param tempDir temporary directory to use.
   * @throws IOException when a file could not be created.
   */
  @Test
  void testExtractTgzArchive(@TempDir Path tempDir) throws IOException {
    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccessImpl fileAccess = new FileAccessImpl(context);
    Path downloadedTgz = tempDir.resolve("downloaded.tgz");
    fileAccess.touch(downloadedTgz);
    try (GzipCompressorOutputStream gzipOut = new GzipCompressorOutputStream(Files.newOutputStream(downloadedTgz));
        TarArchiveOutputStream tarOut = new TarArchiveOutputStream(gzipOut)) {

      // Create a subfolder entry
      TarArchiveEntry subfolderEntry = new TarArchiveEntry("subfolder/");
      subfolderEntry.setMode(TarArchiveEntry.DEFAULT_DIR_MODE);
      tarOut.putArchiveEntry(subfolderEntry);
      tarOut.closeArchiveEntry();

      // Add a file to the subfolder
      TarArchiveEntry fileEntry = new TarArchiveEntry("subfolder/testfile2.txt");
      fileEntry.setSize(12);
      tarOut.putArchiveEntry(fileEntry);
      tarOut.write("Hello World2".getBytes());
      tarOut.closeArchiveEntry();

      // create a file in the root of the archive
      TarArchiveEntry entry = new TarArchiveEntry("testfile.txt");
      entry.setSize(11);
      tarOut.putArchiveEntry(entry);
      tarOut.write("Hello World".getBytes());
      tarOut.closeArchiveEntry();
    }
    Path installationPath = tempDir.resolve("installation");
    // act
    fileAccess.extractTar(downloadedTgz, installationPath, TarCompression.GZ);
    // assert
    assertThat(installationPath.resolve("testfile.txt")).exists();
    assertThat(installationPath.resolve("subfolder").resolve("testfile2.txt")).exists();
  }

  /**
   * Test of {@link FileAccessImpl#test7zExtraction(Path, Path)}
   */
  @Test
  void test7zExtraction(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();

    // act
    context.getFileAccess()
        .extract7z(Path.of("src/test/resources/com/devonfw/tools/ide/io/executable_and_non_executable.7z"),
          tempDir);

    // assert
    assertThat(tempDir.resolve("executableFile.txt")).exists();
    assertThat(tempDir.resolve("nonExecutableFile.txt")).exists();
  }

  /**
   * Test of {@link FileAccessImpl#extract7z(Path, Path)} and checks if file permissions are preserved on Unix.
   */
  @Test
  void test7zExtractionWithFilePermissions(@TempDir Path tempDir) {

    // arrange
    IdeTestContext context = new IdeTestContext();
    if (context.getSystemInfo().isWindows()) {
      return;
    }

    // act
    context.getFileAccess()
        .extract7z(Path.of("src/test/resources/com/devonfw/tools/ide/io/executable_and_non_executable.7z"), tempDir);

    // assert
    assertPosixFilePermissions(tempDir.resolve("executableFile.txt"), "rwxrwxr-x");
    assertPosixFilePermissions(tempDir.resolve("nonExecutableFile.txt"), "rw-rw-r--");
  }

  @Test
  void test7zExtractionWithSymbolicLink(@TempDir Path tempDir) {

    // arrange
    WindowsSymlinkTestHelper.assumeSymlinksSupported();
    IdeTestContext context = new IdeTestContext();
    Path link7z = Path.of("src/test/resources/com/devonfw/tools/ide/io/link.7z");
    FileAccess fileAccess = context.getFileAccess();

    // act
    fileAccess.extract7z(link7z, tempDir);

    // assert
    Path link = tempDir.resolve("link");
    assertThat(link).hasContent("hi");
    assertThat(fileAccess.toRealPath(link)).isEqualTo(realPath(tempDir.resolve("file")));
  }

  /**
   * Tests if a file can be found within a list of folders.
   *
   * @param tempDir temporary directory to use.
   */
  @Test
  void testFindExistingFileInFolders(@TempDir Path tempDir) {
    IdeTestContext context = new IdeTestContext();
    FileAccessImpl fileAccess = new FileAccessImpl(context);
    Path subfolder1 = tempDir.resolve("subfolder1");
    fileAccess.mkdirs(subfolder1);
    fileAccess.touch(subfolder1.resolve("testfile"));
    Path subfolder2 = tempDir.resolve("subfolder2");
    fileAccess.mkdirs(subfolder2);
    fileAccess.touch(subfolder2.resolve("targetfile"));
    List<Path> pathList = new ArrayList<>();
    pathList.add(subfolder1);
    pathList.add(subfolder2);
    Path foundFile = fileAccess.findExistingFile("targetfile", pathList);
    assertThat(foundFile).exists();
  }


  /**
   * Tests if {@link FileAccess#download(String, Path)} of a file path as URL will copy the file and use a progress-bar if the file size is bigger than 100Kb.
   *
   * @param tempDir temporary directory to use.
   */
  @Test
  void testDownloadLargeFileWithProgressBar(@TempDir Path tempDir) throws IOException {

    //arrange
    String taskName = "Copying";
    IdeTestContext context = newContext(tempDir);
    Path tempFile = tempDir.resolve("tempFile");
    Path archiveFile = tempDir.resolve("targetFolder");
    FileAccess fileAccess = context.getFileAccess();
    String line = "0123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789";
    List<String> lines = new ArrayList<>();
    for (int i = 0; i < 1000; i++) {
      lines.add(line);
    }
    fileAccess.writeFileLines(lines, tempFile);
    long fileSize = Files.size(tempFile);
    String source = tempFile.toString();

    //act
    fileAccess.download(source, archiveFile);

    //assert
    assertProgressBar(context, "Copying", fileSize);
    assertThat(archiveFile).hasSize(fileSize).hasSameBinaryContentAs(tempFile);
    IdeProgressBarTestImpl progressBar = context.getProgressBarMap().get(taskName);
    assertThat(progressBar.getMaxSize()).isEqualTo(fileSize);
  }


  /**
   * Tests if {@link FileAccess#download(String, Path)} of a file path as URL will copy the file and not use a progress-bar if the file size is small.
   *
   * @param tempDir temporary directory to use.
   */
  @Test
  void testDownloadSmallFileWithoutProgressBar(@TempDir Path tempDir) throws IOException {

    //arrange
    String taskName = "Copying";
    IdeTestContext context = newContext(tempDir);
    Path tempFile = tempDir.resolve("tempFile");
    Path archiveFile = tempDir.resolve("targetFolder");
    FileAccess fileAccess = context.getFileAccess();
    String line = "0123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789";
    fileAccess.writeFileContent(line, tempFile);
    long fileSize = 100;
    String source = tempFile.toString();

    //act
    fileAccess.download(source, archiveFile);

    //assert
    assertThat(context.getProgressBarMap()).isEmpty();
    assertThat(archiveFile).hasSize(fileSize).hasSameBinaryContentAs(tempFile);
  }

  /**
   * Test of {@link FileAccessImpl#symlink(Path, Path, boolean)} when broken junctions exist. This simulates the scenario described in issue #1169 where mklink
   * fails with "Cannot create a file when that file already exists" when trying to create a junction over a broken junction.
   */
  @Test
  @EnabledOnOs(OS.WINDOWS)
  void testSymlinkOverwritesBrokenJunction(@TempDir Path tempDir) throws IOException {

    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = new FileAccessImpl(context);
    Path sourceDir = tempDir.resolve("source");
    Path targetLink = tempDir.resolve("junction");

    // Create initial source directory and junction
    fileAccess.mkdirs(sourceDir);
    fileAccess.symlink(sourceDir, targetLink, false);

    // Verify junction was created and works
    assertThat(targetLink).existsNoFollowLinks();
    assertThat(targetLink.toRealPath()).isEqualTo(realPath(sourceDir));

    // Simulate the scenario: delete the source directory to break the junction
    fileAccess.delete(sourceDir);

    // Verify the junction is now broken (exists but points to non-existent target)
    assertThat(targetLink).existsNoFollowLinks(); // junction still exists
    assertThat(sourceDir).doesNotExist(); // but target is gone

    // Create a new source directory at different location
    Path newSourceDir = tempDir.resolve("newSource");
    fileAccess.mkdirs(newSourceDir);

    // act - This should not fail even though a broken junction exists at targetLink
    fileAccess.symlink(newSourceDir, targetLink, false);

    // assert - The junction should now point to the new source
    assertThat(targetLink).existsNoFollowLinks();
    assertThat(targetLink.toRealPath()).isEqualTo(realPath(newSourceDir));
  }

  /**
   * Test of enhanced {@link FileAccessImpl#isJunction(Path)} method to ensure it handles broken junctions gracefully. This simulates the enhanced logic for
   * detecting broken junctions on non-Windows systems.
   */
  @Test
  void testIsJunctionHandlesBrokenLinks(@TempDir Path tempDir) throws IOException {

    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = new FileAccessImpl(context);

    if (!context.getSystemInfo().isWindows()) {
      // On non-Windows, create a broken symlink to simulate a broken junction
      Path sourceDir = tempDir.resolve("source");
      Path brokenLink = tempDir.resolve("brokenLink");

      fileAccess.mkdirs(sourceDir);
      fileAccess.symlink(sourceDir, brokenLink, false);

      // Verify link works initially
      assertThat(brokenLink).existsNoFollowLinks();
      assertThat(brokenLink.toRealPath()).isEqualTo(realPath(sourceDir));

      // Delete the source to break the link
      fileAccess.delete(sourceDir);

      // The broken symlink should still exist but point to nothing
      assertThat(brokenLink).existsNoFollowLinks();
      assertThat(sourceDir).doesNotExist();

      // act & assert - the enhanced symlink method should handle the broken link
      Path newSource = tempDir.resolve("newSource");
      fileAccess.mkdirs(newSource);

      // This should not fail, even with the broken symlink
      fileAccess.symlink(newSource, brokenLink, false);
      assertThat(brokenLink.toRealPath()).isEqualTo(realPath(newSource));
    } else {
      // On Windows, just test that basic junction functionality works
      Path sourceDir = tempDir.resolve("source");
      Path junctionLink = tempDir.resolve("junction");

      fileAccess.mkdirs(sourceDir);
      fileAccess.symlink(sourceDir, junctionLink, false);

      assertThat(junctionLink).existsNoFollowLinks();
      assertThat(junctionLink.toRealPath()).isEqualTo(realPath(sourceDir));
    }
  }

  /**
   * Test of {@link FileAccess#getBinPath(Path)} and {@link FileAccess#getBinParentPath(Path)}.
   */
  @Test
  void testBinPath() {

    // arrange
    FileAccess fileAccess = new IdeTestContext().getFileAccess();
    Path projects = Path.of("src/test/resources/ide-projects");
    Path rootPath = projects.resolve("basic/project/software/java");
    Path binPath = rootPath.resolve("bin");

    // act
    Path testBinPath = fileAccess.getBinPath(rootPath);
    Path testRootPath = fileAccess.getBinParentPath(binPath);

    // assert
    assertThat(testBinPath).isEqualTo(binPath);
    assertThat(testRootPath).isEqualTo(rootPath);
    assertThat(fileAccess.getBinPath(projects)).isSameAs(projects);
    assertThat(fileAccess.getBinParentPath(projects)).isSameAs(projects);
  }

  @Test
  void testFindAncestor() {

    verifyFindAncestor("projects/myproject/workspaces/test/foo/bar", "projects/myproject/workspaces", 1, "projects/myproject/workspaces/test");
    verifyFindAncestor("projects/myproject/workspaces/test/foo", "projects/myproject/workspaces", 2, "projects/myproject/workspaces/test/foo");
    verifyFindAncestor("projects/_ide/software/default/intellij/ultimate/2025.3/Contents/MacOS/bin/idea.sh", "projects/_ide/software/default/intellij", 2,
        "projects/_ide/software/default/intellij/ultimate/2025.3");
    verifyFindAncestor("projects/myproject/workspaces/test/foo/bar", "projects/otherproject/workspaces", 1, null);
    verifyFindAncestor(null, null, 1, null);
  }

  private void verifyFindAncestor(String path, String baseDir, int subfolderCount, String expectedResult) {

    FileAccess fileAccess = new IdeTestContext().getFileAccess();
    Path result = fileAccess.findAncestor(asPath(path), asPath(baseDir), subfolderCount);
    AbstractPathAssert<?> assertion = assertThat(result).as("findAncestor(" + path + ", " + baseDir + ", " + subfolderCount);
    if (expectedResult == null) {
      assertion.isNull();
    } else {
      assertion.isEqualTo(Path.of(expectedResult).toAbsolutePath());
    }
  }

  private static Path asPath(String path) {
    if (path == null) {
      return null;
    }
    return Path.of(path);
  }

  @Test
  void testIsNonEmptyFile(@TempDir Path tempDir) throws IOException {

    // arrange
    FileAccess fileAccess = new IdeTestContext().getFileAccess();

    // act + assert
    assertThat(fileAccess.isNonEmptyFile(tempDir)).isFalse();
    assertThat(fileAccess.isNonEmptyFile(tempDir.resolve("non-existing-file"))).isFalse();
    Path existingFile = tempDir.resolve("existing-file");
    Files.createFile(existingFile);
    assertThat(fileAccess.isNonEmptyFile(existingFile)).isFalse();
    Files.writeString(existingFile, "content");
    assertThat(fileAccess.isNonEmptyFile(existingFile)).isTrue();
  }

  /**
   * Regression test for #1738: delete must remove directory links themselves and never recurse into their targets.
   */
  @Test
  void testDeleteDoesNotFollowDirectoryLinks(@TempDir Path tempDir) throws IOException {

    // arrange
    IdeTestContext context = new IdeTestContext();
    FileAccess fileAccess = new FileAccessImpl(context);
    Path root = tempDir.resolve("root");
    Path child = root.resolve("child");
    Path loop = root.resolve("ai");
    fileAccess.mkdirs(child);
    Files.writeString(child.resolve("readme"), "hello");
    fileAccess.symlink(root, loop, false);
    assertThat(loop).existsNoFollowLinks();

    // act
    fileAccess.delete(root);

    // assert
    assertThat(root).doesNotExist();
    assertThat(tempDir).isDirectory();
  }

  @Test
  void testGetPathEnd() {

    // arrange
    Path path = Path.of("f0/f1/f2/f3/f4/f5");
    FileAccess fileAccess = new IdeTestContext().getFileAccess();

    // act
    Path rest = fileAccess.getPathEnd(path, 4);

    // assert
    assertThat(rest).isEqualTo(Path.of("f4/f5"));

    // arrange
    path = path.toAbsolutePath();

    // act
    rest = fileAccess.getPathEnd(path, path.getNameCount() - 3);

    // assert
    assertThat(rest).isEqualTo(Path.of("f3/f4/f5"));
  }

  @Test
  void testGetPathStart() {

    // arrange
    Path path = Path.of("f0/f1/f2/f3/f4/f5");
    FileAccess fileAccess = new IdeTestContext().getFileAccess();

    // act
    Path rest = fileAccess.getPathStart(path, 3);

    // assert
    assertThat(rest).isEqualTo(Path.of("f0/f1/f2/f3"));

    // arrange
    path = path.toAbsolutePath();

    // act
    rest = fileAccess.getPathStart(path, path.getNameCount() - 3);

    // assert
    assertThat(rest).isEqualTo(Path.of("f0/f1/f2/f3").toAbsolutePath());
  }

  @Test
  void testGetCommonNameCount() {

    // arrange
    Path path1 = Path.of("f0/f1/f2/f3/f4/f5");
    Path path2 = Path.of("f0/f1/fx/f3");
    FileAccess fileAccess = new IdeTestContext().getFileAccess();

    // assert
    assertThat(fileAccess.getCommonNameCount(null, null)).isEqualTo(-1);
    assertThat(fileAccess.getCommonNameCount(path1, null)).isEqualTo(-1);
    assertThat(fileAccess.getCommonNameCount(null, path2)).isEqualTo(-1);

    // act
    int count = fileAccess.getCommonNameCount(path1, path2);

    // assert
    assertThat(count).isEqualTo(2);
    assertThat(fileAccess.getCommonNameCount(path1.toAbsolutePath(), path2)).isEqualTo(-1);
    assertThat(fileAccess.getCommonNameCount(path1.toAbsolutePath().getRoot().resolve(path2), path2)).isEqualTo(-1); // C:/f0/f1/fx/f3 != f0/f1/fx/f3

    // arrange
    path1 = path1.toAbsolutePath();
    path2 = path2.toAbsolutePath();

    // act
    count = fileAccess.getCommonNameCount(path1, path2);

    // assert
    assertThat(count).isEqualTo(Path.of("").toAbsolutePath().getNameCount() + 2);
  }

  /**
   * Regression test for <a href="https://github.com/devonfw/IDEasy/issues/2850">#2850</a>: when a project to be backed up
   * is located directly below {@code IDE_ROOT} and {@code IDE_ROOT} is one level below a file system root (e.g.
   * {@code C:\projects\test-ideasy} on Windows), {@link FileAccessImpl#backup} calls
   * {@code appendParentPath(backupPath, source.getParent(), 2)}. The recursion reaches the file system root while
   * {@code max > 0}, and a root path has no file name, so the old implementation threw a {@link NullPointerException}
   * when resolving {@code parent.getFileName()} ({@code null}).
   */
  @Test
  void testAppendParentPathWhenParentReachesFileSystemRoot() {
    // arrange - mirror the exact arguments of FileAccessImpl#backup: the source is two levels below the file system root
    Path root = Path.of("").toAbsolutePath().getRoot();
    Path source = root.resolve("projects").resolve("test-ideasy");
    Path parent = source.getParent(); // this is what backup() passes as fileOrFolder.getParent()
    Path backupBase = root.resolve(IdeContext.FOLDER_BACKUPS).resolve("2026-01-01").resolve("12-00-00_test-ideasy");

    // act - before the fix this threw a NullPointerException as the recursion resolved the (null) file name of the root
    Path result = FileAccessImpl.appendParentPath(backupBase, parent, 2);

    // assert - it returns a valid path that preserved the source's parent directory name
    assertThat(result).isNotNull();
    assertThat(result.endsWith(Path.of("projects"))).isTrue();
  }

  @Test
  void testAppendParentPathWithNullParentAndMax() {
    Path path = Path.of("backups").resolve("test");
    assertThat(FileAccessImpl.appendParentPath(path, null, 2)).isEqualTo(path);
    assertThat(FileAccessImpl.appendParentPath(path, Path.of("a").resolve("b"), 0)).isEqualTo(path);
  }

  /**
   * End-to-end test of {@link FileAccessImpl#backup} as performed by the {@code create} commandlet: the existing (non-empty) project
   * is moved to a valid backup directory, its directory structure and file content are preserved. Note that the {@code @TempDir}
   * is located far below the file system root, so the two parent names of {@code appendParentPath} are exhausted before a root
   * is reached - the NPE path of <a href="https://github.com/devonfw/IDEasy/issues/2850">#2850</a> is specifically covered by
   * {@link #testAppendParentPathWhenParentReachesFileSystemRoot()}.
   */
  @Test
  void testBackupMovesExistingProjectPreservingStructureAndContent(@TempDir Path tempDir) {
    // arrange - an existing project with a nested settings file, located where a real project would be
    IdeTestContext context = new IdeTestContext();
    context.setIdeHome(tempDir);
    FileAccess fileAccess = context.getFileAccess();
    Path project = tempDir.resolve("projects").resolve("test-ideasy");
    fileAccess.mkdirs(project.resolve("settings"));
    fileAccess.writeFileContent("some content", project.resolve("settings/ide.properties"));

    // act
    Path backup = fileAccess.backup(project);

    // assert - the project was moved out of its original location and is available in the backup with structure and content
    assertThat(project).doesNotExist();
    assertThat(backup).exists();
    assertThat(backup.getFileName().toString()).isEqualTo("test-ideasy");
    assertThat(backup.resolve("settings/ide.properties")).exists();
    assertThat(backup.resolve("settings/ide.properties")).hasContent("some content");
    assertThat(context).logAtInfo().hasMessageContaining("Creating backup by moving");
  }

  /**
   * A backup of a non-existent path is a no-op that returns the given path unchanged.
   */
  @Test
  void testBackupOfNonExistentPathIsNoOp(@TempDir Path tempDir) {
    IdeTestContext context = new IdeTestContext();
    context.setIdeHome(tempDir);
    Path project = tempDir.resolve("does-not-exist");

    // act
    Path result = context.getFileAccess().backup(project);

    // assert
    assertThat(result).isEqualTo(project);
    assertThat(tempDir.resolve(IdeContext.FOLDER_BACKUPS)).doesNotExist();
  }

}
