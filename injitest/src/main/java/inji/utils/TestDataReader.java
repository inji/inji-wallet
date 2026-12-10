package inji.utils;

public class TestDataReader {
    public static String readData(String key) {
        return getValueForKey(key);
    }

    //ToDo - Need to remove this once path issue is fixed on device farm
    private static String getValueForKey(String key) {
        switch (key) {
            case "passcode":
                return "111111";
            case "otp":
                return "111111";
            case "invalidOtp":
                return "666666";
            case "invalidpasscode":
                return "123456";
            case "invaliduin":
                return "1234567891";
            case "policyNameSunbird":
                return "Start Insurance Gold Premium";
            case "idTypeSunbird":
                return "Health Insurance";
            case "phoneNumberSunbird":
                return "0123456789";
            case "dateOfBirthSunbird":
                return "2024-01-01";
            case "genderValueSunbird":
                return "Male";
            case "emailIdValueSunbird":
                return "automation@gmail.com";
            case "statusValueSunbird":
                return "Valid";
            default:
                return "Key not found";
        }
    }
}
