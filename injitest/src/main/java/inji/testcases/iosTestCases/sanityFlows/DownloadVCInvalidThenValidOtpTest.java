package inji.testcases.iosTestCases.sanityFlows;

import inji.annotations.NeedsMockUIN;
import inji.constants.InjiWalletConstants;
import inji.constants.PlatformType;
import inji.pages.*;
import inji.testcases.BaseTest.IosBaseTest;
import inji.utils.CredentialRegistryUpdater;
import inji.utils.InjiWalletUtil;
import inji.utils.TestDataReader;
import org.testng.annotations.Test;

import static org.testng.Assert.assertTrue;

public class DownloadVCInvalidThenValidOtpTest extends IosBaseTest {
  @Test
  @NeedsMockUIN
  public void downloadVcInvalidOtpWaitThenValidOtp() {

    ChooseLanguagePage chooseLanguagePage = new ChooseLanguagePage(getDriver());

    WelcomePage welcomePage = chooseLanguagePage.clickOnSavePreference();

    AppUnlockMethodPage appUnlockMethodPage = welcomePage.clickOnSkipButton();

    SetPasscode setPasscode = appUnlockMethodPage.clickOnUsePasscode();

    ConfirmPasscode confirmPasscode =
      setPasscode.enterPasscode(TestDataReader.readData(InjiWalletConstants.PASSCODE), PlatformType.IOS);

    HomePage homePage =
      confirmPasscode.enterPasscodeInConfirmPasscodePage(
        TestDataReader.readData(InjiWalletConstants.PASSCODE), PlatformType.IOS);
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
    assertTrue(addNewCardPage.isIssuerSearchBarDisplayed(),
      "Verify if search bar is displayed");

    executeStep("Entering search text in search bar",
      addNewCardPage::searchAndSelectMockIssuer);
    addNewCardPage.hideKeyboardIos();

    ESignetLoginPage esignetLoginPage = executeStep("Download VC via eSignet",
      addNewCardPage::clickOnDownloadViaMockSdJwt);

    addNewCardPage.clickOnContinueButtonInSigninPopupIos();
    OtpVerificationPage otpVerification = esignetLoginPage.setEnterIdTextBox(getMockUIN());
    esignetLoginPage.clickOnDoneButton();

    esignetLoginPage.clickOnGetOtpButton();

    assertTrue(
      esignetLoginPage.isOtpHasSendMessageDisplayed(),
      "Verify if OTP message is displayed"
    );

    executeStep("Enter OTP for eSignet verification",
      () -> otpVerification.enterOtpForeSignet(TestDataReader.readData("invalidOtp"), PlatformType.IOS));


//// Enter invalid OTP
//    otpVerification.enterOtp(
//      TestDataReader.readData("invalidOtp"),
//      PlatformType.IOS
//    );

    esignetLoginPage.clickOnVerifyButtonIos();

    assertTrue(
      otpVerification.invalidOtpMessageDisplayed(),
      "Verify if invalid OTP message is displayed"
    );

// Wait until resend timer completes
    assertTrue(
      otpVerification.verifyResendButtonIsEnabled(),
      "Verify if resend button is enabled"
    );

// Resend OTP
    otpVerification.clickOnResendButton();

    otpVerification.enterOtp(
      TestDataReader.readData("otp"),
      PlatformType.IOS
    );

    esignetLoginPage.clickOnVerifyButtonIos();

// Complete VC download
    executeStep(
      "Complete VC download",
      addNewCardPage::clickOnDoneButton
    );

    assertTrue(
      homePage.isCredentialTypeValueDisplayed(),
      "Verify if credential type value is displayed"
    );
  }
}
