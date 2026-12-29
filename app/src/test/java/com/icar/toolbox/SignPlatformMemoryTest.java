package com.icar.toolbox;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SignPlatformMemoryTest {

    @Test
    public void remembersSelectedPlatformForSameCarOnly() throws Exception {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        ShadowLooper.idleMainLooper();
        TestUi.acceptGate(activity);

        final String[] carKey = {"usb:car-A"};
        AdbManager fake = new AdbManager(activity) {
            @Override
            public boolean isConnected() {
                return true;
            }

            @Override
            public String currentCarKey() {
                return carKey[0];
            }
        };
        setField(activity, "adbManager", fake);

        invokePage(activity, "sign");
        assertEquals(-1, getInt(activity, "signPlatformIndex"));

        invokeWithInt(activity, "applySignPlatform", 1);
        invokePage(activity, "home");
        invokePage(activity, "sign");
        assertEquals(1, getInt(activity, "signPlatformIndex"));

        carKey[0] = "usb:car-B";
        invokePage(activity, "home");
        invokePage(activity, "sign");
        assertEquals(-1, getInt(activity, "signPlatformIndex"));

        carKey[0] = "usb:car-A";
        invokePage(activity, "home");
        invokePage(activity, "sign");
        assertEquals(1, getInt(activity, "signPlatformIndex"));
    }

    private static void invokePage(MainActivity activity, String page) throws Exception {
        Method m = MainActivity.class.getDeclaredMethod("goPage", String.class);
        m.setAccessible(true);
        m.invoke(activity, page);
    }

    private static void invokeWithInt(MainActivity activity, String name, int arg) throws Exception {
        Method m = MainActivity.class.getDeclaredMethod(name, int.class);
        m.setAccessible(true);
        m.invoke(activity, arg);
    }

    private static int getInt(MainActivity activity, String name) throws Exception {
        Field f = MainActivity.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.getInt(activity);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
