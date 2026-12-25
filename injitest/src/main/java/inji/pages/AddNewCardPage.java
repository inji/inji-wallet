package inji.pages;

import inji.utils.InjiWalletConfigManager;
import inji.utils.IosUtil;
import io.appium.java_client.AppiumDriver;
import io.appium.java_client.MobileBy;
import io.appium.java_client.pagefactory.AndroidFindBy;
import io.appium.java_client.pagefactory.iOSXCUITFindBy;
import org.openqa.selenium.WebElement;

public class AddNewCardPage extends BasePage {
    private static final int ISSUER_SEARCH_KEY_DELAY_MS = 100;

	private static final String mosipIssuer = InjiWalletConfigManager.getproperty("mosip_issuer");
	private static final String mosipIssuerCredentialType = InjiWalletConfigManager
			.getproperty("mosip_issuer_credentialType");
	private static final String mosipIssuerDescription = InjiWalletConfigManager
			.getproperty("mosip_issuer_description");
	private static final String stayProtectedIssuer = InjiWalletConfigManager.getproperty("stayProtected_issuer");
	private static final String stayProtectedIssuerCredentialType = InjiWalletConfigManager
			.getproperty("stayProtected_issuer_credentialType");
	private static final String landRegistryIssuer = InjiWalletConfigManager.getproperty("landregistry_issuer");
	private static final String landRegistryIssuerCredentialType = InjiWalletConfigManager
			.getproperty("landregistry_issuer_credentialType");
	private static final String landRegistryIssuerSdJwtCredentialType = InjiWalletConfigManager
			.getproperty("landregistry_issuer_sdjwtcredentialType");
	private static final String FarmerIssuer = InjiWalletConfigManager.getproperty("farmerId_issuer");
	private static final String FarmerIssuerSdJwtCredentialTypeWithFace = InjiWalletConfigManager
			.getproperty("farmerId_issuer_svgcredentialTypewithFace");
	private static final String FarmerIssuerSdJwtCredentialTypeWithoutFace = InjiWalletConfigManager
			.getproperty("farmerId_issuer_svgcredentialTypewithOutFace");
	private static final String mockIssuer = InjiWalletConfigManager.getproperty("mock_issuer");
	private static final String mockIssuerCredentialType = InjiWalletConfigManager
			.getproperty("mock_issuer_credentialType");
	private static final String mockIssuerSdJwtCredentialType = InjiWalletConfigManager
			.getproperty("mock_issuer_sdjwtcredentialType");
	private static final String mdlIssuer = InjiWalletConfigManager.getproperty("mdl_issuer");
	private static final String mdlIssuerCredentialType = InjiWalletConfigManager
			.getproperty("mdl_issuer_credentialType");
	private static final String landRegistryIssuerRuralCredentialType = InjiWalletConfigManager
			.getproperty("landregistry_issuer_ruralcredentialType");
  private static final String issuerSearchTextForMosip = InjiWalletConfigManager.getproperty("issuerSearchTextForMosip");
  private static final String issuerSearchTextForSunbird = InjiWalletConfigManager.getproperty("issuerSearchTextForSunbird");
  private static final String issuerSearchTextForMdl = InjiWalletConfigManager.getproperty("issuerSearchTextForMdl");
  private static final String issuerSearchTextForMock = InjiWalletConfigManager.getproperty("issuerSearchTextForMock");
  private static final String issuerSearchTextForFarmer = InjiWalletConfigManager.getproperty("issuerSearchTextForFarmer");
  private static final String issuerSearchTextForLand = InjiWalletConfigManager.getproperty("issuerSearchTextForLand");

	@AndroidFindBy(accessibility = "title")
	@iOSXCUITFindBy(accessibility = "title")
	private WebElement addNewCardHeader;

	@AndroidFindBy(accessibility = "goBack")
	@iOSXCUITFindBy(accessibility = "goBack")
	private WebElement backButton;

	@iOSXCUITFindBy(accessibility = "Continue")
	private WebElement continueButton;

	@iOSXCUITFindBy(accessibility = "Cancel")
	private WebElement cancelButton;

	@AndroidFindBy(accessibility = "issuersScreenDescription")
	@iOSXCUITFindBy(accessibility = "issuersScreenDescription")
	private WebElement addNewCardGuideMessage;

	@AndroidFindBy(accessibility = "issuerDescription-Mosip")
	@iOSXCUITFindBy(accessibility = "issuerDescription-Mosip")
	private WebElement issuerDescriptionMosip;

	@AndroidFindBy(className = "android.widget.EditText")
	@iOSXCUITFindBy(xpath = "//XCUIElementTypeTextField[@name=\"issuerSearchBar\"]")
	private WebElement issuerSearchBar;

	@AndroidFindBy(accessibility = "issuerHeading-StayProtected")
	@iOSXCUITFindBy(accessibility = "issuerHeading-StayProtected")
	private WebElement downloadViaSunbird;

	@AndroidFindBy(accessibility = "credentialTypeHeading-InsuranceCredential")
	@iOSXCUITFindBy(accessibility = "credentialTypeHeading-InsuranceCredential")
	private WebElement credentialTypeHeadingInsuranceCredential;

	@AndroidFindBy(accessibility = "credentialTypeItem-LifeInsuranceCredential")
	@iOSXCUITFindBy(accessibility = "credentialTypeItem-LifeInsuranceCredential")
	private WebElement credentialTypeHeadingLifeInsuranceCredential;

	@AndroidFindBy(accessibility = "credentialTypeHeading-LandStatementCredential_VCDM1.0")
	@iOSXCUITFindBy(accessibility = "credentialTypeHeading-LandStatementCredential_VCDM1.0")
	private WebElement credentialTypeHeadingLandStatementCredential;

	@AndroidFindBy(accessibility = "credentialTypeHeading-LandStatementCredential_VCDM2.0")
	@iOSXCUITFindBy(accessibility = "credentialTypeHeading-LandStatementCredential_VCDM2.0")
	private WebElement credentialTypeHeadingLandStatementCredential2;

	@AndroidFindBy(accessibility = "credentialTypeHeading-RegistrationReceiptCredential_VCDM2.0")
	@iOSXCUITFindBy(accessibility = "credentialTypeHeading-RegistrationReceiptCredential_VCDM2.0")
	private WebElement credentialTypeHeadingRegistrationReceiptCredential_VCDM2;

	@AndroidFindBy(accessibility = "credentialTypeHeading-RegistrationReceiptCredential_VCDM1.0")
	@iOSXCUITFindBy(accessibility = "credentialTypeHeading-RegistrationReceiptCredential_VCDM1.0")
	private WebElement credentialTypeHeadingRegistrationReceiptCredentialVCDM1;

	@AndroidFindBy(accessibility = "credentialTypeValue")
	@iOSXCUITFindBy(accessibility = "credentialTypeValue")
	private WebElement credentialTypeValue;

	@AndroidFindBy(accessibility = "copilot-next-action")
	@iOSXCUITFindBy(accessibility = "copilot-next-action")
	private WebElement DoneButton;

	@AndroidFindBy(accessibility = "issuerHeading-MockMdl")
	@iOSXCUITFindBy(accessibility = "issuerHeading-MockMdl")
	private WebElement downloadViaMockCertify;

	@AndroidFindBy(accessibility = "credentialTypeHeading-DrivingLicenseCredential")
	@iOSXCUITFindBy(accessibility = "credentialTypeHeading-DrivingLicenseCredential")
	private WebElement credentialTypeHeadingMockVerifiableCredentialMdoc;

	@AndroidFindBy(accessibility = "credentialTypeHeading-MockVerifiableCredential")
	@iOSXCUITFindBy(accessibility = "credentialTypeHeading-MockVerifiableCredential")
	private WebElement credentialTypeHeadingMockVerifiableCredential;

	@AndroidFindBy(accessibility = "issuerHeading-Mock")
	@iOSXCUITFindBy(accessibility = "issuerHeading-Mock")
	private WebElement downloadViaMock;

	@AndroidFindBy(xpath = "//*[contains(@text,'CONTINUE')]")
	@iOSXCUITFindBy(xpath = "//*[contains(@text,'CONTINUE')]")
	private WebElement continuePopupButton;

	@AndroidFindBy(xpath = "//android.widget.TextView[@text=\"Login with KBI\"]")
	@iOSXCUITFindBy(accessibility = "Login with KBI")
	private WebElement loginWithKbiButton;

	@AndroidFindBy(accessibility = "issuerHeading-Land")
	@iOSXCUITFindBy(accessibility = "issuerHeading-Land")
	private WebElement downloadViaLand;

  @AndroidFindBy(accessibility = "issuerHeading-credentalOfferButton")
  @iOSXCUITFindBy(accessibility = "issuerHeading-credentalOfferButton")
  private WebElement scanAndDownloadCardButton;

  @iOSXCUITFindBy(accessibility = "Return")
  private WebElement returnKeyboardButton;

	public AddNewCardPage(AppiumDriver driver) {
		super(driver);
	}

	private WebElement getDownloadViaUinElement() {
		String accessibilityId = InjiWalletConfigManager.getproperty("mosip_issuer");
		return driver.findElement(MobileBy.AccessibilityId(accessibilityId));
	}

	public String verifyLanguageForAddNewCardGuideMessage() {
		return getText(addNewCardGuideMessage, "Get text for guide message on Add New Card page");
	}

	public boolean isAddNewCardPageGuideMessageForEsignetDisplayed() {
		return isElementVisible(addNewCardGuideMessage, "Check if guide message for Esignet is visible");
	}

	public boolean isAddNewCardPageLoaded() {
		return isElementVisible(addNewCardHeader, "Verify if Add New Card header is visible");
	}

	public RetrieveIdPage clickOnDownloadViaUin() {
		scrollAndClickByAccessibilityId(mosipIssuer, "Click on 'Download via UIN'");
		scrollAndClickByAccessibilityId(mosipIssuerCredentialType, "Click on 'MOSIP Verifiable Credential' option");
		return new RetrieveIdPage(driver);
	}

	public void clickOnBack() {
		click(backButton, "Click on Back button");
	}

	public boolean isAddNewCardGuideMessageDisplayed() {
		return isElementVisible(addNewCardGuideMessage, "Verify guide message is visible on Add New Card page");
	}

	public boolean isDownloadViaUinDisplayed() {
		return isElementVisible(getDownloadViaUinElement(), "Verify 'Download via UIN' button is visible");
	}

	public boolean isDownloadViaUinDisplayedInHindi() {
		return isElementVisible(getDownloadViaUinElement(), "Verify 'Download via UIN' button is visible in Hindi");
	}

	public boolean isDownloadViaEsignetDisplayed() {
		return isElementVisible(getDownloadViaUinElement(), "Verify 'Download via Esignet' button is visible");
	}

	public boolean isDownloadViaEsignetOptionDisplayed() {
		return scrollAndCheckVisibilityByAccessibilityId(mosipIssuer,
				"Verify 'Download via Esignet' button is visible");
	}

	public boolean isDownloadViaEsignetDisplayedInHindi() {
		return isElementVisible(getDownloadViaUinElement(), "Verify 'Download via Esignet' button is visible in Hindi");
	}

	public boolean isDownloadViaEsignetDisplayedinFillpino() {
		return isElementVisible(getDownloadViaUinElement(),
				"Verify 'Download via Esignet' button is visible in Filipino");
	}

	public ESignetLoginPage clickOnDownloadViaEsignet() {
		scrollAndClickByAccessibilityId(mosipIssuer, "Click on 'Download via Esignet'");
		scrollAndClickByAccessibilityId(mosipIssuerCredentialType, "Click on 'MOSIP Verifiable Credential' option");
		return new ESignetLoginPage(driver);
	}

	public ESignetLoginPage clickOnDownloadViaLand() {
		click(downloadViaLand, "Clicking on download via Land registry");
		return new ESignetLoginPage(driver);
	}

	public void clickOnLandStatementCredential01() {
		click(credentialTypeHeadingLandStatementCredential, "Clicking on Land statement credential type");
	}

	public void clickOncredentialTypeHeadingLandStatementCredential2() {
		click(credentialTypeHeadingLandStatementCredential2, "Clicking on Land statement credential type");
	}

	public void clickOncredentialTypeHeadingRegistrationReceiptCredential_VCDM2() {
		click(credentialTypeHeadingRegistrationReceiptCredential_VCDM2, "Clicking on Land statement credential type");
	}

	public void clickOncredentialTypeHeadingRegistrationReceiptCredentialVCDM1() {
		click(credentialTypeHeadingRegistrationReceiptCredentialVCDM1, "Clicking on Land statement credential type");
	}

	public void clickOnMosipIssuer() {
		scrollAndClickByAccessibilityId(mosipIssuer, "Click on 'Download via Mosip'");
	}

	public void clickOnMdlIssuer() {
		scrollAndClickByAccessibilityId(mdlIssuer, "Click on 'Download via Mdl'");
	}

	public void clickOnMockIssuer() {
		scrollAndClickByAccessibilityId(mockIssuer, "Click on 'Download via Mock'");
	}

	public void clickOnLandRegistryIssuer() {
		scrollAndClickByAccessibilityId(landRegistryIssuer, "Click on 'Download via LandRegistry'");
	}

	public void clickOnStayProtectedIssuer() {
		scrollAndClickByAccessibilityId(stayProtectedIssuer, "Click on 'Download via Stayprotected'");
	}

	public void clickOnContinueButtonInSigninPopupIos() {
		click(continueButton, "Click on Continue button in iOS Sign-in popup");
	}

	public void clickOnCancelButtonInSigninPopupIos() {
		click(cancelButton, "Click on Cancel button in iOS Sign-in popup");
	}

	public void isBackButtonDisplayed() {
		isElementVisible(backButton, "Check if Back button is displayed");
	}

	public boolean isAddNewCardGuideMessageDisplayedInFillopin() {
		return isElementVisible(addNewCardGuideMessage, "Verify guide message is visible in Filipino");
	}

	public boolean isAddNewCardGuideMessageDisplayedInHindi() {
		return isElementVisible(addNewCardGuideMessage, "Verify guide message is visible in Hindi");
	}

	public boolean isIssuerDescriptionMosipDisplayed() {
		return isElementVisible(issuerDescriptionMosip, "Check if MOSIP issuer description is displayed");
	}

	public boolean isIssuerDescriptionEsignetDisplayed() {
		return scrollAndCheckVisibilityByAccessibilityId(mosipIssuerDescription,
				"Check if Esignet issuer description is displayed");
	}

	public boolean isIssuerSearchBarDisplayed() {
		return isElementVisible(issuerSearchBar, "Verify Issuer search bar is visible");
	}

	public boolean isIssuerSearchBarDisplayedInFilipino() {
		return isElementVisible(issuerSearchBar, "Verify Issuer search bar is visible in Filipino");
	}

	public boolean isIssuerSearchBarDisplayedInHindi() {
		return isElementVisible(issuerSearchBar, "Verify Issuer search bar is visible in Hindi");
	}

	private void slowTypeInIssuerSearchBar(String text, String stepDesc) {
        if (isElementVisible(issuerSearchBar)) {
            if ("iOS".equalsIgnoreCase(String.valueOf(
                    driver.getCapabilities().getCapability("platformName")))) {
                issuerSearchBar.clear();
                for (int offset = 0; offset < text.length();) {
                    int codePoint = text.codePointAt(offset);
                    issuerSearchBar.sendKeys(new String(Character.toChars(codePoint)));
                    sleep(ISSUER_SEARCH_KEY_DELAY_MS);
                    offset += Character.charCount(codePoint);
                }
            } else {
                issuerSearchBar.clear();
                issuerSearchBar.sendKeys(text);
            }
            if (driver instanceof io.appium.java_client.HidesKeyboard hidesKeyboard) {
                try {
                    hidesKeyboard.hideKeyboard();
                } catch (Exception e) {
                    logStep("Keyboard dismissal failed: " + e.getClass().getSimpleName(), issuerSearchBar);
                }
            }
            String actualText = issuerSearchBar.getAttribute("value");
            if (!text.equals(actualText)) {
                throw new IllegalStateException(
                        "Search field text mismatch. Expected '" + text + "' but found '" + actualText + "'");
            }
            logStep(stepDesc + " - Entered text: '" + actualText + "'", issuerSearchBar);
        } else {
            throw new RuntimeException("Element not visible: " + stepDesc);
        }
    }

	public void sendTextInIssuerSearchBar(String text) {
		slowTypeInIssuerSearchBar(text, "Enter text in Issuer search bar: " + text);
	}

	public boolean isDownloadViaSunbirdDisplayed() {
		return scrollAndCheckVisibilityByAccessibilityId(stayProtectedIssuer,
				"Verify 'Download via Sunbird' option is visible");
	}

	public SunbirdLoginPage clickOnDownloadViaSunbird() {
		scrollAndClickByAccessibilityId(stayProtectedIssuer, "Click on 'Download via Sunbird'");
		return new SunbirdLoginPage(driver);
	}

	public void clickOnCredentialTypeHeadingInsuranceCredential() {
		scrollAndClickByAccessibilityId(stayProtectedIssuerCredentialType, 10,
				"Click on Insurance Credential type heading");
	}

	public void clickOnDoneButton() {
		click(DoneButton, "Click on Done button");
		IosUtil.scrollToElement(driver, 100, 800, 100, 200);
	}

	public void clickOnContinueButton() {
		click(continuePopupButton, "Clicking on continue button");
	}

	public void clickOnLoginWithKbiButton() {
		click(loginWithKbiButton, "Clicking on login with KBI button");
	}

  public void clickOnScanAndDownloadCardButton() {
    click(scanAndDownloadCardButton, "Clicking on scan and download card button");
  }

	public MockCertifyLoginPage clickOnDownloadViaMockCertify() {
		scrollAndClickByAccessibilityId(mdlIssuer, "Click on 'Download via Mdl'");
		scrollAndClickByAccessibilityId(mdlIssuerCredentialType, "Click on 'Mdl Verifiable Credential' option");
		return new MockCertifyLoginPage(driver);
	}

	public void clickOnDownloadViaMock() {
		scrollAndClickByAccessibilityId(mockIssuer, "Click on 'Download via mock'");
		scrollAndClickByAccessibilityId(mockIssuerCredentialType, "Click on 'mock Verifiable Credential' option");
    new ESignetLoginPage(driver);
  }

	public ESignetLoginPage clickOnDownloadViaLandRegistry() {
		scrollAndClickByAccessibilityId(landRegistryIssuer, "Click on 'Download via Land'");
		scrollAndClickByAccessibilityId(landRegistryIssuerCredentialType,
				"Click on 'land Verifiable Credential' option");
		return new ESignetLoginPage(driver);
	}

	public ESignetLoginPage clickOnDownloadViaRuralLandRegistry() {
		scrollAndClickByAccessibilityId(landRegistryIssuer, "Click on 'Download via Land'");
		scrollAndClickByAccessibilityId(landRegistryIssuerRuralCredentialType,
				"Click on 'land Verifiable Credential' option");
		return new ESignetLoginPage(driver);
	}

	public ESignetLoginPage clickOnDownloadViaLandSdJwt() {
		scrollAndClickByAccessibilityId(landRegistryIssuer, "Click on 'Download via Land sd jwt'");
		scrollAndClickByAccessibilityId(landRegistryIssuerSdJwtCredentialType, "Click on 'Land Sd Jwt' option");
		return new ESignetLoginPage(driver);
	}

	public ESignetLoginPage clickOnDownloadViaMockSdJwt() {
		scrollAndClickByAccessibilityId(mockIssuer, "Click on 'Download via Mock sd jwt'");
		scrollAndClickByAccessibilityId(mockIssuerSdJwtCredentialType, "Click on 'Mock Sd Jwt' option");
		return new ESignetLoginPage(driver);
	}

	public ESignetLoginPage clickOnDownloadViaLandSVGWithFace() {
		scrollAndClickByAccessibilityId(FarmerIssuer, "Click on 'Download via Farmer SVG'");
		scrollAndClickByAccessibilityId(FarmerIssuerSdJwtCredentialTypeWithFace,
				"Click on 'Farmer Id with Face' option");
		return new ESignetLoginPage(driver);
	}

	public ESignetLoginPage clickOnDownloadViaLandSVGWithOutFace() {
		scrollAndClickByAccessibilityId(FarmerIssuer, "Click on 'Download via Farmer SVG without face'");
		scrollAndClickByAccessibilityId(FarmerIssuerSdJwtCredentialTypeWithoutFace,
				"Click on 'Farmer Id without Face' option");
		return new ESignetLoginPage(driver);
	}

	public String getTextMosipCredentialText() {
		return scrollToElementByAccessibilityIdGetText(mosipIssuerCredentialType,
				"Gettext from the mosip credential type");
	}

	public String getTextSunbirdCredentialText() {
		return scrollToElementByAccessibilityIdGetText(stayProtectedIssuerCredentialType,
				"Gettext from the sunbird credential type");
	}

	public void searchAndSelectMosipIssuer() {
		slowTypeInIssuerSearchBar(issuerSearchTextForMosip, "Enter text in Issuer search bar for MOSIP");
	}

	public void searchAndSelectSunbirdIssuer() {
		slowTypeInIssuerSearchBar(issuerSearchTextForSunbird, "Enter text in Issuer search bar for Sunbird");
	}

	public void searchAndSelectMdlIssuer() {
		slowTypeInIssuerSearchBar(issuerSearchTextForMdl, "Enter text in Issuer search bar for MDL");
	}

	public void searchAndSelectMockIssuer() {
		slowTypeInIssuerSearchBar(issuerSearchTextForMock, "Enter text in Issuer search bar for Mock");
	}

	public void searchAndSelectFarmerIssuer() {
		slowTypeInIssuerSearchBar(issuerSearchTextForFarmer, "Enter text in Issuer search bar for Farmer");
	}

	public void searchAndSelectLandRegistryIssuer() {
		slowTypeInIssuerSearchBar(issuerSearchTextForLand, "Enter text in Issuer search bar for Land Registry");
	}

  public void hideKeyboardIos() {
    click(returnKeyboardButton,"Click on return button to hide the keyboard");
  }
}
