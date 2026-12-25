package inji.utils;

import io.appium.java_client.AppiumDriver;
import io.appium.java_client.PerformsTouchActions;
import io.appium.java_client.android.AndroidTouchAction;
import io.appium.java_client.ios.IOSTouchAction;
import io.appium.java_client.touch.LongPressOptions;
import io.appium.java_client.touch.offset.ElementOption;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.Point;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Pause;
import org.openqa.selenium.interactions.PointerInput;
import org.openqa.selenium.interactions.Sequence;

import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class IosUtil {
    public static void scrollToElement(AppiumDriver driver, int startX, int startY, int endX, int endY) {
        PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "first finger");
        Sequence sequence = new Sequence(finger, 0)
                .addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), startX, startY))
                .addAction(finger.createPointerDown(PointerInput.MouseButton.MIDDLE.asArg()))
                .addAction(finger.createPointerMove(Duration.ofMillis(300), PointerInput.Origin.viewport(), endX, endY))
                .addAction(finger.createPointerUp(PointerInput.MouseButton.MIDDLE.asArg()));

        driver.perform(Collections.singleton(sequence));

    }

    public static void swipeOrScroll(AppiumDriver driver) {
        Dimension size = driver.manage().window().getSize();
        int startX = 68;
        int startY = 927;
        int endX = startX;
        int endY = 474;
        PointerInput finger1 = new PointerInput(PointerInput.Kind.TOUCH, "finger1");
        Sequence sequence = new Sequence(finger1, 1)
                .addAction(finger1.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), startX, startY))
                .addAction(finger1.createPointerDown(PointerInput.MouseButton.LEFT.asArg()))
                .addAction(new Pause(finger1, Duration.ofMillis(200)))
                .addAction(finger1.createPointerMove(Duration.ofMillis(100), PointerInput.Origin.viewport(), endX, endY))
                .addAction(finger1.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));
        driver.perform(Collections.singletonList(sequence));
    }


    public static void dragAndDrop(AppiumDriver driver, WebElement eleToDrag, WebElement eleTODrop) {
        AndroidTouchAction action = new AndroidTouchAction((PerformsTouchActions) driver);
        action.longPress(LongPressOptions.longPressOptions()
                        .withElement(ElementOption.element(eleToDrag)))
                .moveTo(ElementOption.element(eleTODrop))
                .release()
                .perform();

    }

    public static void dragAndDropForIos(AppiumDriver driver, WebElement eleToDrag, WebElement eleToDrop) {
        Point dragLocation = eleToDrag.getLocation();
        Dimension dragSize = eleToDrag.getSize();
        Point dropLocation = eleToDrop.getLocation();
        Dimension dropSize = eleToDrop.getSize();

        int startX = dragLocation.getX() + dragSize.getWidth() - 12;
        int startY = dragLocation.getY() + dragSize.getHeight() / 2;
        int endX = dropLocation.getX() + dropSize.getWidth() / 2;
        int endY = dropLocation.getY() + dropSize.getHeight() / 2;

        Map<String, Object> params = new HashMap<>();
        params.put("duration", 1.5);
        params.put("fromX", startX);
        params.put("fromY", startY);
        params.put("toX", endX);
        params.put("toY", endY);

        try {
            driver.executeScript("mobile: dragFromToForDuration", params);
        } catch (Exception nativeDragException) {
            Point start = new Point(startX, startY);
            Point end = new Point(endX, endY);

            PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "finger1");
            Sequence drag = new Sequence(finger, 1)
                    .addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), start))
                    .addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()))
                    .addAction(new Pause(finger, Duration.ofMillis(1200)))
                    .addAction(finger.createPointerMove(Duration.ofMillis(1200), PointerInput.Origin.viewport(), end))
                    .addAction(new Pause(finger, Duration.ofMillis(500)))
                    .addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));

            driver.perform(Collections.singletonList(drag));
        }
    }

    public static void tapOnElement(AppiumDriver driver, WebElement element) {
        Point location = element.getLocation();
        Dimension size = element.getSize();

        Point centerOfElement = new Point(location.getX() + size.getWidth() / 2,
                location.getY() + size.getHeight() / 2);

        PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "finger1");
        Sequence sequence = new Sequence(finger, 1)
                .addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), centerOfElement))
                .addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()))
                .addAction(new Pause(finger, Duration.ofMillis(1000)))
                .addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));

        driver.perform(Collections.singleton(sequence));

    }

    public static void enableAirplaneMode() {
    }

    public static void disableAirplaneMode() {
    }
}