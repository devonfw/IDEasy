package com.devonfw.tools.ide.url.report;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.url.model.report.UrlFinalReport;
import com.devonfw.tools.ide.url.model.report.UrlUpdaterReport;
import com.devonfw.tools.ide.url.updater.AbstractUrlUpdaterTest;
import com.devonfw.tools.ide.url.updater.UrlUpdaterMock;

/**
 * Test of {@link UrlUpdaterReport} and {@link UrlFinalReport}.
 */
class UrlUpdaterReportTest extends AbstractUrlUpdaterTest {

  /**
   * Test report on the first (initial) run when all URLs are successful
   */
  @Test
  void testReportOnInitialRunWithAllUrlsSuccessful() {

    // arrange
    stubSuccessfulUrlRequest();
    // 3 versions x 4 urls --> 3 additions and 12 verifications
    UrlUpdaterReport expectedReport = createReport(3, 0, 12, 0);
    UrlFinalReport urlFinalReport = new UrlFinalReport();

    UrlUpdaterMock updater = new UrlUpdaterMock(getWmRuntimeInfo());
    updater.setUrlFinalReport(urlFinalReport);

    // act
    update(updater);

    // assert
    assertThat(urlFinalReport.getUrlUpdaterReports()).contains(expectedReport);
  }

  /**
   * Test report on the first (initial) run when all URLs are failing
   */
  @Test
  void testReportOnInitialRunWithAllUrlsFailing() {

    // arrange
    stubFailedUrlRequest();
    UrlUpdaterReport expectedReport = createReport(3, 0, 0, 12);
    UrlFinalReport urlFinalReport = new UrlFinalReport();
    UrlUpdaterMock updater = new UrlUpdaterMock(getWmRuntimeInfo());
    updater.setUrlFinalReport(urlFinalReport);

    // act
    update(updater);

    // assert
    assertThat(urlFinalReport.getUrlUpdaterReports()).contains(expectedReport);
  }

  /**
   * Test report on first (initial) run when urls for mac_x64 and mac_arm64 are failing
   */
  @Test
  void testReportOnInitialRunWithFailedUrlsForMac() {

    // arrange
    stubSuccessfulUrlRequest();
    stubFailedUrlRequest("/os/mac.*");
    UrlUpdaterMock updater = new UrlUpdaterMock(getWmRuntimeInfo());
    update(updater); // init successful update
    UrlUpdaterReport expectedReport = createReport(3, 0, 0, 6);
    UrlFinalReport urlFinalReport = new UrlFinalReport();
    updater.setUrlFinalReport(urlFinalReport);

    // act
    update(updater);

    // assert
    assertThat(urlFinalReport.getUrlUpdaterReports()).contains(expectedReport);
  }

  /**
   * Test report on second run with existing versions already verified within the timeframe
   */
  @Test
  void testReportOnSecondRunWithExistVersionsAlreadyVerifiedInTime() {

    // arrange
    stubSuccessfulUrlRequest();
    UrlUpdaterMock updater = new UrlUpdaterMock(getWmRuntimeInfo());
    update(updater); // init successful update
    UrlUpdaterReport expectedReport = createReport(0, 0, 0, 0);
    UrlFinalReport urlFinalReport = new UrlFinalReport();
    updater.setUrlFinalReport(urlFinalReport);

    // act
    update(updater);

    // assert
    assertThat(urlFinalReport.getUrlUpdaterReports()).contains(expectedReport);
  }

  /**
   * Test report on second run when an url is removed from one version
   */
  @Test
  void testReportOnSecondRunAfterOneVersionIsRemoved() throws IOException {

    // arrange
    stubSuccessfulUrlRequest();
    UrlUpdaterMock updater = new UrlUpdaterMock(getWmRuntimeInfo());
    update(updater); // init successful update
    UrlUpdaterReport expectedReport = createReport(1, 0, 1, 0);
    Path urlPath = getUrlRepository().getPath().resolve("mocked").resolve("mocked").resolve("1.0");
    Files.deleteIfExists(urlPath.resolve("windows_x64.urls"));
    Files.deleteIfExists(urlPath.resolve("windows_x64.urls.sha256"));

    UrlFinalReport urlFinalReport = new UrlFinalReport();
    updater.setUrlFinalReport(urlFinalReport);

    // act
    resetUrlRepository();
    update(updater);

    // assert
    assertThat(urlFinalReport.getUrlUpdaterReports()).contains(expectedReport);
  }

  /**
   * Test report total additions and verifications operations
   */
  @Test
  void testReportTotalAdditionsAndVerificationsOperations() {

    // arrange
    int addVersionSuccess = 5;
    int addVersionFailure = 0;
    int addVerificationSuccess = 10;
    int addVerificationFailure = 10;
    UrlUpdaterReport report = createReport(addVersionSuccess, addVersionFailure, addVerificationSuccess, addVerificationFailure);

    // assert
    assertThat(report.getTotalAdditions()).isEqualTo(report.getAddVersionSuccess() + report.getAddVersionFailure());
    assertThat(report.getTotalVerificitations()).isEqualTo(report.getVerificationSuccess() + report.getVerificationFailure());
  }

  /**
   * Test report increment operations for additions and verifications
   */
  @Test
  void testReportIncrementOperations() {

    // arrange
    int addVersionSuccess = 5;
    int addVersionFailure = 0;
    int addVerificationSuccess = 10;
    int addVerificationFailure = 10;
    UrlUpdaterReport report = createReport(addVersionSuccess, addVersionFailure, addVerificationSuccess, addVerificationFailure);

    // act
    report.incrementAddVersionSuccess();
    report.incrementAddVersionFailure();
    report.incrementVerificationSuccess();
    report.incrementVerificationFailure();

    // assert
    assertThat(report.getAddVersionSuccess()).isEqualTo(addVersionSuccess + 1);
    assertThat(report.getAddVersionFailure()).isEqualTo(addVersionFailure + 1);
    assertThat(report.getVerificationSuccess()).isEqualTo(addVerificationSuccess + 1);
    assertThat(report.getVerificationFailure()).isEqualTo(addVerificationFailure + 1);
  }

  /**
   * Test report error rate operations for additions and verifications
   */
  @Test
  void testReportErrorRateOperations() {

    // arrange
    int addVersionSuccess = 20;
    int addVersionFailureNull = 0;
    int addVerificationSuccessNull = 0;
    int addVerificationFailure = 10;
    int addVersionFailureIncremented = 5; // for testing without null
    int addVerificationSuccessIncremented = 10; // for testing without null
    UrlUpdaterReport reportWithNull = createReport(addVersionSuccess, addVersionFailureNull, addVerificationSuccessNull, addVerificationFailure);
    UrlUpdaterReport reportWithoutNull = createReport(addVersionSuccess, addVersionFailureIncremented, addVerificationSuccessIncremented,
        addVerificationFailure);

    // act
    double errorRateWithNullAdd = reportWithNull.getErrorRateAdditions();
    double errorRateWithNullVer = reportWithNull.getErrorRateVerificiations();
    double errorRateWithoutNullAdd = reportWithoutNull.getErrorRateAdditions();
    double errorRateWithoutNullVer = reportWithoutNull.getErrorRateVerificiations();

    // assert (failures / total) * 100
    assertThat(errorRateWithNullAdd).isEqualTo(0.00);
    assertThat(errorRateWithNullVer).isEqualTo(0.00);
    assertThat(errorRateWithoutNullAdd).isEqualTo(20.0);
    assertThat(errorRateWithoutNullVer).isEqualTo(50.0);
  }

  /**
   * Test that the Markdown report is sorted by the highest error rate
   */
  @Test
  void testMarkdownReportIsSortedByVerificationErrorRate() {

    // assign
    UrlFinalReport finalReport = new UrlFinalReport();
    finalReport.addUrlUpdaterReport(new UrlUpdaterReport("additionLeader", "edition", 0, 8, 18, 2));
    finalReport.addUrlUpdaterReport(new UrlUpdaterReport("verificationLeader", "edition", 9, 1, 7, 3));

    // act
    String markdown = finalReport.toMarkdown();

    // assert
    assertThat(markdown).contains("| verificationLeader/edition | 9/1 | 10.00% | 7/3 | 30.00% |");
    assertThat(markdown).contains("| additionLeader/edition | 0/8 | 0.00% | 18/2 | 10.00% |");
    assertThat(markdown.indexOf("| verificationLeader/edition |"))
        .isLessThan(markdown.indexOf("| additionLeader/edition |"));
  }

  // some utils
  private void stubSuccessfulUrlRequest() {

    stubFor(any(urlMatching("/os.*")).willReturn(aResponse().withStatus(200).withBody("aBody")));
  }

  private void stubFailedUrlRequest(String urlPattern) {

    stubFor(any(urlMatching(urlPattern)).willReturn(aResponse().withStatus(400).withBody("aBody")));
  }

  private void stubFailedUrlRequest() {

    stubFor(any(urlMatching("/os.*")).willReturn(aResponse().withStatus(400).withBody("aBody")));
  }

  private UrlUpdaterReport createReport(int addSucc, int addFail, int verSucc, int verFail) {

    return new UrlUpdaterReport("mocked", "mocked", addSucc, addFail, verSucc, verFail);
  }

}
