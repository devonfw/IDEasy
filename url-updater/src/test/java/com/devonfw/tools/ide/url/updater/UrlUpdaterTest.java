package com.devonfw.tools.ide.url.updater;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.os.OperatingSystem;
import com.devonfw.tools.ide.os.SystemArchitecture;
import com.devonfw.tools.ide.url.model.file.UrlChecksum;
import com.devonfw.tools.ide.url.model.file.UrlDownloadFile;
import com.devonfw.tools.ide.url.model.folder.UrlEdition;
import com.devonfw.tools.ide.url.model.folder.UrlTool;
import com.devonfw.tools.ide.url.model.folder.UrlVersion;
import com.devonfw.tools.ide.url.updater.status.StatusJson;
import com.devonfw.tools.ide.url.updater.status.UrlStatus;
import com.devonfw.tools.ide.url.updater.status.UrlStatusFile;
import com.devonfw.tools.ide.url.updater.status.UrlStatusState;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;

/**
 * Test of {@link UrlUpdater}.
 */
@WireMockTest
class UrlUpdaterTest extends AbstractUrlUpdaterTest {

  private final static String TEST_DATA_ROOT = "src/test/resources/integrationtest/UrlUpdaterTest";

  /**
   * Tests if the {@link UrlUpdater} can automatically add a missing OS (in this case the linux_x64)
   */
  @Test
  void testUrlUpdaterMissingOsGetsAddedAutomatically() throws IOException {

    stubFor(any(urlMatching("/os/.*")).willReturn(aResponse().withStatus(200).withBody("aBody")));

    UrlUpdaterMock updater = new UrlUpdaterMock(getWmRuntimeInfo());

    // when
    update(updater);

    Path versionsPath = getTempDir().resolve("mocked").resolve("mocked").resolve("1.0");

    // then
    assertThat(versionsPath.resolve("status.json")).exists();
    assertThat(versionsPath.resolve("linux_x64.urls")).exists();
    assertThat(versionsPath.resolve("linux_x64.urls.sha256")).exists();
    assertThat(versionsPath.resolve("mac_arm64.urls")).exists();
    assertThat(versionsPath.resolve("mac_arm64.urls.sha256")).exists();
    assertThat(versionsPath.resolve("mac_x64.urls")).exists();
    assertThat(versionsPath.resolve("mac_x64.urls.sha256")).exists();
    assertThat(versionsPath.resolve("windows_x64.urls")).exists();
    assertThat(versionsPath.resolve("windows_x64.urls.sha256")).exists();

    Files.deleteIfExists(versionsPath.resolve("linux_x64.urls"));
    Files.deleteIfExists(versionsPath.resolve("linux_x64.urls.sha256"));

    // re-initialize UrlRepository
    resetUrlRepository();
    update(updater);

    assertThat(versionsPath.resolve("linux_x64.urls")).exists();
    assertThat(versionsPath.resolve("linux_x64.urls.sha256")).exists();

  }

  @Test
  void testUrlUpdaterIsNotUpdatingWhenStatusManualIsTrue() {

    // arrange
    stubFor(any(urlMatching("/os/.*")).willReturn(aResponse().withStatus(200).withBody("aBody")));

    UrlUpdaterMockSingle updater = new UrlUpdaterMockSingle(getWmRuntimeInfo());

    // act
    update(updater);
    Path versionsPath = Path.of(TEST_DATA_ROOT).resolve("mocked").resolve("mocked").resolve("1.0");

    // assert
    assertThat(versionsPath.resolve("windows_x64.urls")).doesNotExist();
    assertThat(versionsPath.resolve("windows_x64.urls.sha256")).doesNotExist();

  }

  /**
   * Tests if the timestamps of the status.json get updated properly if a first error is detected.
   * <p>
   * See: <a href="https://github.com/devonfw/ide/issues/1343">#1343</a> for reference.
   */
  @Test
  void testStatusJsonUpdateOnFirstError() {

    // arrange
    String toolName = "mocked";
    String editionName = "mocked";
    String versionName = "1.0";
    String url = getWmRuntimeInfo().getHttpBaseUrl() + "/os/windows_x64_url.tgz";
    Instant now = Instant.now();
    Instant lastMonth = now.minus(31, ChronoUnit.DAYS);
    UrlTool urlTool = getUrlRepository().getOrCreateChild(toolName);
    UrlEdition urlEdition = urlTool.getOrCreateChild(editionName);
    UrlVersion urlVersion = urlEdition.getOrCreateChild(versionName);
    // we create the structure of our tool version and URL to simulate it was valid last moth
    Path statusPath = urlVersion.getPath().resolve(UrlStatusFile.STATUS_JSON);
    UrlStatusFile statusFile = new UrlStatusFile(statusPath);
    UrlStatus status = statusFile.getStatusJson().getOrCreateUrlStatus(url);
    UrlStatusState successState = new UrlStatusState(lastMonth); // ensure that we trigger a recheck of the URL
    status.setSuccess(successState);
    statusFile.markModified();
    UrlDownloadFile urlDownloadFile = urlVersion.getOrCreateUrls(OperatingSystem.WINDOWS, SystemArchitecture.X64);
    urlDownloadFile.addUrl(url);
    UrlChecksum urlChecksum = urlVersion.getOrCreateChecksum(urlDownloadFile.getName());
    urlChecksum.setChecksum("1234567890");
    urlVersion.save();
    statusFile.save();
    UrlUpdaterMockSingle updater = new UrlUpdaterMockSingle(getWmRuntimeInfo());
    // now we want to simulate that the url got broken (404) and the updater is properly handling this
    stubFor(any(urlMatching("/os/.*")).willReturn(aResponse().withStatus(404)));

    // act
    update(updater);

    // assert
    StatusJson statusJson = retrieveStatusJson(getUrlRepository(), toolName, editionName, versionName);
    status = statusJson.getStatus(url);
    successState = status.getSuccess();
    assertThat(successState).isNotNull();
    assertThat(successState.getTimestamp()).isEqualTo(lastMonth);
    UrlStatusState errorState = status.getError();
    assertThat(errorState).isNotNull();
    assertThat(errorState.getCode()).isEqualTo(404);
    assertThat(Duration.between(errorState.getTimestamp(), now)).isLessThan(Duration.ofSeconds(5));
  }

  /**
   * Tests if the timestamps of the status.json get updated properly on success after an error.
   * <p>
   * See: <a href="https://github.com/devonfw/ide/issues/1343">#1343</a> for reference.
   */
  @Test
  void testSuccessStateUpdatedAfterError() {

    // arrange
    String toolName = "mocked";
    String editionName = "mocked";
    String versionName = "1.0";
    String url = getWmRuntimeInfo().getHttpBaseUrl() + "/os/windows_x64_url.tgz";
    Instant now = Instant.now();
    Instant lastMonth = now.minus(31, ChronoUnit.DAYS);
    Instant lastSuccess = lastMonth.minus(1, ChronoUnit.DAYS);
    UrlTool urlTool = getUrlRepository().getOrCreateChild(toolName);
    UrlEdition urlEdition = urlTool.getOrCreateChild(editionName);
    UrlVersion urlVersion = urlEdition.getOrCreateChild(versionName);
    // we create the structure of our tool version and URL to simulate it was valid last moth
    Path statusPath = urlVersion.getPath().resolve(UrlStatusFile.STATUS_JSON);
    UrlStatusFile statusFile = new UrlStatusFile(statusPath);
    UrlStatus status = statusFile.getStatusJson().getOrCreateUrlStatus(url);
    UrlStatusState successState = new UrlStatusState(lastSuccess);
    status.setSuccess(successState);
    UrlStatusState errorState = new UrlStatusState(lastMonth);
    errorState.setCode(404);
    status.setError(errorState);
    statusFile.markModified();
    UrlDownloadFile urlDownloadFile = urlVersion.getOrCreateUrls(OperatingSystem.WINDOWS, SystemArchitecture.X64);
    urlDownloadFile.addUrl(url);
    UrlChecksum urlChecksum = urlVersion.getOrCreateChecksum(urlDownloadFile.getName());
    urlChecksum.setChecksum("1234567890");
    urlVersion.save();
    statusFile.save();
    UrlUpdaterMockSingle updater = new UrlUpdaterMockSingle(getWmRuntimeInfo());
    // now we want to simulate that the broken url is working again
    stubFor(any(urlMatching("/os/.*")).willReturn(aResponse().withStatus(200).withHeader("Content-Type", "text/plain")));

    // act
    update(updater);

    // assert
    status = retrieveStatusJson(getUrlRepository(), toolName, editionName, versionName).getStatus(url);
    successState = status.getSuccess();
    assertThat(successState).isNotNull();
    assertThat(Duration.between(successState.getTimestamp(), now)).isLessThan(Duration.ofSeconds(5));
    errorState = status.getError();
    assertThat(errorState).isNotNull();
    assertThat(errorState.getCode()).isEqualTo(404);
    assertThat(errorState.getTimestamp()).isEqualTo(lastMonth);
  }

  /**
   * Tests if the tool version gets entirely removed if all versions are broken for a long time.
   */
  @Test
  void testVersionRemovedIfErrorPersists() {

    // arrange
    String toolName = "mocked";
    String editionName = "mocked";
    String versionName = "1.0";
    String url = getWmRuntimeInfo().getHttpBaseUrl() + "/os/windows_x64_url.tgz";
    Instant now = Instant.now();
    Instant lastMonth = now.minus(31, ChronoUnit.DAYS);
    Instant lastSuccess = lastMonth.minus(1, ChronoUnit.DAYS);
    UrlTool urlTool = getUrlRepository().getOrCreateChild(toolName);
    UrlEdition urlEdition = urlTool.getOrCreateChild(editionName);
    UrlVersion urlVersion = urlEdition.getOrCreateChild(versionName);
    // we create the structure of our tool version and URL to simulate it was valid last moth
    Path statusPath = urlVersion.getPath().resolve(UrlStatusFile.STATUS_JSON);
    UrlStatusFile statusFile = new UrlStatusFile(statusPath);
    UrlStatus status = statusFile.getStatusJson().getOrCreateUrlStatus(url);
    UrlStatusState successState = new UrlStatusState(lastSuccess);
    status.setSuccess(successState);
    UrlStatusState errorState = new UrlStatusState(lastMonth);
    errorState.setCode(404);
    status.setError(errorState);
    statusFile.markModified();
    UrlDownloadFile urlDownloadFile = urlVersion.getOrCreateUrls(OperatingSystem.WINDOWS, SystemArchitecture.X64);
    urlDownloadFile.addUrl(url);
    UrlChecksum urlChecksum = urlVersion.getOrCreateChecksum(urlDownloadFile.getName());
    urlChecksum.setChecksum("1234567890");
    urlVersion.save();
    statusFile.save();
    UrlUpdaterMockSingle updater = new UrlUpdaterMockSingle(getWmRuntimeInfo());
    // now we want to simulate that the url got broken (404) and the updater is properly handling this
    stubFor(any(urlMatching("/os/.*")).willReturn(aResponse().withStatus(404)));

    // act
    update(updater);

    // assert
    assertThat(urlVersion.getPath()).doesNotExist();
  }

  /**
   * Tests that an old success timestamp does not make a recently broken URL get removed.
   */
  @Test
  void testVersionKeptIfErrorIsRecent() {

    // arrange
    String toolName = "mocked";
    String editionName = "mocked";
    String versionName = "1.0";
    String url = getWmRuntimeInfo().getHttpBaseUrl() + "/os/windows_x64_url.tgz";
    Instant now = Instant.now();
    Instant lastSuccess = now.minus(100, ChronoUnit.DAYS);
    Instant recentError = now.minus(1, ChronoUnit.DAYS);
    UrlTool urlTool = getUrlRepository().getOrCreateChild(toolName);
    UrlEdition urlEdition = urlTool.getOrCreateChild(editionName);
    UrlVersion urlVersion = urlEdition.getOrCreateChild(versionName);
    UrlStatusFile statusFile = new UrlStatusFile(urlVersion.getPath().resolve(UrlStatusFile.STATUS_JSON));
    UrlStatus status = statusFile.getStatusJson().getOrCreateUrlStatus(url);
    status.setSuccess(new UrlStatusState(lastSuccess));
    UrlStatusState errorState = new UrlStatusState(recentError);
    errorState.setCode(404);
    status.setError(errorState);
    statusFile.markModified();
    UrlDownloadFile urlDownloadFile = urlVersion.getOrCreateUrls(OperatingSystem.WINDOWS, SystemArchitecture.X64);
    urlDownloadFile.addUrl(url);
    UrlChecksum urlChecksum = urlVersion.getOrCreateChecksum(urlDownloadFile.getName());
    urlChecksum.setChecksum("1234567890");
    urlVersion.save();
    statusFile.save();
    UrlUpdaterMockSingle updater = new UrlUpdaterMockSingle(getWmRuntimeInfo());
    stubFor(any(urlMatching("/os/.*")).willReturn(aResponse().withStatus(404)));

    // act
    update(updater);

    // assert
    assertThat(urlVersion.getPath()).exists();
    StatusJson statusJson = retrieveStatusJson(getUrlRepository(), toolName, editionName, versionName);
    assertThat(statusJson.getStatus(url).getError().getTimestamp()).isEqualTo(recentError);
  }

  /**
   * Tests that a previous error timestamp is refreshed when the URL recovered and fails again.
   */
  @Test
  void testVersionKeptIfErrorOccursAfterRecovery() {

    // arrange
    String toolName = "mocked";
    String editionName = "mocked";
    String versionName = "1.0";
    String url = getWmRuntimeInfo().getHttpBaseUrl() + "/os/windows_x64_url.tgz";
    Instant now = Instant.now();
    Instant lastSuccess = now.minus(31, ChronoUnit.DAYS);
    Instant previousError = now.minus(100, ChronoUnit.DAYS);
    UrlTool urlTool = getUrlRepository().getOrCreateChild(toolName);
    UrlEdition urlEdition = urlTool.getOrCreateChild(editionName);
    UrlVersion urlVersion = urlEdition.getOrCreateChild(versionName);
    UrlStatusFile statusFile = new UrlStatusFile(urlVersion.getPath().resolve(UrlStatusFile.STATUS_JSON));
    UrlStatus status = statusFile.getStatusJson().getOrCreateUrlStatus(url);
    status.setSuccess(new UrlStatusState(lastSuccess));
    UrlStatusState errorState = new UrlStatusState(previousError);
    errorState.setCode(404);
    status.setError(errorState);
    statusFile.markModified();
    UrlDownloadFile urlDownloadFile = urlVersion.getOrCreateUrls(OperatingSystem.WINDOWS, SystemArchitecture.X64);
    urlDownloadFile.addUrl(url);
    UrlChecksum urlChecksum = urlVersion.getOrCreateChecksum(urlDownloadFile.getName());
    urlChecksum.setChecksum("1234567890");
    urlVersion.save();
    statusFile.save();
    UrlUpdaterMockSingle updater = new UrlUpdaterMockSingle(getWmRuntimeInfo());
    stubFor(any(urlMatching("/os/.*")).willReturn(aResponse().withStatus(404)));

    // act
    update(updater);

    // assert
    assertThat(urlVersion.getPath()).exists();
    StatusJson statusJson = retrieveStatusJson(getUrlRepository(), toolName, editionName, versionName);
    UrlStatusState refreshedError = statusJson.getStatus(url).getError();
    assertThat(refreshedError.getCode()).isEqualTo(404);
    assertThat(refreshedError.getTimestamp()).isAfter(previousError);
  }

  /**
   * Tests if the {@link UrlUpdater} will fail resolving a server with a Content-Type:text header response.
   * <p>
   * See: <a href="https://github.com/devonfw/ide/issues/1343">#1343</a> for reference.
   */
  @Test
  void testUrlUpdaterWithTextContentTypeWillNotCreateStatusJson() {

    // given
    stubFor(any(urlMatching("/os/.*")).willReturn(aResponse().withStatus(200).withHeader("Content-Type", "text/plain").withBody("aBody")));

    UrlUpdaterMockSingle updater = new UrlUpdaterMockSingle(getWmRuntimeInfo());

    // when
    update(updater);

    Path versionsPath = getTempDir().resolve("mocked").resolve("mocked").resolve("1.0");

    // then
    assertThat(versionsPath.resolve("status.json")).doesNotExist();

  }

  /**
   * Tests if the {@link UrlUpdater} will handle the literally latest version of a tool correctly.
   */
  @Test
  void testUrlUpdaterWithOnlyLatestVersion() {
    //given
    stubFor(any(urlMatching("/os/.*")).willReturn(aResponse().withStatus(200).withBody("aBody")));
    UrlUpdaterMockSingle updater = new UrlUpdaterMockSingle(getWmRuntimeInfo());
    updater.setVersion("latest");

    // when
    update(updater);

    // then
    Path versionsPath = getTempDir().resolve("mocked").resolve("mocked").resolve("latest");
    assertThat(versionsPath.resolve("status.json")).exists();
  }

}
