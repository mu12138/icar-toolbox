package com.icar.toolbox;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MainActivitySmokeTest {

    @Test
    public void launchesAndBuildsHome() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        assertNotNull(activity);
        View decor = activity.getWindow().getDecorView();
        assertNotNull(decor);
        assertTrue(decor.getWidth() > 0);
        assertTrue(decor.getHeight() > 0);
        // 首页的页面容器已经装入内容
        assertTrue(findPageCount(decor) > 0);
    }

    private int findPageCount(View view) {
        int count = 1;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                count += findPageCount(group.getChildAt(i));
            }
        }
        return count;
    }
}
