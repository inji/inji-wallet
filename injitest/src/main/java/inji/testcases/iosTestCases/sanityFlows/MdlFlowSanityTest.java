package inji.testcases.iosTestCases.sanityFlows;

import inji.annotations.NeedsMdlUIN;
import inji.constants.InjiWalletConstants;
import inji.constants.PlatformType;
import inji.pages.*;
import inji.testcases.BaseTest.IosBaseTest;
import inji.utils.CredentialRegistryUpdater;
import inji.utils.InjiWalletUtil;
import inji.utils.TestDataReader;
import org.testng.annotations.Test;

import static org.testng.Assert.assertTrue;

public class MdlFlowSanityTest extends IosBaseTest {
  @Test
  @NeedsMdlUIN
  public void downloadMdlVCAndDeleteSmoke(){
    ChooseLanguagePage chooseLanguagePage = new ChooseLanguagePage(getDriver());

    WelcomePage welcomePage = chooseLanguagePage.clickOnSavePreference();

    AppUnlockMethodPage appUnlockMethodPage = welcomePage.clickOnSkipButton();

    SetPasscode setPasscode = appUnlockMethodPage.clickOnUsePasscode();

    ConfirmPasscode confirmPasscode = setPasscode.enterPasscode(TestDataReader.readData(InjiWalletConstants.PASSCODE),
      PlatformType.IOS);

    HomePage homePage = confirmPasscode.enterPasscodeInConfirmPasscodePage(TestDataReader.readData(InjiWalletConstants.PASSCODE),
      PlatformType.IOS);

    homePage.clickOnNextButtonForInjiTour();

    //Updating Credential Registry if enabled in config file
    CredentialRegistryUpdater.updateCredentialRegistryIfEnabled(homePage);

    // Navigate back
    homePage.clickOnHomeButton();

    // Home page
    HomePage refreshedHomePage = new HomePage(getDriver());

    AddNewCardPage addNewCardPage = refreshedHomePage.downloadCard();

    assertTrue(addNewCardPage.isIssuerDescriptionEsignetDisplayed(),
      "Verify if issuer description  esignet displayed");
    assertTrue(addNewCardPage.isIssuerSearchBarDisplayed(),"Verify if search bar is displayed");

    executeStep("Entering search text in search bar",
      addNewCardPage::searchAndSelectMdlIssuer);
    addNewCardPage.hideKeyboardIos();

    MockCertifyLoginPage mockCertifyLoginPage = executeStep("Download VC via eSignet",
      addNewCardPage::clickOnDownloadViaMockCertify);

    addNewCardPage.clickOnContinueButtonInSigninPopupIos();
    OtpVerificationPage otpVerification = mockCertifyLoginPage.setEnterIdTextBox(getMdlUIN());
    mockCertifyLoginPage.ClickOnDoneButton();
    mockCertifyLoginPage.clickOnGetOtpButton();

    otpVerification.enterOtpForeSignet(InjiWalletUtil.getOtpForMock(), PlatformType.IOS);
    mockCertifyLoginPage.ClickOnDoneButton();
    mockCertifyLoginPage.clickOnVerifyButtonIos();

    addNewCardPage.clickOnDoneButton();
    assertTrue(homePage.isCredentialTypeValueDisplayed(), "Verify if credential type value is displayed");

    //delete
    DetailedVcViewPage detailedVcViewPage = homePage.openDetailedVcView();
    assertTrue(detailedVcViewPage.isDetailedVcViewPageLoaded(), "Verify if detailed Vc view page is displayed");

    detailedVcViewPage.clickOnMoreOptionsInDetails();

    MoreOptionsPage moreOptionsPage = new MoreOptionsPage(getDriver());
    moreOptionsPage.clickOnRemoveFromWallet();

    PleaseConfirmPopupPage pleaseConfirmPopupPage = new PleaseConfirmPopupPage(getDriver());
    pleaseConfirmPopupPage.clickOnConfirmButton();

    HistoryPage historyPage = homePage.clickOnHistoryButton();
    assertTrue(historyPage.verifyHistory(PlatformType.IOS),"Verification of Mdl Download");
    assertTrue(historyPage.verifyMockMdlDeleteHistory(PlatformType.IOS));
  }
}
