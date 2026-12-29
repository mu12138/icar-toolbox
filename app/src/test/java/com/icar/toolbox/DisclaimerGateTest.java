package com.icar.toolbox;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.content.Context;
import android.view.View;
import android.widget.EditText;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** 首次启动的免责声明确认：只有精确输入「我同意」才能进入。 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-480dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DisclaimerGateTest {

    @Test
    public void requiresExactAgreementBeforeEntering() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();

        Dialog gate = TestUi.latestDialog();
        assertNotNull(gate);
        assertTrue(gate.isShowing());
        View root = gate.getWindow().getDecorView();
        EditText input = TestUi.findEditText(root);
        Ui.NeuButton enter = TestUi.findButton(root, "进 入");
        assertNotNull(input);
        assertNotNull(enter);
        assertFalse(enter.isEnabled());

        input.setText("同意");
        assertFalse(enter.isEnabled());
        input.setText("我同意吧");
        assertFalse(enter.isEnabled());
        input.setText("我 同意");
        assertFalse(enter.isEnabled());
        input.setText(" 我同意 ");
        assertTrue(enter.isEnabled());

        enter.performClick();
        ShadowLooper.idleMainLooper();
        assertFalse(gate.isShowing());
        assertTrue(activity.getSharedPreferences("icar_toolbox", Context.MODE_PRIVATE)
                .getBoolean("disclaimer_ack_v2", false));
    }
}
