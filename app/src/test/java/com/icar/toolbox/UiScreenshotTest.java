package com.icar.toolbox;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.util.DisplayMetrics;
import android.view.View;
import android.app.Dialog;
import android.widget.EditText;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.json.JSONObject;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowDialog;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** 用 Robolectric 原生 Skia 把各页面渲染成 PNG，便于离线检查新拟态视觉效果。 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-480dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class UiScreenshotTest {

    @Test
    public void renderPages() throws Exception {
        String dirPath = System.getenv("TOOLBOX_SHOT_DIR");
        File dir = new File(dirPath == null || dirPath.isEmpty()
                ? "shots" : dirPath);
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cannot create " + dir);

        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        ShadowLooper.idleMainLooper();
        TestUi.acceptGate(activity);

        String[] pages = {"home", "sign", "apps", "terminal", "log", "guide", "about"};
        for (String page : pages) {
            invokePage(activity, page);
            ShadowLooper.idleMainLooper();
            render(activity, new File(dir, page + ".png"));
        }

        invokeNoArg(activity, "openDeviceSheet");
        ShadowLooper.idleMainLooper();
        renderLatestSheet(dir, "sheet_device.png");
    }

    @Test
    public void renderDisclaimerGate() throws Exception {
        String dirPath = System.getenv("TOOLBOX_SHOT_DIR");
        File dir = new File(dirPath == null || dirPath.isEmpty() ? "shots" : dirPath);
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cannot create " + dir);

        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        ShadowLooper.idleMainLooper();

        Dialog gate = TestUi.latestDialog();
        if (gate == null) throw new IllegalStateException("disclaimer gate not shown");
        DisplayMetrics dm = activity.getResources().getDisplayMetrics();
        int width = dm.widthPixels;
        int height = dm.heightPixels;

        View activityDecor = activity.getWindow().getDecorView();
        activityDecor.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        activityDecor.layout(0, 0, width, height);

        View gateDecor = gate.getWindow().getDecorView();
        gateDecor.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        gateDecor.layout(0, 0, width, height);

        saveWithGate(dir, "gate_disclaimer.png", activityDecor, gateDecor, width, height);

        EditText input = TestUi.findEditText(gateDecor);
        if (input != null) {
            input.setText("我同意");
            ShadowLooper.idleMainLooper();
        }
        saveWithGate(dir, "gate_disclaimer_filled.png", activityDecor, gateDecor, width, height);
    }

    private void saveWithGate(File dir, String filename, View activityDecor, View gateDecor,
                              int width, int height) throws Exception {
        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        activityDecor.draw(canvas);
        canvas.drawColor(0x73141A24);
        gateDecor.draw(canvas);
        try (FileOutputStream fos = new FileOutputStream(new File(dir, filename))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
    }

    @Test
    public void renderConnectedWithApk() throws Exception {
        String dirPath = System.getenv("TOOLBOX_SHOT_DIR");
        File dir = new File(dirPath == null || dirPath.isEmpty() ? "shots" : dirPath);
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cannot create " + dir);

        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        ShadowLooper.idleMainLooper();

        AdbManager fake = new AdbManager(activity) {
            @Override
            public boolean isConnected() {
                return true;
            }

            @Override
            public boolean isDefaultShellPassword() {
                return true;
            }
        };
        setField(activity, "adbManager", fake);
        setField(activity, "connectedDeviceName", "长安 CS75 PLUS");
        File apk = new File("build/outputs/apk/debug/app-debug.apk");
        if (!apk.exists()) apk = new File(activity.getCacheDir(), "demo.apk");
        setField(activity, "localApk", apk);
        setField(activity, "localApkPkg", "com.example.demo");
        setField(activity, "localApkVersion", "1.2.3");
        setField(activity, "localApkSize", 12345678L);
        setField(activity, "signApk", apk);
        setField(activity, "signApkPkg", "com.example.demo");
        setField(activity, "signApkVersion", "1.2.3");
        setField(activity, "signApkSize", 12345678L);
        invokeNoArg(activity, "renderAll");
        ShadowLooper.idleMainLooper();
        invokePage(activity, "home");
        render(activity, new File(dir, "home_connected.png"));
        invokePage(activity, "sign");
        invokeWithInt(activity, "applySignPlatform", 0);
        render(activity, new File(dir, "sign_selected.png"));

        setField(activity, "signedFile", apk);
        setField(activity, "signedFileName", "wt-app-debug.apk");
        invokeNoArg(activity, "renderSign");
        ShadowLooper.idleMainLooper();
        render(activity, new File(dir, "sign_signed.png"));
    }

    @Test
    public void renderPlatformPicker() throws Exception {
        String dirPath = System.getenv("TOOLBOX_SHOT_DIR");
        File dir = new File(dirPath == null || dirPath.isEmpty() ? "shots" : dirPath);
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cannot create " + dir);

        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        ShadowLooper.idleMainLooper();
        TestUi.acceptGate(activity);
        invokeNoArg(activity, "openSignPlatformPicker");
        ShadowLooper.idleMainLooper();
        renderLatestSheet(dir, "sheet_platforms.png");
    }

    @Test
    public void renderDirectInstallSheet() throws Exception {
        String dirPath = System.getenv("TOOLBOX_SHOT_DIR");
        File dir = new File(dirPath == null || dirPath.isEmpty() ? "shots" : dirPath);
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cannot create " + dir);

        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        ShadowLooper.idleMainLooper();
        TestUi.acceptGate(activity);
        AdbManager fake = new AdbManager(activity) {
            @Override
            public boolean isConnected() {
                return true;
            }
        };
        setField(activity, "adbManager", fake);
        setField(activity, "connectedDeviceName", "长安 CS75 PLUS");
        File apk = new File("build/outputs/apk/debug/app-debug.apk");
        if (!apk.exists()) apk = new File(activity.getCacheDir(), "demo.apk");
        setField(activity, "localApk", apk);
        setField(activity, "localApkPkg", "com.example.demo");
        setField(activity, "localApkVersion", "1.2.3");
        setField(activity, "localApkSize", 12345678L);
        invokeNoArg(activity, "showDirectInstallSheet");
        ShadowLooper.idleMainLooper();
        renderLatestSheet(dir, "sheet_direct_install.png");
    }

    @Test
    public void renderInstallProgress() throws Exception {
        String dirPath = System.getenv("TOOLBOX_SHOT_DIR");
        File dir = new File(dirPath == null || dirPath.isEmpty() ? "shots" : dirPath);
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cannot create " + dir);

        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        ShadowLooper.idleMainLooper();
        TestUi.acceptGate(activity);
        AdbManager fake = new AdbManager(activity) {
            @Override
            public boolean isConnected() {
                return true;
            }
        };
        setField(activity, "adbManager", fake);
        setField(activity, "connectedDeviceName", "长安 CS75 PLUS");
        File apk = new File("build/outputs/apk/debug/app-debug.apk");
        if (!apk.exists()) apk = new File(activity.getCacheDir(), "demo.apk");
        setField(activity, "localApk", apk);
        setField(activity, "localApkPkg", "com.example.demo");
        setField(activity, "localApkVersion", "1.2.3");
        setField(activity, "localApkSize", 12345678L);
        setField(activity, "signApk", apk);
        setField(activity, "signApkPkg", "com.example.demo");
        setField(activity, "signApkVersion", "1.2.3");
        setField(activity, "signApkSize", 12345678L);
        setField(activity, "signedFile", apk);
        setField(activity, "signedFileName", "wt-app-debug.apk");
        invokeNoArg(activity, "renderAll");

        invokeNoArg(activity, "showDirectInstallSheet");
        ShadowLooper.idleMainLooper();
        invokeWithString(activity, "beginInstallUi", "direct");
        View directBox = getField(activity, "directProgressBox");
        directBox.setVisibility(View.VISIBLE);
        invokeWithInt(activity, "updateInstallProgressUi", 43);
        invokeWithString(activity, "appendInstallLogUi", "推送安装包到车机: /data/local/tmp/ci_local_123.apk");
        invokeWithString(activity, "appendInstallLogUi", "传输进度: 10%");
        invokeWithString(activity, "appendInstallLogUi", "分片推送中断: 发送数据失败 (ret=-1)");
        invokeWithString(activity, "appendInstallLogUi", "正在重建连接，重试当前分片（第 2 次）…");
        ShadowLooper.idleMainLooper();
        renderLatestSheet(dir, "sheet_direct_installing.png");
        TestUi.latestDialog().dismiss();
        ShadowLooper.idleMainLooper();

        invokePage(activity, "sign");
        invokeWithInt(activity, "applySignPlatform", 0);
        setField(activity, "signedFile", apk);
        setField(activity, "signedFileName", "wt-app-debug.apk");
        ShadowLooper.idleMainLooper();
        invokeNoArg(activity, "renderSign");
        invokeWithString(activity, "beginInstallUi", "sign");
        View signBox = getField(activity, "signProgressBox");
        signBox.setVisibility(View.VISIBLE);
        invokeWithInt(activity, "updateInstallProgressUi", 64);
        invokeWithString(activity, "appendInstallLogUi", "推送安装包到车机: /data/local/tmp/ci_sign_123.apk");
        invokeWithString(activity, "appendInstallLogUi", "传输进度: 60%");
        invokeWithString(activity, "appendInstallLogUi", "分片推送完成，共 20 片，正在车机端合并…");
        invokeWithString(activity, "appendInstallLogUi", "安装应用…");
        ShadowLooper.idleMainLooper();
        render(activity, new File(dir, "sign_installing.png"));
    }

    @Test
    public void renderBanners() throws Exception {
        String dirPath = System.getenv("TOOLBOX_SHOT_DIR");
        File dir = new File(dirPath == null || dirPath.isEmpty() ? "shots" : dirPath);
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cannot create " + dir);

        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        ShadowLooper.idleMainLooper();
        TestUi.acceptGate(activity);
        invokePage(activity, "home");

        JSONObject info = new JSONObject();
        info.put("code", 999);
        info.put("version", "1.2.0");
        info.put("url", "https://example.com/toolbox");
        info.put("note", "修复若干问题，优化签名与安装流程。");
        info.put("code_text", "提取码 1234");
        info.put("notice", "近期有车机系统更新，建议先升级车机再使用本工具。");
        info.put("notice_url", "https://example.com/notice");
        info.put("notice_btn", "查看详情");
        invokeWithJson(activity, "showUpdateBar", info);
        invokeWithJson(activity, "showNoticeBar", info);
        ShadowLooper.idleMainLooper();
        render(activity, new File(dir, "home_banners.png"));
    }

    @Test
    public void renderInstalledApps() throws Exception {
        String dirPath = System.getenv("TOOLBOX_SHOT_DIR");
        File dir = new File(dirPath == null || dirPath.isEmpty() ? "shots" : dirPath);
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cannot create " + dir);

        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        ShadowLooper.idleMainLooper();
        TestUi.acceptGate(activity);
        invokePage(activity, "installed");

        List<CarApps.Item> apps = new ArrayList<>();
        CarApps.Item map = new CarApps.Item();
        map.pkg = "com.autonavi.amapauto";
        map.version = "V3.15.872";
        map.apkPath = "/system/app/Map/Map.apk";
        map.system = true;
        apps.add(map);
        CarApps.Item demo = new CarApps.Item();
        demo.pkg = "com.example.demo";
        demo.version = "1.2.3";
        demo.apkPath = "/data/app/demo/base.apk";
        apps.add(demo);
        setField(activity, "carAppsAll", apps);
        invokeNoArg(activity, "renderCarAppsList");
        ShadowLooper.idleMainLooper();
        render(activity, new File(dir, "installed.png"));
    }

    private void invokePage(MainActivity activity, String page) throws Exception {
        Method m = MainActivity.class.getDeclaredMethod("goPage", String.class);
        m.setAccessible(true);
        m.invoke(activity, page);
    }

    private void invokeNoArg(MainActivity activity, String name) throws Exception {
        Method m = MainActivity.class.getDeclaredMethod(name);
        m.setAccessible(true);
        m.invoke(activity);
    }

    private void invokeWithJson(MainActivity activity, String name, JSONObject info) throws Exception {
        Method m = MainActivity.class.getDeclaredMethod(name, JSONObject.class);
        m.setAccessible(true);
        m.invoke(activity, info);
    }

    private void invokeWithString(MainActivity activity, String name, String arg) throws Exception {
        Method m = MainActivity.class.getDeclaredMethod(name, String.class);
        m.setAccessible(true);
        m.invoke(activity, arg);
    }

    private void invokeWithInt(MainActivity activity, String name, int arg) throws Exception {
        Method m = MainActivity.class.getDeclaredMethod(name, int.class);
        m.setAccessible(true);
        m.invoke(activity, arg);
    }

    private View getField(MainActivity activity, String name) throws Exception {
        Field f = MainActivity.class.getDeclaredField(name);
        f.setAccessible(true);
        return (View) f.get(activity);
    }

    private void setField(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private void render(MainActivity activity, File out) throws Exception {
        DisplayMetrics dm = activity.getResources().getDisplayMetrics();
        int width = dm.widthPixels;
        int height = dm.heightPixels;
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, width, height);
        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        decor.draw(canvas);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
    }

    private void renderLatestSheet(File dir, String filename) throws Exception {
        List<Dialog> dialogs = ShadowDialog.getShownDialogs();
        if (dialogs.isEmpty()) return;
        Dialog dialog = dialogs.get(dialogs.size() - 1);
        View decor = dialog.getWindow().getDecorView();
        int width = 1170;
        int maxHeight = 2532;
        decor.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST));
        int height = Math.max(1, Math.min(maxHeight, decor.getMeasuredHeight()));
        decor.layout(0, 0, width, height);
        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(Ui.BG);
        decor.draw(canvas);
        try (FileOutputStream fos = new FileOutputStream(new File(dir, filename))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
    }
}
