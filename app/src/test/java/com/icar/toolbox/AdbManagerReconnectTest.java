package com.icar.toolbox;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AdbManagerReconnectTest {

    @Test
    public void transportLossStartsAutomaticReconnectAndManualDisconnectCancels() throws Exception {
        AdbManager manager = new AdbManager(RuntimeEnvironment.getApplication());
        setField(manager, "connected", true);
        setField(manager, "autoReconnectEnabled", true);
        AtomicReference<String> lost = new AtomicReference<>();
        manager.setConnectionListener(lost::set);

        Method method = AdbManager.class.getDeclaredMethod("onTransportLost", String.class);
        method.setAccessible(true);
        method.invoke(manager, "test-loss");

        assertFalse(manager.isConnected());
        assertEquals("test-loss", lost.get());
        assertTrue(getBool(manager, "autoReconnectRunning"));

        manager.disconnect("manual");
        assertTrue(getBool(manager, "autoReconnectCancelled"));
        long deadline = System.currentTimeMillis() + 2000;
        while (getBool(manager, "autoReconnectRunning") && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        assertFalse(getBool(manager, "autoReconnectRunning"));
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static boolean getBool(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.getBoolean(target);
    }
}
