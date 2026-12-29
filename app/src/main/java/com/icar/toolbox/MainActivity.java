package com.icar.toolbox;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * 岁岁长安工具箱（安卓端）。
 *
 * 本地 APK 直装、按车机平台签名、无线 ADB 开启、设备管理与 USB 诊断、ADB 终端、日志。
 * 界面采用岁岁长安新拟态白色设计：浅灰蓝底、双向柔和阴影、蓝色主色。
 */
public class MainActivity extends AppCompatActivity {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int REQ_PICK_APK = 101;
    private static final String PREF = "icar_toolbox";
    private static final String KEY_DISCLAIMER_ACK = "disclaimer_ack_v2";
    private static final String KEY_NOTICE_HASH = "notice_hash";
    private static final String KEY_UPDATE_SKIP_CODE = "update_skip_code";
    private static final String KEY_SIGN_PLATFORM_PREFIX = "sign_platform_";

    /**
     * 可选更新源（version.json）：code/version/note/url + notice/notice_url/notice_btn。
     * 默认留空，不联网检查更新；开源部署可自行填写自己的更新源地址。
     */
    private static final String UPDATE_URL = "";

    private static final String[][] WIFI_ADB_STEPS = {
            {"ip route get 1.1.1.1 / ip addr / ifconfig", "采集车机所有网卡 IP，默认出口优先"},
            {"tcpip:5555", "路径一：adb 协议直接切无线，不看回执，用 CNXN 握手验证"},
            {"setprop service.adb.tcp.port 5555 + ctl.restart adbd", "路径二：shell 设置端口并一次性重启 adbd"},
            {"settings put secure adb_wireless_enabled 1", "路径三：Android 11+ 无线调试开关后重试"},
            {"setprop persist.adb.tcp.port 5555", "路径四：有 root / su 时写持久属性；再试备用端口 5556 / 5554 / 5577"},
    };

    private static final String[][] GUIDE_STEPS = {
            {"连接车机", "用双公头数据线 + OTG 转接头把车机连到手机，插上后会自动尝试连接；也可以在「设备列表」里手动选择设备或运行 USB 检测。一直认不出来时，先点「请求 USB 授权」。"},
            {"无线连接", "让车机与手机处在同一网络（车机连手机热点、手机连车机热点或同一 WiFi 都可以）。先在「连接车机」卡片点「无线 ADB」开启端口，再点「手动连接」搜索或填写车机 IP。"},
            {"安装本地 APK", "在首页「安装 APP」卡片点「直接安装」选择已签名的 APK，确认后安装到车机；工具会先校验车机 shell 权限。"},
            {"按平台签名", "在首页「安装 APP」卡片点「签名安装」进入签名页，选择签名平台与安装包后点「签名」，完成后按钮变成「安装」，点它即可安装。"},
            {"排查问题", "终端页可执行 ADB 命令与交互式 shell，日志页可复制或分享诊断日志；连不上车机时用「设备列表 → USB 检测」。"},
            {"收尾", "安装完成后关闭 ADB 或切回 U 盘模式，避免车机保持调试状态。"},
    };

    /** 隐藏底部空调栏：裁掉屏幕底部 80px（overscan） */
    private static final String[] CMD_HIDE_AC = {
            "wm overscan 0,0,0,-80",
    };

    /** 隐藏状态栏 */
    private static final String[] CMD_HIDE_STATUS = {
            "settings put global policy_control immersive.status=*",
    };

    /** 隐藏导航栏 */
    private static final String[] CMD_HIDE_NAV = {
            "settings put global policy_control immersive.navigation=*",
    };

    /** 一键去黑块：隐藏状态栏与导航栏，并裁掉底部空调栏 */
    private static final String[] CMD_HIDE_BARS = {
            "settings put global policy_control immersive.full=*",
            "wm overscan 0,0,0,-80",
    };

    /** 恢复界面布局：恢复 overscan 与系统栏 */
    private static final String[] CMD_RESTORE_BARS = {
            "wm overscan 0,0,0,0",
            "settings put global policy_control null",
    };

    /** 可禁用的车机预装应用（可随时用 pm enable 恢复） */
    private static final String[][] DISABLE_APPS = {
            {"高德地图车机版", "com.autonavi.amapauto"},
            {"酷我音乐车机版", "cn.kuwo.kwmusiccar"},
            {"唱吧", "com.changba.sd"},
            {"讯飞爱奇艺", "com.iflytek.autofly.iqiyi"},
            {"腾讯随行", "com.tencent.wecarflow"},
            {"字节车载服务", "com.bytedance.byteautoservice"},
            {"NewTV 车载", "tv.newtv.vcar"},
            {"eDog 车机", "com.edog.car"},
            {"VLink", "com.eryanet.vlink"},
            {"梧桐 AutoPai 电台", "com.wt.autopai.radio"},
    };

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService scanner = Executors.newSingleThreadExecutor();
    private final List<LogItem> logs = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, View> pages = new LinkedHashMap<>();
    private final Map<String, String> pageTitles = new LinkedHashMap<>();

    private AdbManager adbManager;
    private AdbTerminal terminal;
    private boolean destroyed = false;
    private String currentPage = "home";
    private LinearLayout bannerStack;
    private boolean updateCheckStarted = false;
    private final Runnable updateCheckRunnable = new Runnable() {
        @Override
        public void run() {
            checkUpdateQuietly();
        }
    };

    // 顶栏
    private Ui.NeuPanel btnBack;
    private LinearLayout brandBox;
    private TextView topTitle;
    private Ui.NeuPanel btnTopDevice;
    private Ui.NeuPanel btnTopAbout;
    private FrameLayout contentHost;

    // 连接
    private View connLed;
    private TextView connTitle;
    private TextView connSub;
    private TextView connText;
    private TextView connAction;
    private LinearLayout connBtns;
    private Ui.NeuPanel connPwdRow;
    private TextView chipConn;
    private TextView chipDevice;
    private TextView chipVersion;
    private TextView tvShellPwdValue;

    // 直接安装（底部弹层）
    private Ui.Sheet directSheet;
    private TextView directDep;
    private LinearLayout directProgressBox;
    private Ui.NeuProgress directProgressBar;
    private TextView directProgressText;
    private TextView directInstallLog;
    private Ui.NeuButton directInstallBtn;
    private Ui.NeuButton directLaunchBtn;
    private LinearLayout directLaunchBox;
    private TextView directLaunchCmd;
    private TextView directLaunchOut;

    // 签名
    private TextView tvSignPlatform;
    private LinearLayout signApkDetail;
    private TextView tvSignApkName;
    private TextView tvSignApkMeta;
    private Ui.NeuButton btnSignPick;
    private Ui.NeuButton btnSignAction;
    private LinearLayout signProgressBox;
    private Ui.NeuProgress signProgressBar;
    private TextView tvSignProgressText;
    private TextView signInstallLog;
    private Ui.NeuButton btnSignLaunchApp;
    private LinearLayout signLaunchBox;
    private TextView tvSignLaunchCmd;
    private TextView tvSignLaunchOut;
    private String customSerial = "";
    private String activeInstall = "";
    private EditText etCarAppsFilter;
    private TextView tvCarAppsHint;
    private LinearLayout carAppsList;
    private List<CarApps.Item> carAppsAll = new ArrayList<>();
    private boolean carAppsLoading = false;
    private final List<String> installLogLines = new ArrayList<>();

    // 终端
    private TextView tvTerminalSub;
    private Ui.NeuButton btnTerminalMode;
    private ScrollView svTerminal;
    private TextView tvTerminal;
    private EditText etTerminal;

    // 日志
    private TextView tvLogCount;
    private LinearLayout logList;

    // 关于
    private LinearLayout aboutFacts;
    private LinearLayout aboutPlats;

    // 状态
    private File localApk;
    private String localApkPkg = "";
    private String localApkVersion = "";
    private long localApkSize;
    private File signApk;
    private String signApkPkg = "";
    private String signApkVersion = "";
    private long signApkSize;
    private File signedFile;
    private String signedFileName = "";
    /** -1 = 还没选平台；进入签名安装页后必须先选平台 */
    private int signPlatformIndex = -1;
    private String connectedDeviceName = "";
    private String pickTarget = "home";

    private Ui.Sheet deviceSheet;
    private LinearLayout deviceSheetBody;

    private final Runnable usbAttachRunnable = new Runnable() {
        @Override
        public void run() {
            if (destroyed) return;
            if (!getSharedPreferences(PREF, MODE_PRIVATE).getBoolean(KEY_DISCLAIMER_ACK, false)) return;
            if (adbManager.isConnected()) {
                renderConnection();
                return;
            }
            List<String> devices = adbManager.listDevices();
            if (devices.isEmpty()) {
                appendLog("检测到 USB 设备接入，但还没有可用的 ADB 调试接口");
                return;
            }
            appendLog("检测到车机接入，正在自动连接…");
            connectUsb();
        }
    };

    private final Runnable terminalPump = new Runnable() {
        @Override
        public void run() {
            if (destroyed) return;
            if (terminal != null) {
                String out = terminal.pump();
                if (out != null && !out.isEmpty()) appendTerminal(out);
            }
            main.postDelayed(this, 150L);
        }
    };

    // ==================== 生命周期 ====================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        adbManager = new AdbManager(this);
        adbManager.setLogCallback(this::appendLog);
        adbManager.setConnectionListener(reason -> postUi(() -> {
            appendLog("连接断开: " + reason);
            connectedDeviceName = "";
            closeTerminal();
            renderAll();
        }));
        adbManager.setReconnectListener(name -> postUi(() -> {
            if (destroyed) return;
            connectedDeviceName = name == null ? "" : name;
            renderConnection();
            renderDeps();
            toast("已自动重新连接");
            appendLog("自动重连成功" + (connectedDeviceName.isEmpty() ? "" : "：" + connectedDeviceName));
        }));
        adbManager.setReconnectStoppedListener(() -> postUi(() -> {
            if (destroyed) return;
            renderConnection();
            renderDeps();
        }));
        adbManager.setInstallListener(new AdbManager.InstallListener() {
            @Override
            public void onInstallProgress(int percent) {
                postUi(() -> updateInstallProgressUi(percent));
            }

            @Override
            public void onInstallLog(String message) {
                postUi(() -> appendInstallLogUi(message));
            }
        });
        adbManager.initDiagLog();
        adbManager.setUsbChangeListener(this::onUsbChanged);
        adbManager.startUsbWatch();

        buildUi();
        setupWindow();
        renderAll();

        appendLog("就绪。诊断日志: " + adbManager.getDiagLogPath());
        if (getIntent() != null
                && android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED.equals(getIntent().getAction())) {
            main.postDelayed(usbAttachRunnable, 1200);
        }
        if (!getSharedPreferences(PREF, MODE_PRIVATE).getBoolean(KEY_DISCLAIMER_ACK, false)) {
            showDisclaimerGate();
        }
        main.postDelayed(updateCheckRunnable, 800);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null
                && android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED.equals(intent.getAction())) {
            main.removeCallbacks(usbAttachRunnable);
            main.postDelayed(usbAttachRunnable, 1200);
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        main.removeCallbacks(terminalPump);
        main.removeCallbacks(usbAttachRunnable);
        main.removeCallbacks(updateCheckRunnable);
        try {
            if (deviceSheet != null) deviceSheet.dismiss();
        } catch (Throwable ignored) {
        }
        deviceSheet = null;
        deviceSheetBody = null;
        adbManager.stopUsbWatch();
        if (terminal != null) terminal.shutdown();
        adbManager.closeDiagLog();
        worker.shutdown();
        scanner.shutdown();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (!"home".equals(currentPage)) {
            goPage("home");
            return;
        }
        super.onBackPressed();
    }

    private void setupWindow() {
        Window w = getWindow();
        w.setStatusBarColor(Ui.BG);
        w.setNavigationBarColor(Ui.BG);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            w.setNavigationBarDividerColor(Ui.BG);
        }
        View decor = w.getDecorView();
        int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        decor.setSystemUiVisibility(flags);
    }

    // ==================== 界面搭建 ====================

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        root.addView(buildTopBar(), new LinearLayout.LayoutParams(MATCH, WRAP));

        contentHost = new FrameLayout(this);
        root.addView(contentHost, new LinearLayout.LayoutParams(MATCH, 0, 1f));

        addPage("home", null, buildHomePage());
        addPage("sign", "签名安装", buildSignPage());
        addPage("apps", "禁用应用", buildDisableAppsPage());
        addPage("installed", "车机应用", buildCarAppsPage());
        addPage("terminal", "ADB 终端", buildTerminalPage());
        addPage("log", "运行日志", buildLogPage());
        addPage("guide", "使用教程", buildGuidePage());
        addPage("about", "关于", buildAboutPage());

        setContentView(root);
        goPage("home");
    }

    private void addPage(String key, String title, View view) {
        pages.put(key, view);
        if (title != null) pageTitles.put(key, title);
        contentHost.addView(view, new FrameLayout.LayoutParams(MATCH, MATCH));
        view.setVisibility(View.GONE);
    }

    private View buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(4), dp(2), dp(4), dp(2));

        btnBack = Ui.iconButton(this, R.drawable.ic_back, "返回", v -> goPage("home"));
        btnBack.setVisibility(View.GONE);
        bar.addView(btnBack);

        brandBox = new LinearLayout(this);
        brandBox.setOrientation(LinearLayout.HORIZONTAL);
        brandBox.setGravity(Gravity.CENTER_VERTICAL);
        brandBox.setPadding(dp(4), dp(4), dp(8), dp(4));
        View dot = Ui.dot(this, Ui.ACCENT, 6);
        brandBox.addView(dot);
        TextView brand = Ui.text(this, "岁岁长安 · 工具箱", 13f, Ui.TXT2, false);
        brand.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(WRAP, WRAP);
        blp.leftMargin = dp(7);
        brandBox.addView(brand, blp);
        brandBox.setOnClickListener(v -> goPage("home"));
        bar.addView(brandBox);

        topTitle = Ui.text(this, "", 17f, Ui.TXT1, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(WRAP, WRAP);
        tlp.leftMargin = dp(4);
        topTitle.setLayoutParams(tlp);
        topTitle.setVisibility(View.GONE);
        bar.addView(topTitle);

        View spacer = new View(this);
        bar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        btnTopDevice = Ui.iconButton(this, R.drawable.ic_phone, "设备列表", v -> openDeviceSheet());
        bar.addView(btnTopDevice);
        btnTopAbout = Ui.iconButton(this, R.drawable.ic_info, "关于", v -> goPage("about"));
        bar.addView(btnTopAbout);
        return bar;
    }

    private void goPage(String page) {
        if (!pages.containsKey(page)) return;
        boolean enteringSign = "sign".equals(page) && !"sign".equals(currentPage);
        currentPage = page;
        for (Map.Entry<String, View> e : pages.entrySet()) {
            e.getValue().setVisibility(page.equals(e.getKey()) ? View.VISIBLE : View.GONE);
        }
        boolean home = "home".equals(page);
        btnBack.setVisibility(home ? View.GONE : View.VISIBLE);
        brandBox.setVisibility(home ? View.VISIBLE : View.GONE);
        topTitle.setVisibility(home ? View.GONE : View.VISIBLE);
        if (!home) topTitle.setText(pageTitles.get(page));
        btnTopAbout.setVisibility("about".equals(page) ? View.GONE : View.VISIBLE);
        btnTopDevice.setVisibility(home ? View.VISIBLE : View.GONE);
        if ("terminal".equals(page)) ensureTerminal();
        if ("installed".equals(page)) loadCarApps();
        if (enteringSign) {
            restoreRememberedPlatformForCurrentCar();
            resetSign();
        }
    }

    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    private LinearLayout.LayoutParams lpW(float weight) {
        return new LinearLayout.LayoutParams(0, WRAP, weight);
    }

    private LinearLayout.LayoutParams lpTop(int w, int h, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(topDp);
        return p;
    }

    private void setTopMargin(View v, int topDp) {
        ViewGroup.LayoutParams raw = v.getLayoutParams();
        if (raw instanceof LinearLayout.LayoutParams) {
            ((LinearLayout.LayoutParams) raw).topMargin = dp(topDp);
            v.setLayoutParams(raw);
        }
    }

    private int dp(int v) {
        return Ui.dp(this, v);
    }

    private TextView mono(String text, int color) {
        return mono(text, color, 12f);
    }

    private TextView mono(String text, int color, float sizeSp) {
        TextView t = Ui.text(this, text, sizeSp, color, false);
        t.setTypeface(Typeface.MONOSPACE);
        t.setLineSpacing(dp(2), 1f);
        return t;
    }

    private LinearLayout cardHeader(int iconRes, String title) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.icon(this, iconRes, 22, Ui.ICON));
        TextView t = Ui.text(this, title, 17f, Ui.TXT1, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(WRAP, WRAP);
        tlp.leftMargin = dp(8);
        row.addView(t, tlp);
        return row;
    }

    private TextView buildInstallLogView() {
        TextView t = Ui.text(this, "", 11f, Ui.TXT3, false);
        t.setTypeface(Typeface.MONOSPACE);
        t.setLineSpacing(dp(2), 1f);
        t.setBackground(new Ui.NeuDrawable(this, Ui.Style.INSET, 10, 2));
        t.setPadding(dp(10), dp(8), dp(10), dp(8));
        t.setVisibility(View.GONE);
        return t;
    }

    private LinearLayout buildInstallOption(int iconRes, String title, String subtitle,
                                            View.OnClickListener listener) {
        Ui.NeuPanel tile = new Ui.NeuPanel(this, Ui.Style.RAISED, 20, 9);
        tile.setBoxPadding(6, 12, 6, 11);
        tile.setGravity(Gravity.CENTER);
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setOnClickListener(listener);
        tile.addView(Ui.icon(this, iconRes, 22, Ui.ICON),
                new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView t = Ui.text(this, title, 14.5f, Ui.TXT1, true);
        t.setGravity(Gravity.CENTER);
        tile.addView(t, lpTop(MATCH, WRAP, 6));
        TextView s = Ui.text(this, subtitle, 11f, Ui.TXT3, false);
        s.setGravity(Gravity.CENTER);
        tile.addView(s, lpTop(MATCH, WRAP, 3));
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setLayoutParams(new LinearLayout.LayoutParams(0, WRAP, 1f));
        wrap.addView(tile, lp(MATCH, WRAP));
        return wrap;
    }

    private View buildDisableAppsPage() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(2), dp(2), dp(2), dp(26));
        sv.addView(body, new ScrollView.LayoutParams(MATCH, WRAP));

        Ui.NeuButton installedBtn = Ui.button(this, "读取车机已安装应用", Ui.Style.PRIMARY);
        installedBtn.setOnClickListener(v -> goPage("installed"));
        body.addView(installedBtn, lpTop(MATCH, WRAP, 2));

        Ui.NeuPanel card = Ui.raisedCard(this);
        card.addView(cardHeader(R.drawable.ic_block_apps, "禁用应用"));
        card.addView(Ui.paragraph(this,
                "直接对车机生效；点「启用」可恢复，不熟悉的应用请勿随意禁用。", 12.5f, Ui.TXT3),
                lpTop(MATCH, WRAP, 6));
        for (String[] app : DISABLE_APPS) {
            final String name = app[0];
            final String pkg = app[1];
            Ui.NeuPanel row = new Ui.NeuPanel(this, Ui.Style.INSET, 14, 4);
            row.setBoxPadding(10, 8, 8, 8);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.addView(Ui.text(this, name, 13.5f, Ui.TXT1, true));
            TextView pkgView = Ui.text(this, pkg, 10.5f, Ui.TXT3, false);
            pkgView.setLineSpacing(dp(1), 1f);
            info.addView(pkgView, lpTop(MATCH, WRAP, 2));
            row.addView(info, lpW(1f));
            Ui.NeuButton off = new Ui.NeuButton(this, "禁用", Ui.Style.RAISED,
                    12, 5, 8, 7, 12.5f, true);
            off.setTextColor(Ui.WARN);
            off.setOnClickListener(v -> runShortcut("禁用 " + name, "pm disable-user " + pkg));
            row.addView(off);
            Ui.NeuButton on = new Ui.NeuButton(this, "启用", Ui.Style.RAISED,
                    12, 5, 8, 7, 12.5f, true);
            on.setTextColor(Ui.ACCENT);
            on.setOnClickListener(v -> runShortcut("启用 " + name, "pm enable " + pkg));
            row.addView(on);
            card.addView(row, lpTop(MATCH, WRAP, 2));
        }
        body.addView(card, lpTop(MATCH, WRAP, 8));
        return sv;
    }

    private View buildCarAppsPage() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(2), dp(2), dp(2), dp(26));
        sv.addView(body, new ScrollView.LayoutParams(MATCH, WRAP));

        TextView intro = Ui.paragraph(this,
                "读取车机已安装应用；「打开」启动应用，「提取」把 APK 保存到手机下载目录。",
                12.5f, Ui.TXT3);
        intro.setPadding(dp(6), dp(2), dp(6), dp(4));
        body.addView(intro);

        Ui.NeuPanel top = Ui.raisedCard(this);
        top.addView(cardHeader(R.drawable.ic_grid, "已安装应用"));
        etCarAppsFilter = Ui.input(this, "搜索包名或版本", InputType.TYPE_CLASS_TEXT);
        etCarAppsFilter.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                renderCarAppsList();
            }
        });
        top.addView(etCarAppsFilter, lpTop(MATCH, WRAP, 4));

        LinearLayout hintRow = new LinearLayout(this);
        hintRow.setOrientation(LinearLayout.HORIZONTAL);
        hintRow.setGravity(Gravity.CENTER_VERTICAL);
        tvCarAppsHint = Ui.text(this, "进入页面后自动读取", 12f, Ui.TXT3, false);
        hintRow.addView(tvCarAppsHint, lpW(1f));
        Ui.NeuButton reload = new Ui.NeuButton(this, "重新读取", Ui.Style.RAISED,
                12, 5, 8, 7, 12.5f, true);
        reload.setTextColor(Ui.ACCENT);
        reload.setOnClickListener(v -> loadCarApps());
        hintRow.addView(reload);
        top.addView(hintRow, lpTop(MATCH, WRAP, 6));
        body.addView(top);

        carAppsList = new LinearLayout(this);
        carAppsList.setOrientation(LinearLayout.VERTICAL);
        body.addView(carAppsList, lpTop(MATCH, WRAP, 4));
        return sv;
    }

    private void loadCarApps() {
        if (carAppsLoading) return;
        final AdbManager adb = adbManager;
        if (adb == null || !adb.isConnected()) {
            if (tvCarAppsHint != null) tvCarAppsHint.setText("请先连接车机");
            return;
        }
        carAppsLoading = true;
        if (tvCarAppsHint != null) tvCarAppsHint.setText("正在读取车机已安装应用…");
        if (carAppsList != null) carAppsList.removeAllViews();
        submitWorker(() -> {
            final List<CarApps.Item> list;
            try {
                list = CarApps.list(adb, true);
            } catch (Exception e) {
                postUi(() -> {
                    carAppsLoading = false;
                    if (tvCarAppsHint != null) {
                        tvCarAppsHint.setText("读取失败: " + e.getMessage());
                    }
                });
                return;
            }
            postUi(() -> {
                carAppsLoading = false;
                carAppsAll.clear();
                carAppsAll.addAll(list);
                renderCarAppsList();
            });
        });
    }

    private void renderCarAppsList() {
        if (carAppsList == null) return;
        carAppsList.removeAllViews();
        String query = etCarAppsFilter == null ? ""
                : etCarAppsFilter.getText().toString().trim().toLowerCase(Locale.US);
        int shown = 0;
        for (CarApps.Item item : carAppsAll) {
            if (!query.isEmpty()
                    && !item.pkg.toLowerCase(Locale.US).contains(query)
                    && !item.version.toLowerCase(Locale.US).contains(query)) {
                continue;
            }
            carAppsList.addView(buildCarAppRow(item), lpTop(MATCH, WRAP, 2));
            shown++;
        }
        if (tvCarAppsHint != null) {
            if (carAppsAll.isEmpty()) {
                tvCarAppsHint.setText("未读取到应用，请确认已连接车机后重试");
            } else if (query.isEmpty()) {
                tvCarAppsHint.setText("共 " + carAppsAll.size() + " 个应用");
            } else {
                tvCarAppsHint.setText("共 " + carAppsAll.size() + " 个，匹配 " + shown + " 个");
            }
        }
        if (shown == 0 && !carAppsAll.isEmpty()) {
            TextView empty = Ui.text(this, "没有匹配的应用", 12.5f, Ui.TXT3, false);
            empty.setGravity(Gravity.CENTER);
            carAppsList.addView(empty, lpTop(MATCH, WRAP, 24));
        }
    }

    private View buildCarAppRow(CarApps.Item item) {
        Ui.NeuPanel row = new Ui.NeuPanel(this, Ui.Style.INSET, 14, 4);
        row.setBoxPadding(10, 8, 8, 8);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView pkg = Ui.text(this, item.pkg, 13f, Ui.TXT1, true);
        pkg.setSingleLine(true);
        pkg.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(pkg);
        String meta = (item.version == null || item.version.isEmpty() ? "版本未知" : "v" + item.version)
                + (item.system ? " · 系统" : " · 三方");
        TextView metaView = Ui.text(this, meta, 11f, Ui.TXT3, false);
        metaView.setSingleLine(true);
        metaView.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(metaView, lpTop(MATCH, WRAP, 2));
        if (item.apkPath != null && !item.apkPath.isEmpty()) {
            TextView path = Ui.text(this, item.apkPath, 9.5f, Ui.TXT3, false);
            path.setSingleLine(true);
            path.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            info.addView(path, lpTop(MATCH, WRAP, 1));
        }
        row.addView(info, lpW(1f));

        Ui.NeuButton open = new Ui.NeuButton(this, "打开", Ui.Style.RAISED,
                12, 5, 8, 7, 12.5f, true);
        open.setTextColor(Ui.ACCENT);
        open.setOnClickListener(v -> launchCarApp(item));
        row.addView(open);
        Ui.NeuButton extract = new Ui.NeuButton(this, "提取", Ui.Style.RAISED,
                12, 5, 8, 7, 12.5f, true);
        extract.setOnClickListener(v -> extractCarApp(item));
        row.addView(extract);
        return row;
    }

    private void launchCarApp(CarApps.Item item) {
        final AdbManager adb = adbManager;
        if (adb == null || !adb.isConnected()) {
            toast("请先连接车机");
            return;
        }
        final String pkg = item.pkg;
        toast("正在打开 " + pkg);
        submitWorker(() -> {
            final String out = CarApps.launch(adb, pkg);
            postUi(() -> {
                if (out != null && out.contains("Events injected")) {
                    toast("已打开 " + pkg);
                    appendLog("打开车机应用：" + pkg);
                } else if (out == null || out.isEmpty() || "命令已执行".equals(out)) {
                    toast("已下发打开命令");
                    appendLog("warn", "打开应用未收到回执：" + pkg);
                } else {
                    String shortOut = out.length() > 80 ? out.substring(0, 80) + "…" : out;
                    toast("打开失败：" + shortOut);
                    appendLog("error", "打开应用失败：" + pkg + "：" + out);
                }
            });
        });
    }

    private void extractCarApp(CarApps.Item item) {
        final AdbManager adb = adbManager;
        if (adb == null || !adb.isConnected()) {
            toast("请先连接车机");
            return;
        }
        if (item.apkPath == null || item.apkPath.isEmpty()) {
            toast("未读取到 APK 路径");
            return;
        }
        final String pkg = item.pkg;
        final String path = item.apkPath;
        final String fileName = CarApps.apkFileName(item);
        toast("正在提取 " + pkg + "…");
        appendLog("开始提取 APK：" + pkg + " ← " + path);
        submitWorker(() -> {
            File tmp = new File(getCacheDir(), "pull_" + System.currentTimeMillis() + ".apk");
            String savedPath = null;
            String error = null;
            try {
                if (!adb.pullFile(path, tmp.getAbsolutePath())) {
                    error = "拉取失败，可能没有读取该 APK 的权限";
                } else {
                    savedPath = saveExtractedApk(tmp, fileName);
                }
            } catch (Exception e) {
                error = e.getMessage() == null ? e.toString() : e.getMessage();
            }
            tmp.delete();
            final String saved = savedPath;
            final String err = error;
            postUi(() -> {
                if (err == null) {
                    toast("已提取到 " + saved);
                    appendLog("APK 已提取：" + pkg + " → " + saved);
                } else {
                    toast("提取失败：" + err);
                    appendLog("error", "APK 提取失败：" + pkg + "：" + err);
                }
            });
        });
    }

    private String saveExtractedApk(File tmp, String fileName) throws Exception {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
            values.put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.android.package-archive");
            values.put(MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/车机APK");
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new Exception("无法创建下载文件");
            try (InputStream in = new FileInputStream(tmp);
                 OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new Exception("无法写入下载文件");
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                out.flush();
            }
            return "下载/车机APK/" + fileName;
        }
        File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (dir == null) dir = getFilesDir();
        File sub = new File(dir, "车机APK");
        if (!sub.exists() && !sub.mkdirs()) throw new Exception("无法创建保存目录");
        File dest = new File(sub, fileName);
        try (InputStream in = new FileInputStream(tmp);
             OutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
        }
        return dest.getAbsolutePath();
    }

    // ---------- 首页 ----------

    private View buildHomePage() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(2), dp(2), dp(2), dp(26));
        sv.addView(body, new ScrollView.LayoutParams(MATCH, WRAP));

        bannerStack = new LinearLayout(this);
        bannerStack.setOrientation(LinearLayout.VERTICAL);
        bannerStack.setVisibility(View.GONE);
        body.addView(bannerStack, new LinearLayout.LayoutParams(MATCH, WRAP));

        LinearLayout heading = new LinearLayout(this);
        heading.setOrientation(LinearLayout.VERTICAL);
        heading.setPadding(dp(12), dp(6), dp(12), dp(2));
        heading.addView(Ui.text(this, "车机工具箱", 27f, Ui.TXT1, true));

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        chipConn = Ui.chip(this, "未连接", false);
        chipConn.setTextColor(Ui.TXT2);
        chipDevice = Ui.chip(this, "等待连接", false);
        chipVersion = Ui.chip(this, "v" + appVersion(), false);
        chipVersion.setTextColor(Ui.ACCENT);
        chips.addView(chipConn);
        chips.addView(chipDevice);
        chips.addView(chipVersion);
        heading.addView(chips, lpTop(MATCH, WRAP, 4));
        body.addView(heading);

        // 连接卡片
        Ui.NeuPanel connCard = Ui.raisedCard(this);
        LinearLayout connTop = new LinearLayout(this);
        connTop.setOrientation(LinearLayout.HORIZONTAL);
        connTop.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout connLeft = new LinearLayout(this);
        connLeft.setOrientation(LinearLayout.VERTICAL);
        connTitle = Ui.text(this, "连接车机", 17f, Ui.TXT1, true);
        connLeft.addView(connTitle);
        connSub = Ui.text(this, "USB OTG / 无线 ADB", 12f, Ui.TXT3, false);
        connLeft.addView(connSub, lpTop(WRAP, WRAP, 3));
        connTop.addView(connLeft, lpW(1f));

        connLed = new View(this);
        connLed.setLayoutParams(lp(dp(9), dp(9)));
        setLed(false);
        connTop.addView(connLed);

        connText = Ui.text(this, "未连接车机", 12.5f, Ui.TXT2, false);
        LinearLayout.LayoutParams ctlp = new LinearLayout.LayoutParams(WRAP, WRAP);
        ctlp.leftMargin = dp(6);
        connTop.addView(connText, ctlp);

        connAction = Ui.text(this, "去连接", 13f, Ui.ACCENT, true);
        connAction.setPadding(dp(8), dp(6), 0, dp(6));
        connAction.setOnClickListener(v -> openDeviceSheet());
        connTop.addView(connAction);
        connCard.addView(connTop);

        connBtns = new LinearLayout(this);
        connBtns.setOrientation(LinearLayout.HORIZONTAL);
        Ui.NeuButton btnDevices = Ui.smallButton(this, "设备列表", Ui.Style.RAISED);
        btnDevices.setOnClickListener(v -> openDeviceSheet());
        connBtns.addView(btnDevices, lpW(1f));
        Ui.NeuButton btnWifiAdb = Ui.smallButton(this, "无线 ADB", Ui.Style.RAISED);
        btnWifiAdb.setOnClickListener(v -> openWifiAdbSheet());
        connBtns.addView(btnWifiAdb, lpW(1f));
        Ui.NeuButton btnWifiConn = Ui.smallButton(this, "手动连接", Ui.Style.RAISED);
        btnWifiConn.setOnClickListener(v -> openWifiSheet());
        connBtns.addView(btnWifiConn, lpW(1f));
        connCard.addView(connBtns, lpTop(MATCH, WRAP, 2));

        connPwdRow = new Ui.NeuPanel(this, Ui.Style.INSET, 14, 4);
        connPwdRow.setBoxPadding(12, 9, 12, 9);
        connPwdRow.setOrientation(LinearLayout.HORIZONTAL);
        connPwdRow.setGravity(Gravity.CENTER_VERTICAL);
        connPwdRow.setClickable(true);
        connPwdRow.setFocusable(true);
        connPwdRow.setOnClickListener(v -> openShellPwdSheet());
        connPwdRow.addView(Ui.text(this, "车机 shell 密码", 13f, Ui.TXT2, false), lpW(1f));
        tvShellPwdValue = Ui.text(this, "默认", 13f, Ui.ACCENT, true);
        connPwdRow.addView(tvShellPwdValue);
        ImageView chev = Ui.icon(this, R.drawable.ic_chevron_right, 16, Ui.TXT3);
        LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(dp(16), dp(16));
        chevLp.leftMargin = dp(2);
        connPwdRow.addView(chev, chevLp);
        connCard.addView(connPwdRow, lpTop(MATCH, WRAP, 3));
        body.addView(connCard);

        // 安装 APP 卡片
        Ui.NeuPanel installCard = Ui.raisedCard(this);
        installCard.addView(cardHeader(R.drawable.ic_download, "安装 APP"));
        LinearLayout installOptions = new LinearLayout(this);
        installOptions.setOrientation(LinearLayout.HORIZONTAL);
        installOptions.addView(buildInstallOption(R.drawable.ic_download, "直接安装", "已签名的 APP",
                v -> pickApk("home")));
        installOptions.addView(buildInstallOption(R.drawable.ic_shield_check, "签名安装", "自己签名后安装",
                v -> goPage("sign")));
        installCard.addView(installOptions, lpTop(MATCH, WRAP, 2));
        body.addView(installCard);

        // 快捷操作
        TextView quickTitle = Ui.text(this, "快捷操作", 20f, Ui.TXT1, true);
        quickTitle.setPadding(dp(12), dp(8), dp(12), dp(0));
        body.addView(quickTitle);
        LinearLayout quickRow = new LinearLayout(this);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        quickRow.addView(Ui.quickTile(this, R.drawable.ic_terminal, "终端", v -> goPage("terminal")));
        quickRow.addView(Ui.quickTile(this, R.drawable.ic_doc, "日志", v -> goPage("log")));
        quickRow.addView(Ui.quickTile(this, R.drawable.ic_play, "教程", v -> goPage("guide")));
        quickRow.addView(Ui.quickTile(this, R.drawable.ic_block_apps, "禁用应用",
                v -> goPage("apps")));
        body.addView(quickRow, lpTop(MATCH, WRAP, 2));

        LinearLayout quickRow2 = new LinearLayout(this);
        quickRow2.setOrientation(LinearLayout.HORIZONTAL);
        quickRow2.addView(Ui.quickTile(this, R.drawable.ic_hide_blocks, "去黑块",
                v -> runShortcut("去黑块", CMD_HIDE_BARS)));
        quickRow2.addView(Ui.quickTile(this, R.drawable.ic_hide_bars, "隐藏空调",
                v -> runShortcut("隐藏空调栏", CMD_HIDE_AC)));
        quickRow2.addView(Ui.quickTile(this, R.drawable.ic_hide_status, "隐藏状态",
                v -> runShortcut("隐藏状态栏", CMD_HIDE_STATUS)));
        quickRow2.addView(Ui.quickTile(this, R.drawable.ic_restore_screen, "恢复界面",
                v -> runShortcut("恢复界面布局", CMD_RESTORE_BARS)));
        body.addView(quickRow2, lpTop(MATCH, WRAP, 2));

        return sv;
    }

    private void setLed(boolean online) {
        if (connLed == null) return;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(online ? 0xFF2AA866 : 0xFFC3CAD6);
        connLed.setBackground(g);
    }

    // ---------- 签名页 ----------

    private View buildSignPage() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(2), dp(2), dp(2), dp(26));
        sv.addView(body, new ScrollView.LayoutParams(MATCH, WRAP));

        TextView intro = Ui.paragraph(this,
                "先选择签名平台，再选择安装包；同一辆车会记住上次选择的平台，签名完成后直接安装到车机。",
                13f, Ui.TXT3);
        intro.setPadding(dp(12), dp(6), dp(12), dp(2));
        body.addView(intro);

        Ui.NeuPanel card = Ui.raisedCard(this);
        card.addView(cardHeader(R.drawable.ic_shield_check, "签名安装"));

        Ui.NeuPanel platformRow = new Ui.NeuPanel(this, Ui.Style.INSET, 14, 4);
        platformRow.setBoxPadding(12, 9, 12, 9);
        platformRow.setOrientation(LinearLayout.HORIZONTAL);
        platformRow.setGravity(Gravity.CENTER_VERTICAL);
        platformRow.setClickable(true);
        platformRow.setFocusable(true);
        platformRow.setOnClickListener(v -> openSignPlatformPicker());
        platformRow.addView(Ui.text(this, "签名平台", 13f, Ui.TXT2, false), lpW(1f));
        tvSignPlatform = Ui.text(this, "请选择", 13f, Ui.ACCENT, true);
        platformRow.addView(tvSignPlatform);
        ImageView pchev = Ui.icon(this, R.drawable.ic_chevron_right, 16, Ui.TXT3);
        LinearLayout.LayoutParams pchevLp = new LinearLayout.LayoutParams(dp(16), dp(16));
        pchevLp.leftMargin = dp(2);
        platformRow.addView(pchev, pchevLp);
        card.addView(platformRow, lpTop(MATCH, WRAP, 8));

        signApkDetail = new LinearLayout(this);
        signApkDetail.setOrientation(LinearLayout.VERTICAL);
        signApkDetail.setVisibility(View.GONE);
        tvSignApkName = Ui.text(this, "", 14f, Ui.TXT1, true);
        tvSignApkMeta = Ui.text(this, "", 12.5f, Ui.TXT2, false);
        tvSignApkMeta.setLineSpacing(dp(2), 1f);
        signApkDetail.addView(tvSignApkName);
        signApkDetail.addView(tvSignApkMeta, lpTop(MATCH, WRAP, 4));
        card.addView(signApkDetail, lpTop(MATCH, WRAP, 8));

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        btnSignPick = Ui.button(this, "选择", Ui.Style.RAISED);
        btnSignPick.setOnClickListener(v -> pickApk("sign"));
        actionRow.addView(btnSignPick, lpW(1f));
        btnSignAction = Ui.button(this, "签名", Ui.Style.PRIMARY);
        btnSignAction.setEnabled(false);
        btnSignAction.setOnClickListener(v -> {
            if (signedFile == null) startSign();
            else installSignedApk();
        });
        actionRow.addView(btnSignAction, lpW(1f));
        card.addView(actionRow, lpTop(MATCH, WRAP, 6));

        signProgressBox = new LinearLayout(this);
        signProgressBox.setOrientation(LinearLayout.VERTICAL);
        signProgressBox.setVisibility(View.GONE);
        signProgressBar = new Ui.NeuProgress(this);
        tvSignProgressText = Ui.text(this, "", 12.5f, Ui.TXT3, false);
        tvSignProgressText.setLineSpacing(dp(2), 1f);
        signProgressBox.addView(signProgressBar, lp(MATCH, dp(16)));
        signProgressBox.addView(tvSignProgressText, lpTop(MATCH, WRAP, 3));
        signInstallLog = buildInstallLogView();
        signProgressBox.addView(signInstallLog, lpTop(MATCH, WRAP, 4));
        card.addView(signProgressBox, lpTop(MATCH, WRAP, 4));

        btnSignLaunchApp = Ui.button(this, "启动应用", Ui.Style.RAISED);
        btnSignLaunchApp.setVisibility(View.GONE);
        btnSignLaunchApp.setOnClickListener(v ->
                launchApp(signApkPkg, signLaunchBox, tvSignLaunchCmd, tvSignLaunchOut));
        card.addView(btnSignLaunchApp);

        signLaunchBox = new LinearLayout(this);
        signLaunchBox.setOrientation(LinearLayout.VERTICAL);
        signLaunchBox.setBackground(new Ui.NeuDrawable(this, Ui.Style.INSET, 14, 4));
        signLaunchBox.setPadding(dp(16), dp(12), dp(16), dp(12));
        tvSignLaunchCmd = mono("", Ui.TXT1);
        tvSignLaunchOut = mono("", Ui.TXT3);
        signLaunchBox.addView(tvSignLaunchCmd);
        signLaunchBox.addView(tvSignLaunchOut, lpTop(WRAP, WRAP, 2));
        signLaunchBox.setVisibility(View.GONE);
        card.addView(signLaunchBox, lpTop(MATCH, WRAP, 4));

        body.addView(card);
        return sv;
    }

    private void openSignPlatformPicker() {
        Ui.Sheet dialog = new Ui.Sheet(this, "选择签名平台",
                "选择与车机对应的平台；选「自定义」可手动填写证书序列号。");
        for (int i = 0; i < Platform.SIGN_ALL.length; i++) {
            final int idx = i;
            final Platform p = Platform.SIGN_ALL[i];
            boolean selected = idx == signPlatformIndex;
            if (p == Platform.CUSTOM) {
                Ui.NeuPanel panel = new Ui.NeuPanel(this,
                        selected ? Ui.Style.SELECTED : Ui.Style.INSET, 14, 4);
                panel.setBoxPadding(12, 10, 12, 10);
                panel.setOrientation(LinearLayout.VERTICAL);
                panel.addView(Ui.text(this, "自定义", 14f, selected ? Ui.ACCENT : Ui.TXT1, true));
                panel.addView(Ui.paragraph(this, "自行填写 1-32 位十六进制证书序列号", 12f, Ui.TXT2),
                        lpTop(MATCH, WRAP, 3));
                EditText et = Ui.input(this, "例如 ddb66eefd98476f3",
                        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
                if (!customSerial.isEmpty()) et.setText(customSerial);
                panel.addView(et, lpTop(MATCH, WRAP, 4));
                Ui.NeuButton apply = Ui.button(this, "使用自定义平台", Ui.Style.PRIMARY);
                apply.setOnClickListener(v -> {
                    String serial = et.getText().toString().trim().toLowerCase(Locale.US);
                    if (!serial.matches("[0-9a-f]{1,32}")) {
                        toast("请填写 1-32 位十六进制证书序列号");
                        return;
                    }
                    customSerial = serial;
                    applySignPlatform(idx);
                    dialog.dismiss();
                });
                panel.addView(apply, lpTop(MATCH, WRAP, 2));
                dialog.body.addView(panel, lpTop(MATCH, WRAP, 4));
            } else {
                Ui.NeuPanel row = new Ui.NeuPanel(this,
                        selected ? Ui.Style.SELECTED : Ui.Style.INSET, 14, 4);
                row.setBoxPadding(12, 10, 12, 10);
                row.setOrientation(LinearLayout.VERTICAL);
                row.addView(Ui.text(this, p.name, 14f, selected ? Ui.ACCENT : Ui.TXT1, true));
                row.addView(Ui.paragraph(this, p.models, 12f, Ui.TXT2), lpTop(MATCH, WRAP, 3));
                row.setClickable(true);
                row.setFocusable(true);
                row.setOnClickListener(v -> {
                    if (idx != signPlatformIndex) applySignPlatform(idx);
                    dialog.dismiss();
                });
                dialog.body.addView(row, lpTop(MATCH, WRAP, 2));
            }
        }
        dialog.show();
    }

    private void applySignPlatform(int idx) {
        if (idx < 0 || idx >= Platform.SIGN_ALL.length) return;
        signPlatformIndex = idx;
        rememberSignPlatformForCurrentCar();
        resetSign();
    }

    /** 按当前连接的车机读取上次选过的签名平台；同一辆车无需重复选择 */
    private void restoreRememberedPlatformForCurrentCar() {
        String carKey = currentCarKey();
        signPlatformIndex = -1;
        customSerial = "";
        if (!carKey.isEmpty()) {
            String prefKey = platformPrefKey(carKey);
            SharedPreferences sp = getSharedPreferences(PREF, MODE_PRIVATE);
            String id = sp.getString(prefKey, "");
            for (int i = 0; i < Platform.SIGN_ALL.length; i++) {
                if (Platform.SIGN_ALL[i].id.equals(id)) {
                    signPlatformIndex = i;
                    if (Platform.SIGN_ALL[i] == Platform.CUSTOM) {
                        customSerial = sp.getString(prefKey + "_serial", "");
                    }
                    break;
                }
            }
        }
        renderSign();
    }

    private void rememberSignPlatformForCurrentCar() {
        if (signPlatformIndex < 0 || signPlatformIndex >= Platform.SIGN_ALL.length) return;
        String carKey = currentCarKey();
        if (carKey.isEmpty()) return;
        String prefKey = platformPrefKey(carKey);
        SharedPreferences.Editor editor = getSharedPreferences(PREF, MODE_PRIVATE).edit();
        Platform selected = Platform.SIGN_ALL[signPlatformIndex];
        editor.putString(prefKey, selected.id);
        if (selected == Platform.CUSTOM) {
            editor.putString(prefKey + "_serial", customSerial);
        } else {
            editor.remove(prefKey + "_serial");
        }
        editor.apply();
    }

    private String platformPrefKey(String carKey) {
        return KEY_SIGN_PLATFORM_PREFIX + Integer.toHexString(carKey.hashCode());
    }

    private String currentCarKey() {
        if (adbManager == null || !adbManager.isConnected()) return "";
        String key = adbManager.currentCarKey();
        return key == null ? "" : key;
    }

    // ---------- 终端页 ----------

    private View buildTerminalPage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(2), dp(2), dp(2), dp(8));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(12), dp(4), dp(12), dp(2));
        tvTerminalSub = Ui.text(this, "ADB 命令 · 等待连接车机", 12.5f, Ui.TXT3, false);
        head.addView(tvTerminalSub, lpW(1f));
        btnTerminalMode = Ui.smallButton(this, "切到 Shell", Ui.Style.RAISED);
        btnTerminalMode.setOnClickListener(v -> toggleTerminalMode());
        head.addView(btnTerminalMode);
        page.addView(head, lpTop(MATCH, WRAP, 2));

        Ui.NeuPanel termCard = new Ui.NeuPanel(this, Ui.Style.RAISED, 20, 10);
        termCard.setBoxPadding(6, 6, 6, 6);
        termCard.setLayoutParams(new LinearLayout.LayoutParams(MATCH, 0, 1f));
        svTerminal = new ScrollView(this);
        svTerminal.setFillViewport(true);
        svTerminal.setVerticalScrollBarEnabled(false);
        svTerminal.setBackground(new Ui.NeuDrawable(this, Ui.Style.INSET, 14, 4));
        svTerminal.setPadding(dp(16), dp(16), dp(16), dp(16));
        tvTerminal = mono("", Ui.TXT1, 12.5f);
        tvTerminal.setTextIsSelectable(true);
        tvTerminal.setLineSpacing(dp(3), 1f);
        svTerminal.addView(tvTerminal, new ScrollView.LayoutParams(MATCH, WRAP));
        termCard.addView(svTerminal, new LinearLayout.LayoutParams(MATCH, 0, 1f));
        page.addView(termCard);

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        etTerminal = Ui.input(this, "输入 ADB 命令",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        etTerminal.setSingleLine(true);
        etTerminal.setImeOptions(EditorInfo.IME_ACTION_SEND);
        etTerminal.setOnEditorActionListener((v, actionId, event) -> {
            sendTerminalCommand();
            return true;
        });
        inputRow.addView(etTerminal, lpW(1f));
        Ui.NeuButton send = Ui.button(this, "发送", Ui.Style.PRIMARY);
        send.setOnClickListener(v -> sendTerminalCommand());
        inputRow.addView(send);
        page.addView(inputRow);

        HorizontalScrollView chipsScroll = new HorizontalScrollView(this);
        chipsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout quickChips = new LinearLayout(this);
        quickChips.setOrientation(LinearLayout.HORIZONTAL);
        quickChips.setPadding(dp(4), dp(0), dp(4), dp(4));
        addTerminalChip(quickChips, "去黑块", () -> runShortcut("去黑块", CMD_HIDE_BARS));
        addTerminalChip(quickChips, "隐藏空调", () -> runShortcut("隐藏空调栏", CMD_HIDE_AC));
        addTerminalChip(quickChips, "隐藏状态", () -> runShortcut("隐藏状态栏", CMD_HIDE_STATUS));
        addTerminalChip(quickChips, "隐藏导航", () -> runShortcut("隐藏导航栏", CMD_HIDE_NAV));
        addTerminalChip(quickChips, "恢复界面", () -> runShortcut("恢复界面布局", CMD_RESTORE_BARS));
        addTerminalChip(quickChips, "help", () -> sendCommand("help"));
        addTerminalChip(quickChips, "pm list packages", () -> sendCommand("pm list packages"));
        addTerminalChip(quickChips, "df -h", () -> sendCommand("df -h"));
        addTerminalChip(quickChips, "ls /sdcard", () -> sendCommand("ls /sdcard"));
        addTerminalChip(quickChips, "清空", () -> {
            if (tvTerminal != null) tvTerminal.setText("");
        });
        chipsScroll.addView(quickChips);
        page.addView(chipsScroll);

        return page;
    }

    private void addTerminalChip(LinearLayout parent, String text, Runnable action) {
        Ui.NeuButton chip = new Ui.NeuButton(this, text, Ui.Style.RAISED, 12, 5, 10, 7, 12f, false);
        chip.setOnClickListener(v -> action.run());
        parent.addView(chip, new LinearLayout.LayoutParams(WRAP, WRAP));
    }

    // ---------- 快捷指令 ----------

    private void runShortcut(String label, String... commands) {
        if (adbManager == null || !adbManager.isConnected()) {
            toast("请先连接车机");
            appendLog("warn", "快捷指令需要先连接车机：" + label);
            return;
        }
        if (terminal == null) {
            ensureTerminal();
            if (terminal == null) return;
        }
        for (String cmd : commands) sendCommand(cmd);
        appendLog("执行快捷指令：" + label);
        toast("已执行：" + label);
    }

    // ---------- 日志页 ----------

    private View buildLogPage() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(2), dp(2), dp(2), dp(26));
        sv.addView(body, new ScrollView.LayoutParams(MATCH, WRAP));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(12), dp(6), dp(12), dp(2));
        tvLogCount = Ui.text(this, "共 0 条", 13f, Ui.TXT3, false);
        head.addView(tvLogCount, lpW(1f));
        Ui.NeuButton share = Ui.smallButton(this, "分享", Ui.Style.RAISED);
        share.setOnClickListener(v -> openShareSheet());
        head.addView(share);
        Ui.NeuButton clear = Ui.smallButton(this, "清空", Ui.Style.RAISED);
        clear.setOnClickListener(v -> {
            logs.clear();
            renderLogs();
            toast("日志已清空");
        });
        head.addView(clear);
        body.addView(head);

        TextView hint = Ui.paragraph(this, "诊断日志仅保存在本机。可复制内容或分享诊断文件。", 12.5f, Ui.TXT3);
        hint.setPadding(dp(12), dp(0), dp(12), dp(4));
        body.addView(hint);

        Ui.NeuPanel card = Ui.raisedCard(this);
        card.setBoxPadding(14, 4, 14, 4);
        logList = new LinearLayout(this);
        logList.setOrientation(LinearLayout.VERTICAL);
        card.addView(logList);
        body.addView(card);
        return sv;
    }

    // ---------- 教程页 ----------

    private View buildGuidePage() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(2), dp(2), dp(2), dp(26));
        sv.addView(body, new ScrollView.LayoutParams(MATCH, WRAP));

        TextView intro = Ui.paragraph(this, "从连接到排查，几步完成安装。", 13f, Ui.TXT3);
        intro.setPadding(dp(12), dp(6), dp(12), dp(2));
        body.addView(intro);

        for (int i = 0; i < GUIDE_STEPS.length; i++) {
            Ui.NeuPanel card = Ui.raisedCard(this);
            card.setBoxPadding(14, 12, 14, 12);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(Ui.indexBadge(this, String.valueOf(i + 1)));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(Ui.text(this, GUIDE_STEPS[i][0], 15f, Ui.TXT1, true));
            TextView desc = Ui.paragraph(this, GUIDE_STEPS[i][1], 12.5f, Ui.TXT2);
            col.addView(desc, lpTop(MATCH, WRAP, 4));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            clp.leftMargin = dp(12);
            row.addView(col, clp);
            card.addView(row);
            body.addView(card);
        }
        return sv;
    }

    // ---------- 关于页 ----------

    private View buildAboutPage() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(2), dp(2), dp(2), dp(26));
        sv.addView(body, new ScrollView.LayoutParams(MATCH, WRAP));

        Ui.NeuPanel factsCard = Ui.raisedCard(this);
        factsCard.addView(cardHeader(R.drawable.ic_info, "应用信息"));
        aboutFacts = new LinearLayout(this);
        aboutFacts.setOrientation(LinearLayout.VERTICAL);
        factsCard.addView(aboutFacts, lpTop(MATCH, WRAP, 2));
        body.addView(factsCard);

        Ui.NeuPanel platCard = Ui.raisedCard(this);
        platCard.addView(cardHeader(R.drawable.ic_grid, "支持的车机平台"));
        aboutPlats = new LinearLayout(this);
        aboutPlats.setOrientation(LinearLayout.VERTICAL);
        platCard.addView(aboutPlats, lpTop(MATCH, WRAP, 2));
        body.addView(platCard);

        Ui.NeuButton disclaimer = Ui.button(this, "免责声明与风险提示", Ui.Style.RAISED);
        disclaimer.setOnClickListener(v -> showDisclaimerSheet());
        body.addView(disclaimer);

        TextView footer = Ui.text(this, "岁岁长安工具箱 · 本地工具", 12f, Ui.TXT3, false);
        footer.setGravity(Gravity.CENTER);
        body.addView(footer, lpTop(MATCH, WRAP, 4));
        return sv;
    }

    private void renderAbout() {
        if (aboutFacts == null || aboutPlats == null) return;
        aboutFacts.removeAllViews();
        addFact("应用名称", getString(R.string.app_name), null, null);
        addFact("版本", appVersion(), null, null);
        addFact("包名", getPackageName(), null, null);
        addFact("开源项目", "diplay-toolbox", "打开链接", v -> openProjectUrl());
        final int crashCount = CrashLog.count(this);
        addFact("崩溃日志",
                crashCount == 0 ? "无记录" : crashCount + " 份",
                crashCount == 0 ? null : "复制最近一份",
                crashCount == 0 ? null : v -> copyLatestCrash());

        aboutPlats.removeAllViews();
        for (int i = 0; i < Platform.ALL.length; i++) {
            Platform p = Platform.ALL[i];
            if (i > 0) aboutPlats.addView(Ui.divider(this));
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(2), dp(10), dp(2), dp(10));
            box.addView(Ui.text(this, p.name, 14f, Ui.TXT1, true));
            TextView models = Ui.paragraph(this, p.models, 12.5f, Ui.TXT2);
            box.addView(models, lpTop(MATCH, WRAP, 3));
            aboutPlats.addView(box);
        }
    }

    private void addFact(String name, String value, String extra, View.OnClickListener listener) {
        if (aboutFacts.getChildCount() > 0) aboutFacts.addView(Ui.divider(this));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(2), dp(11), dp(2), dp(11));
        row.addView(Ui.text(this, name, 13f, Ui.TXT2, false), lpW(1f));
        row.addView(Ui.text(this, value, 13f, Ui.TXT1, true));
        if (extra != null) {
            TextView ex = Ui.text(this, extra, 12.5f, Ui.ACCENT, true);
            ex.setPadding(dp(10), dp(4), 0, dp(4));
            ex.setOnClickListener(listener);
            row.addView(ex);
        }
        aboutFacts.addView(row);
    }

    // ---------- 公告条 / 更新条 ----------

    private void checkUpdateQuietly() {
        if (UPDATE_URL.isEmpty()) return;
        if (updateCheckStarted) return;
        updateCheckStarted = true;
        final int localCode;
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            localCode = pi.versionCode;
        } catch (Throwable t) {
            return;
        }
        submitWorker(() -> {
            String text = null;
            HttpURLConnection conn = null;
            try {
                URL url = new URL(UPDATE_URL);
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                conn.setRequestProperty("User-Agent", "icar-toolbox");
                conn.setInstanceFollowRedirects(true);
                if (conn.getResponseCode() / 100 != 2) return;
                try (InputStream in = conn.getInputStream()) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    int total = 0;
                    while ((n = in.read(buf)) > 0) {
                        total += n;
                        if (total > 256 * 1024) break;
                        out.write(buf, 0, n);
                    }
                    text = out.toString("UTF-8");
                }
            } catch (Throwable ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
            if (text == null || text.trim().isEmpty()) return;
            final JSONObject info;
            try {
                info = new JSONObject(text);
            } catch (Throwable t) {
                return;
            }
            postUi(() -> {
                if (destroyed) return;
                int remoteCode = info.optInt("code", 0);
                String url = info.optString("url", "").trim();
                if (remoteCode > localCode && url.startsWith("http")
                        && getSharedPreferences(PREF, MODE_PRIVATE)
                        .getInt(KEY_UPDATE_SKIP_CODE, 0) < remoteCode) {
                    showUpdateBar(info);
                }
                showNoticeBar(info);
            });
        });
    }

    private void showUpdateBar(final JSONObject info) {
        if (bannerStack == null) return;
        if (bannerStack.findViewWithTag("update_bar") != null) return;
        final int code = info.optInt("code", 0);
        final String url = info.optString("url", "").trim();
        if (!url.startsWith("http")) return;
        String version = info.optString("version", "").trim();
        String note = info.optString("note", info.optString("desc", "")).trim();
        String codeText = info.optString("code_text", "").trim();
        if (note.isEmpty()) note = "点击前往下载新版本";
        if (!codeText.isEmpty()) note = note + " · " + codeText;

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setTag("update_bar");
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF2E7DFF, 0xFF1B5FD9});
        bg.setCornerRadius(dp(16));
        bar.setBackground(bg);
        bar.setPadding(dp(14), dp(10), dp(6), dp(10));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(Ui.text(this, "有新版本 v" + version, 13.5f, Ui.WHITE, true));
        TextView desc = Ui.text(this, note, 11.5f, 0xD9FFFFFF, false);
        desc.setLineSpacing(dp(2), 1f);
        desc.setMaxLines(2);
        desc.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(desc, lpTop(MATCH, WRAP, 3));
        bar.addView(texts, lpW(1f));

        TextView go = pill("去下载", Ui.WHITE, 0xFF1B5FD9, 0xFFDCE6FC);
        go.setOnClickListener(v -> openExternal(url));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(WRAP, WRAP);
        glp.leftMargin = dp(8);
        bar.addView(go, glp);

        TextView close = Ui.text(this, "✕", 14f, 0xCCFFFFFF, false);
        close.setPadding(dp(10), dp(7), dp(5), dp(7));
        close.setOnClickListener(v -> {
            getSharedPreferences(PREF, MODE_PRIVATE).edit()
                    .putInt(KEY_UPDATE_SKIP_CODE, code).apply();
            removeBanner(bar);
        });
        bar.addView(close);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.leftMargin = dp(10);
        lp.rightMargin = dp(10);
        lp.topMargin = dp(4);
        lp.bottomMargin = dp(4);
        bannerStack.addView(bar, 0, lp);
        bannerStack.setVisibility(View.VISIBLE);
    }

    private void showNoticeBar(final JSONObject info) {
        if (bannerStack == null) return;
        final String notice = info.optString("notice", "").trim();
        if (notice.isEmpty()) return;
        final int hash = notice.hashCode();
        if (getSharedPreferences(PREF, MODE_PRIVATE).getInt(KEY_NOTICE_HASH, 0) == hash) return;
        if (bannerStack.findViewWithTag("notice_bar") != null) return;
        final String url = info.optString("notice_url", "").trim();
        String btnText = info.optString("notice_btn", "").trim();
        if (btnText.isEmpty()) btnText = "查看";

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setTag("notice_bar");
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(14));
        bg.setColor(0xFFFFF4E5);
        bg.setStroke(dp(1), 0xFFE8C48E);
        bar.setBackground(bg);
        bar.setPadding(dp(12), dp(10), dp(6), dp(10));

        TextView label = Ui.text(this, "公告", 12f, Ui.WARN, true);
        label.setPadding(0, 0, dp(7), 0);
        bar.addView(label);

        TextView t = Ui.text(this, notice, 12f, Ui.TXT1, false);
        t.setLineSpacing(dp(2), 1f);
        t.setMaxLines(4);
        t.setEllipsize(TextUtils.TruncateAt.END);
        bar.addView(t, lpW(1f));

        if (url.startsWith("http")) {
            TextView go = pill(btnText, Ui.WHITE, Ui.ACCENT, 0xFFBFD0FB);
            go.setOnClickListener(v -> openExternal(url));
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(WRAP, WRAP);
            glp.leftMargin = dp(8);
            bar.addView(go, glp);
        }

        TextView close = Ui.text(this, "✕", 14f, Ui.TXT2, false);
        close.setPadding(dp(10), dp(7), dp(5), dp(7));
        close.setOnClickListener(v -> {
            getSharedPreferences(PREF, MODE_PRIVATE).edit()
                    .putInt(KEY_NOTICE_HASH, hash).apply();
            removeBanner(bar);
        });
        bar.addView(close);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.leftMargin = dp(10);
        lp.rightMargin = dp(10);
        lp.topMargin = dp(4);
        lp.bottomMargin = dp(4);
        bannerStack.addView(bar, lp);
        bannerStack.setVisibility(View.VISIBLE);
    }

    private TextView pill(String text, int bgColor, int textColor, int strokeColor) {
        TextView go = new TextView(this);
        go.setText(text);
        go.setTextSize(12.5f);
        go.setTextColor(textColor);
        go.setTypeface(Typeface.DEFAULT_BOLD);
        go.setGravity(Gravity.CENTER);
        go.setPadding(dp(11), dp(7), dp(11), dp(7));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(10));
        bg.setColor(bgColor);
        if (strokeColor != 0) bg.setStroke(dp(1), strokeColor);
        go.setBackground(bg);
        go.setClickable(true);
        return go;
    }

    private void removeBanner(View bar) {
        if (bannerStack == null || bar == null) return;
        bannerStack.removeView(bar);
        if (bannerStack.getChildCount() == 0) bannerStack.setVisibility(View.GONE);
    }

    private void openExternal(String url) {
        if (url == null || !url.startsWith("http")) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            toast("打不开链接");
        }
    }

    private void showDisclaimerGate() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);

        ScrollView outer = new ScrollView(this);
        outer.setFillViewport(true);
        outer.setVerticalScrollBarEnabled(false);
        outer.setPadding(dp(6), dp(6), dp(6), dp(6));

        FrameLayout holder = new FrameLayout(this);
        holder.setLayoutParams(new ScrollView.LayoutParams(MATCH, WRAP));

        Ui.NeuPanel card = new Ui.NeuPanel(this, Ui.Style.RAISED, 26, 14);
        card.setBoxPadding(18, 16, 18, 14);
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(MATCH, WRAP);
        cardLp.gravity = Gravity.CENTER;
        holder.addView(card, cardLp);

        card.addView(Ui.text(this, "免责声明与风险提示", 20f, Ui.TXT1, true));
        TextView sub = Ui.text(this, "请完整阅读以下内容，输入「我同意」后方可进入。", 12.5f, Ui.TXT3, false);
        card.addView(sub, lpTop(MATCH, WRAP, 5));

        Ui.MaxHeightScrollView bodyScroll = new Ui.MaxHeightScrollView(this, 0.50f);
        bodyScroll.setVerticalScrollBarEnabled(false);
        LinearLayout bodyBox = new LinearLayout(this);
        bodyBox.setOrientation(LinearLayout.VERTICAL);
        bodyBox.setPadding(dp(2), dp(8), dp(2), dp(2));
        bodyBox.addView(buildDisclaimerContent());
        bodyScroll.addView(bodyBox, new ScrollView.LayoutParams(MATCH, WRAP));
        card.addView(bodyScroll, lpTop(MATCH, WRAP, 2));

        final EditText input = Ui.input(this, "请输入「我同意」以继续",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        card.addView(input, lpTop(MATCH, WRAP, 6));

        final Ui.NeuButton enter = Ui.button(this, "进 入", Ui.Style.PRIMARY);
        enter.setEnabled(false);
        enter.setOnClickListener(v -> {
            if (!"我同意".equals(input.getText().toString().trim())) return;
            getSharedPreferences(PREF, MODE_PRIVATE).edit()
                    .putBoolean(KEY_DISCLAIMER_ACK, true).apply();
            dialog.dismiss();
            appendLog("已确认免责声明与风险提示");
        });
        card.addView(enter, lpTop(MATCH, WRAP, 4));

        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                enter.setEnabled("我同意".equals(s.toString().trim()));
            }
        });
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (enter.isEnabled()) enter.performClick();
            return true;
        });

        outer.addView(holder);
        dialog.setContentView(outer);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.35f);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.setOnShowListener(d -> {
            Window win = dialog.getWindow();
            if (win != null) {
                win.setLayout(MATCH, MATCH);
                win.getDecorView().setPadding(0, 0, 0, 0);
            }
        });
        dialog.show();
    }

    private LinearLayout buildDisclaimerContent() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutParams(new LinearLayout.LayoutParams(MATCH, WRAP));
        box.setPadding(dp(2), dp(4), dp(2), dp(4));

        String raw = getString(R.string.app_disclaimer).trim();
        String[] blocks = raw.split("\\n\\n");
        for (int i = 0; i < blocks.length; i++) {
            String block = blocks[i].trim();
            if (block.isEmpty()) continue;
            boolean hasHeading = block.startsWith("【") && block.indexOf('\n') > 0;
            if (hasHeading) {
                int nl = block.indexOf('\n');
                String heading = block.substring(0, nl).trim();
                String rest = block.substring(nl + 1).trim();
                if (heading.contains("风险提示")) {
                    LinearLayout warn = new LinearLayout(this);
                    warn.setOrientation(LinearLayout.VERTICAL);
                    GradientDrawable g = new GradientDrawable();
                    g.setColor(0xFFF5E9D8);
                    g.setCornerRadius(dp(14));
                    g.setStroke(dp(1), 0xFFE5D0B3);
                    warn.setBackground(g);
                    warn.setPadding(dp(12), dp(10), dp(12), dp(11));
                    warn.addView(Ui.text(this, heading, 13.5f, Ui.WARN, true));
                    TextView body = Ui.paragraph(this, rest, 13f, 0xFF5F4A2C);
                    body.setLineSpacing(dp(4), 1f);
                    warn.addView(body, lpTop(MATCH, WRAP, 4));
                    box.addView(warn, lpTop(MATCH, WRAP, i == 0 ? 0 : 8));
                } else {
                    TextView h = Ui.text(this, heading, 13.5f, Ui.TXT1, true);
                    TextView body = Ui.paragraph(this, rest, 13f, Ui.TXT2);
                    body.setLineSpacing(dp(4), 1f);
                    box.addView(h, lpTop(MATCH, WRAP, i == 0 ? 0 : 12));
                    box.addView(body, lpTop(MATCH, WRAP, 4));
                }
            } else {
                TextView p = Ui.paragraph(this, block, 13f, Ui.TXT2);
                p.setLineSpacing(dp(4), 1f);
                box.addView(p, lpTop(MATCH, WRAP, i == 0 ? 0 : 10));
            }
        }
        return box;
    }

    private void showDisclaimerSheet() {
        Ui.Sheet s = new Ui.Sheet(this, "免责声明与风险提示", null);
        s.body.addView(buildDisclaimerContent(), lpTop(MATCH, WRAP, 6));
        s.addAction("我知道了", true, v -> s.dismiss());
        s.show();
    }

    // ==================== 渲染 ====================

    private void renderAll() {
        renderConnection();
        renderDeps();
        renderSign();
        renderShellPwd();
        renderLogs();
        renderAbout();
    }

    private void renderConnection() {
        boolean online = adbManager != null && adbManager.isConnected();
        boolean reconnecting = !online && adbManager != null && adbManager.isReconnecting();
        setLed(online);
        String name = connectedDeviceName.isEmpty() ? "车机" : connectedDeviceName;
        String shortName = shortenName(name);
        if (online) {
            connTitle.setText("已连接");
            connTitle.setTextColor(Ui.OK);
            connSub.setVisibility(View.GONE);
            connText.setText(shortName);
            connAction.setText("切换设备");
            connBtns.setVisibility(View.GONE);
            connPwdRow.setVisibility(View.GONE);
            chipConn.setText("已连接");
            chipConn.setTextColor(Ui.OK);
            chipDevice.setText(shortName);
            chipDevice.setTextColor(Ui.ACCENT);
        } else {
            connTitle.setText("连接车机");
            connTitle.setTextColor(Ui.TXT1);
            connSub.setVisibility(View.VISIBLE);
            connSub.setText(reconnecting ? "连接中断，正在自动重连…" : "USB OTG / 无线 ADB");
            connText.setText(reconnecting ? "正在自动重连…" : "未连接车机");
            connAction.setText(reconnecting ? "重连中" : "去连接");
            connBtns.setVisibility(View.VISIBLE);
            connPwdRow.setVisibility(View.VISIBLE);
            chipConn.setText(reconnecting ? "重连中" : "未连接");
            chipConn.setTextColor(Ui.TXT2);
            chipDevice.setText(reconnecting ? "自动重连" : "等待连接");
            chipDevice.setTextColor(Ui.TXT2);
        }
        if (tvTerminalSub != null) {
            String termMode = (terminal != null && terminal.mode() == AdbTerminal.Mode.SHELL)
                    ? "交互式 shell" : "ADB 命令";
            tvTerminalSub.setText(online
                    ? termMode + " · " + shortName
                    : termMode + (reconnecting ? " · 自动重连中" : " · 等待连接车机"));
        }
    }

    private static String shortenName(String name) {
        if (name == null || name.isEmpty()) return "车机";
        if (name.length() <= 9) return name;
        return name.substring(0, 8).trim() + "…";
    }

    private String installDepText() {
        boolean connected = adbManager != null && adbManager.isConnected();
        List<String> missing = new ArrayList<>();
        if (!connected) missing.add("连接车机");
        if (localApk == null) missing.add("选择安装包");
        if (missing.isEmpty()) {
            return "依赖已满足：" + (connectedDeviceName.isEmpty() ? "车机" : connectedDeviceName) + " · 可直接安装";
        }
        StringBuilder sb = new StringBuilder("依赖：需要");
        for (int i = 0; i < missing.size(); i++) {
            if (i > 0) sb.append(" · ");
            sb.append(missing.get(i));
        }
        return sb.toString();
    }

    private void renderDeps() {
        if (directDep != null) applyDep(directDep, installDepText());
    }

    private void applyDep(TextView view, String text) {
        if (view == null) return;
        view.setText(text);
        boolean ready = text.startsWith("依赖已满足");
        view.setTextColor(ready ? Ui.OK : Ui.TXT3);
    }

    private void renderSign() {
        if (signApkDetail == null) return;
        boolean has = signApk != null;
        boolean platformSelected = signPlatformIndex >= 0 && signPlatformIndex < Platform.SIGN_ALL.length;
        signApkDetail.setVisibility(has ? View.VISIBLE : View.GONE);
        btnSignPick.setText(has ? "重选" : "选择");
        btnSignPick.setEnabled(platformSelected);
        if (has) {
            tvSignApkName.setText(signApk.getName());
            tvSignApkMeta.setText("包名 " + signApkPkg + "\n版本 " + signApkVersion
                    + "    大小 " + formatSize(signApkSize));
        }
        btnSignAction.setText(signedFile == null ? "签名" : "安装");
        btnSignAction.setEnabled(has && platformSelected);
        tvSignPlatform.setText(platformSelected
                ? Platform.SIGN_ALL[signPlatformIndex].name : "请选择");
        tvSignPlatform.setTextColor(Ui.ACCENT);
    }

    private void renderShellPwd() {
        if (tvShellPwdValue == null) return;
        boolean isDefault = adbManager == null || adbManager.isDefaultShellPassword();
        tvShellPwdValue.setText(isDefault ? "默认" : "已自定义");
    }

    private void renderLogs() {
        if (tvLogCount == null || logList == null) return;
        tvLogCount.setText("共 " + logs.size() + " 条");
        logList.removeAllViews();
        if (logs.isEmpty()) {
            TextView empty = Ui.text(this, "暂无日志记录", 13f, Ui.TXT3, false);
            empty.setPadding(dp(2), dp(14), dp(2), dp(14));
            logList.addView(empty);
            return;
        }
        synchronized (logs) {
            boolean first = true;
            for (LogItem item : logs) {
                if (!first) logList.addView(Ui.divider(this));
                first = false;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp(2), dp(9), dp(2), dp(9));
                row.addView(Ui.text(this, item.time, 11f, Ui.TXT3, false));
                TextView text = Ui.text(this, item.text, 13f, colorOfLevel(item.level), false);
                text.setLineSpacing(dp(2), 1f);
                row.addView(text, lpTop(MATCH, WRAP, 2));
                logList.addView(row);
            }
        }
    }

    private int colorOfLevel(String level) {
        if ("error".equals(level)) return Ui.ERR;
        if ("warn".equals(level)) return Ui.WARN;
        if ("ok".equals(level)) return Ui.OK;
        return Ui.TXT2;
    }

    // ==================== 状态与回调 ====================

    private void showToast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private void toast(String msg) {
        showToast(msg);
    }

    private void onUsbChanged(String action) {
        postUi(() -> {
            if (destroyed) return;
            if (deviceSheetBody != null) fillDeviceSheet();
            if (!android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED.equals(action)) return;
            if (adbManager.isConnected()) return;
            main.removeCallbacks(usbAttachRunnable);
            main.postDelayed(usbAttachRunnable, 1200);
        });
    }

    // ==================== 任务与主线程 ====================

    private void submitWorker(Runnable task) {
        submit(worker, task, "worker");
    }

    private void submitScanner(Runnable task) {
        submit(scanner, task, "scanner");
    }

    private void submit(ExecutorService pool, Runnable task, String tag) {
        if (destroyed || pool == null || task == null) return;
        try {
            pool.execute(() -> {
                if (destroyed) return;
                try {
                    task.run();
                } catch (Throwable t) {
                    CrashLog.record(this, "bg-" + tag, t);
                    final String msg = String.valueOf(t);
                    postUi(() -> appendLog("error", "后台任务异常: " + msg));
                }
            });
        } catch (RejectedExecutionException ignored) {
        } catch (Throwable t) {
            CrashLog.record(this, "submit-" + tag, t);
        }
    }

    private void postUi(Runnable task) {
        if (destroyed || task == null) return;
        try {
            main.post(() -> {
                if (destroyed) return;
                try {
                    task.run();
                } catch (Throwable t) {
                    CrashLog.record(this, "ui", t);
                }
            });
        } catch (Throwable t) {
            CrashLog.record(this, "postUi", t);
        }
    }

    // ==================== 设备与连接 ====================

    private void openDeviceSheet() {
        deviceSheet = new Ui.Sheet(this, "设备列表",
                "用双公头数据线 + OTG 转接头把车机连到手机，插上后会自动连接。"
                        + "一直认不出来时，点最下面的「USB 检测」看手机有没有检测到设备。");
        deviceSheetBody = deviceSheet.body;
        deviceSheet.setOnDismissListener(d -> {
            if (deviceSheet != null && deviceSheet.dialog == d) {
                deviceSheet = null;
                deviceSheetBody = null;
            }
        });
        fillDeviceSheet();
        deviceSheet.show();
    }

    private Ui.NeuPanel sheetRow(String title, String sub, View.OnClickListener l) {
        Ui.NeuPanel row = new Ui.NeuPanel(this, Ui.Style.INSET, 14, 4);
        row.setBoxPadding(12, 9, 12, 9);
        row.setOrientation(LinearLayout.VERTICAL);
        row.addView(Ui.text(this, title, 14f, Ui.TXT1, true));
        if (sub != null && !sub.isEmpty()) {
            TextView s = Ui.text(this, sub, 12f, Ui.TXT3, false);
            s.setLineSpacing(dp(2), 1f);
            row.addView(s, lpTop(MATCH, WRAP, 3));
        }
        if (l != null) {
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(l);
        }
        return row;
    }

    private TextView emptyHint(String text) {
        TextView t = Ui.paragraph(this, text, 12.5f, Ui.TXT3);
        t.setPadding(dp(8), dp(10), dp(8), dp(6));
        return t;
    }

    private void fillDeviceSheet() {
        LinearLayout body = deviceSheetBody;
        if (body == null) return;
        body.removeAllViews();

        List<AdbManager.UsbInfo> adbDevices = new ArrayList<>();
        List<AdbManager.UsbInfo> others = new ArrayList<>();
        for (AdbManager.UsbInfo info : adbManager.scanUsbDevices()) {
            if (info.hasAdb()) adbDevices.add(info);
            else others.add(info);
        }

        if (adbDevices.isEmpty() && others.isEmpty()) {
            body.addView(emptyHint("手机没有检测到任何 USB 设备。请确认数据线能传数据、手机的 OTG 开关已打开。"));
        }
        for (AdbManager.UsbInfo info : adbDevices) {
            body.addView(sheetRow(info.desc,
                    adbManager.isConnected()
                            ? "已连接 · 点击重新连接"
                            : "USB 调试 · 点击连接（匹配度 " + info.score + "）",
                    v -> {
                        if (deviceSheet != null) deviceSheet.dismiss();
                        if (adbManager.isConnected()) adbManager.disconnect("manual");
                        connectUsb();
                    }));
        }
        if (!others.isEmpty()) {
            body.addView(emptyHint("以下设备已插入，但没有 ADB 调试接口：说明线是通的，问题在车机侧（请在车机上开启 USB 调试，或在车机弹窗里选「传输文件」）。"));
            for (AdbManager.UsbInfo info : others) {
                Ui.NeuPanel row = sheetRow(info.desc,
                        String.format(Locale.US, "%04X:%04X · 无 ADB 接口", info.vendorId, info.productId),
                        v -> toast("这个设备没有 ADB 调试接口，不能用来装应用"));
                row.setAlpha(0.6f);
                body.addView(row);
            }
        }

        body.addView(sheetRow("重新扫描", "重新检测一次 USB 设备", v -> fillDeviceSheet()));
        body.addView(sheetRow("请求 USB 授权", "插上数据线后手机没弹授权窗？点这里手动让系统弹出授权框", v -> {
            appendLog("正在请求 USB 授权…");
            submitWorker(() -> {
                final String reason = adbManager.requestUsbPermission();
                postUi(() -> {
                    if (reason == null) {
                        appendLog("已请求 USB 授权，请在弹窗里点「允许」");
                        toast("请在弹窗里点「允许」");
                    } else {
                        appendLog("warn", "请求 USB 授权：" + reason);
                        toast(reason);
                    }
                    fillDeviceSheet();
                });
            });
        }));
        body.addView(sheetRow("开启无线 ADB", "已连接 USB 时使用，成功后自动切到无线", v -> {
            if (deviceSheet != null) deviceSheet.dismiss();
            openWifiAdbSheet();
        }));
        body.addView(sheetRow("车机 shell 密码",
                "当前：" + (adbManager.isDefaultShellPassword() ? "默认" : "已自定义"), v -> {
                    if (deviceSheet != null) deviceSheet.dismiss();
                    openShellPwdSheet();
                }));
        body.addView(sheetRow("无线连接", "车机已开启无线 ADB 时使用", v -> {
            if (deviceSheet != null) deviceSheet.dismiss();
            openWifiSheet();
        }));
        body.addView(sheetRow("USB 检测", "查看手机 USB 主机状态与设备接口信息", v -> {
            if (deviceSheet != null) deviceSheet.dismiss();
            openUsbDiagSheet();
        }));
    }

    private void openUsbDiagSheet() {
        final String text = adbManager.usbDiagnostics();
        Ui.Sheet dialog = new Ui.Sheet(this, "USB 检测", null);
        TextView view = mono(text, Ui.TXT2, 12f);
        view.setPadding(dp(6), dp(10), dp(6), dp(6));
        view.setTextIsSelectable(true);
        dialog.body.addView(view);
        dialog.addAction("关闭", true, v -> dialog.dismiss());
        dialog.show();
    }

    private void connectUsb() {
        if (adbManager.isConnected()) {
            adbManager.disconnect("manual");
            connectedDeviceName = "";
            closeTerminal();
            renderAll();
            toast("已断开连接");
            return;
        }
        appendLog("正在连接车机…");
        submitWorker(() -> {
            final boolean ok = adbManager.connect();
            final String name = adbManager.currentDeviceName();
            postUi(() -> {
                if (ok) {
                    connectedDeviceName = name == null ? "" : name;
                    renderConnection();
                    renderDeps();
                    toast("已连接 " + (name.isEmpty() ? "车机" : name));
                    appendLog("连接成功" + (name.isEmpty() ? "" : "：" + name));
                } else {
                    connectedDeviceName = "";
                    renderConnection();
                    renderDeps();
                    String reason = adbManager.getLastUsbErrorBrief();
                    if (reason == null || reason.isEmpty()) reason = "连接失败，请检查 OTG 线与 USB 授权";
                    toast(reason);
                    appendLog("error", reason);
                    String detail = adbManager.getLastUsbError();
                    if (detail != null && detail.contains("\n")) appendLog(detail);
                }
            });
        });
    }

    private void openWifiSheet() {
        Ui.Sheet dialog = new Ui.Sheet(this, "无线连接",
                "车机需先开启无线 ADB。三种组网都支持：车机连手机热点、手机连车机热点、两者连同一个 WiFi。"
                        + "搜索不到时直接填车机 IP（车机「设置 → 关于 → 状态」里可以看）。");
        EditText ipInput = Ui.input(this, "例如 192.168.1.108",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        dialog.body.addView(Ui.field(this, "IP", ipInput), lpTop(MATCH, WRAP, 6));
        EditText portInput = Ui.input(this, "5555", InputType.TYPE_CLASS_NUMBER);
        portInput.setText("5555");
        dialog.body.addView(Ui.field(this, "端口", portInput), lpTop(MATCH, WRAP, 6));

        final LinearLayout resultBox = new LinearLayout(this);
        resultBox.setOrientation(LinearLayout.VERTICAL);
        dialog.body.addView(resultBox, lpTop(MATCH, WRAP, 4));

        dialog.body.addView(sheetRow("搜索局域网设备", "扫描本机所在网段同一端口的设备",
                v -> searchLanDevices(portInput, resultBox, dialog)), lpTop(MATCH, WRAP, 4));
        dialog.addAction("取消", false, v -> dialog.dismiss());
        dialog.addAction("连接", true, v -> {
            String ip = ipInput.getText().toString().trim();
            if (ip.isEmpty()) {
                toast("请输入车机 IP");
                return;
            }
            int port = parsePort(portInput);
            dialog.dismiss();
            connectWifi(ip, port);
        });
        dialog.show();
    }

    private int parsePort(EditText portInput) {
        try {
            int port = Integer.parseInt(portInput.getText().toString().trim());
            if (port > 0 && port <= 65535) return port;
        } catch (Exception ignored) {
        }
        return 5555;
    }

    private void searchLanDevices(EditText portInput, LinearLayout resultBox, Ui.Sheet dialog) {
        final int port = parsePort(portInput);
        final List<String> locals = WifiDiscovery.localIpv4All(this);
        resultBox.removeAllViews();
        if (locals.isEmpty()) {
            resultBox.addView(emptyHint("正在搜索局域网设备…"));
        } else {
            StringBuilder sb = new StringBuilder("正在搜索 ");
            for (int i = 0; i < locals.size(); i++) {
                if (i > 0) sb.append("、");
                sb.append(locals.get(i).replaceAll("\\.\\d+$", ".0/24"));
            }
            sb.append(" 网段的 ").append(port).append(" 端口…");
            resultBox.addView(emptyHint(sb.toString()));
        }
        submitScanner(() -> {
            int[] ports = {port};
            for (int p : WifiDiscovery.COMMON_PORTS) {
                if (p != port) ports = appendInt(ports, p);
            }
            List<WifiDiscovery.Hit> hits = WifiDiscovery.scan(this, ports, 400);
            for (WifiDiscovery.Hit hit : hits) {
                String model = adbManager.probeTcpDevice(hit.ip, hit.port, 1500);
                if (model != null && !model.isEmpty()) hit.model = model;
            }
            postUi(() -> {
                if (destroyed) return;
                resultBox.removeAllViews();
                if (hits.isEmpty()) {
                    resultBox.addView(emptyHint("没找到开着 " + port + " 端口的设备，"
                            + "请确认车机已开启无线 ADB 且与手机在同一个 WiFi"));
                    return;
                }
                for (WifiDiscovery.Hit hit : hits) {
                    resultBox.addView(sheetRow(
                            hit.model.isEmpty() ? hit.ip : hit.model + " · " + hit.ip,
                            "端口 " + hit.port + " · 点击连接",
                            v -> {
                                if (dialog != null) dialog.dismiss();
                                portInput.setText(String.valueOf(hit.port));
                                connectWifi(hit.ip, hit.port);
                            }));
                }
            });
        });
    }

    private static int[] appendInt(int[] arr, int v) {
        int[] out = new int[arr.length + 1];
        System.arraycopy(arr, 0, out, 0, arr.length);
        out[arr.length] = v;
        return out;
    }

    private void connectWifi(String ip, int port) {
        if (adbManager.isConnected()) {
            adbManager.disconnect("manual");
            closeTerminal();
        }
        appendLog("正在连接 " + ip + ":" + port + " …");
        submitWorker(() -> {
            boolean ok = adbManager.connectTcpWithRetry(ip, port, 3, 1500L);
            int usedPort = port;
            if (!ok) {
                for (int p : WifiDiscovery.COMMON_PORTS) {
                    if (p == port) continue;
                    if (adbManager.connectTcpWithRetry(ip, p, 1, 800L)) {
                        ok = true;
                        usedPort = p;
                        break;
                    }
                }
            }
            final int port2 = usedPort;
            final boolean done = ok;
            postUi(() -> {
                if (done) {
                    connectedDeviceName = "WiFi " + ip;
                    renderConnection();
                    renderDeps();
                    toast("无线连接成功");
                    appendLog("无线 ADB 连接成功：" + ip + ":" + port2);
                } else {
                    connectedDeviceName = "";
                    renderConnection();
                    renderDeps();
                    toast("无线连接失败");
                    appendLog("无线连接失败：" + ip + ":" + port2);
                }
            });
        });
    }

    private void openWifiAdbSheet() {
        if (!adbManager.isConnected()) {
            toast("请先连接车机");
            appendLog("warn", "开启无线 ADB 需要已连接的车机");
            return;
        }
        Ui.Sheet dialog = new Ui.Sheet(this, "开启无线 ADB",
                "逐级尝试 adb tcpip 服务、setprop 重启 adbd、无线调试开关、持久属性与备用端口，"
                        + "用真正的 ADB 握手确认端口已监听，成功后自动切到无线连接。"
                        + "过程会断开当前 USB 连接；失败时日志会输出每步回执与候选 IP。"
                        + "注意：车机需要先连上 WiFi 或手机热点。");
        for (String[] item : WIFI_ADB_STEPS) {
            Ui.NeuPanel row = new Ui.NeuPanel(this, Ui.Style.INSET, 14, 4);
            row.setBoxPadding(12, 9, 12, 9);
            row.setOrientation(LinearLayout.VERTICAL);
            row.addView(mono("$ " + item[0], Ui.TXT1));
            TextView sub = Ui.text(this, item[1], 12f, Ui.TXT3, false);
            sub.setLineSpacing(dp(2), 1f);
            row.addView(sub, lpTop(MATCH, WRAP, 3));
            dialog.body.addView(row, lpTop(MATCH, WRAP, 2));
        }
        dialog.addAction("取消", false, v -> dialog.dismiss());
        dialog.addAction("执行", true, v -> {
            dialog.dismiss();
            enableWifiAdb();
        });
        dialog.show();
    }

    private void enableWifiAdb() {
        appendLog("正在开启无线 ADB…");
        adbManager.suppressAutoReconnect = true;
        submitWorker(() -> {
            final AdbManager.WifiAdbResult r = adbManager.enableWifiAdb(5555);
            final List<String> ips = new ArrayList<>(r.ips);
            if (r.detail != null && !r.detail.isEmpty()) {
                appendLog("无线 ADB 诊断：\n" + r.detail);
            }
            if (!r.portSet) {
                postUi(() -> {
                    adbManager.suppressAutoReconnect = false;
                    connectedDeviceName = "";
                    closeTerminal();
                    renderConnection();
                    renderDeps();
                    appendLog("warn", r.message);
                    toast("无线 ADB 开启失败，详见日志");
                });
                return;
            }
            if (!r.ip.isEmpty()) {
                try {
                    Thread.sleep(1200L);
                } catch (InterruptedException ignored) {
                }
            }
            adbManager.disconnect("manual");
            boolean ok = false;
            String usedIp = "";
            int usedPort = r.port;
            if (!r.ip.isEmpty() && adbManager.connectTcpWithRetry(r.ip, r.port, 3, 1200L)) {
                ok = true;
                usedIp = r.ip;
            } else {
                int[] ports = {r.port, 5556, 5554, 5577};
                outer:
                for (String ip : ips) {
                    for (int p : ports) {
                        if (adbManager.connectTcpWithRetry(ip, p, 2, 1200L)) {
                            ok = true;
                            usedIp = ip;
                            usedPort = p;
                            break outer;
                        }
                    }
                }
            }
            final String ip = usedIp;
            final int port = usedPort;
            final boolean done = ok;
            postUi(() -> {
                adbManager.suppressAutoReconnect = false;
                if (done) {
                    connectedDeviceName = "WiFi " + ip;
                    renderConnection();
                    renderDeps();
                    String msg = "无线 ADB 已开启：" + ip + ":" + port
                            + (r.method.isEmpty() ? "" : "（" + r.method + "）");
                    toast(msg);
                    appendLog(msg);
                } else {
                    connectedDeviceName = "";
                    renderConnection();
                    renderDeps();
                    toast("端口已开启，连接失败，可在「手动连接」填 " + r.ip + ":" + r.port);
                    appendLog("warn", "已尝试这些地址都连不上：" + ips);
                }
            });
        });
    }

    // ==================== 车机 shell 密码 ====================

    private void openShellPwdSheet() {
        Ui.Sheet dialog = new Ui.Sheet(this, "车机 shell 密码",
                "默认密码已内置在安装包里，界面上不显示明文；只有车机改过密码时才需要在这里覆盖。"
                        + "安装推送、签名后安装与终端命令前会自动输入该密码。");
        EditText input = Ui.input(this, "留空则继续使用默认密码",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        dialog.body.addView(Ui.field(this, "密码", input), lpTop(MATCH, WRAP, 6));
        dialog.addAction("恢复默认", false, v -> {
            adbManager.setShellPassword(null);
            closeTerminal();
            dialog.dismiss();
            renderShellPwd();
            renderAll();
            toast("已恢复默认密码");
        });
        dialog.addAction("保存", true, v -> {
            String pwd = input.getText().toString().trim();
            if (!pwd.isEmpty()) {
                adbManager.setShellPassword(pwd);
                closeTerminal();
            }
            dialog.dismiss();
            renderShellPwd();
            renderAll();
            toast(pwd.isEmpty() ? "继续使用默认密码" : "车机 shell 密码已更新");
        });
        dialog.show();
    }

    private void closeTerminal() {
        if (terminal != null) {
            terminal.shutdown();
            terminal = null;
        }
        if (btnTerminalMode != null) btnTerminalMode.setText("切到 Shell");
    }

    // ==================== APK 选择 ====================

    private void pickApk(String target) {
        pickTarget = target;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/vnd.android.package-archive");
        try {
            startActivityForResult(intent, REQ_PICK_APK);
        } catch (Exception e) {
            intent.setType("*/*");
            startActivityForResult(intent, REQ_PICK_APK);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICK_APK || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        final String target = pickTarget;
        appendLog("正在读取安装包…");
        submitWorker(() -> {
            try {
                File apk = copyToCache(uri);
                PackageManager pm = getPackageManager();
                PackageInfo info = pm.getPackageArchiveInfo(apk.getAbsolutePath(), 0);
                if (info == null) throw new Exception("无法解析该安装包，请选择有效的 APK 文件");
                String pkg = info.packageName == null ? "" : info.packageName;
                String version = info.versionName == null ? "" : info.versionName;
                long size = apk.length();
                postUi(() -> onApkParsed(target, apk, pkg, version, size));
            } catch (Exception e) {
                postUi(() -> {
                    toast("读取失败: " + e.getMessage());
                    appendLog("安装包读取失败: " + e.getMessage());
                });
            }
        });
    }

    private void onApkParsed(String target, File apk, String pkg, String version, long size) {
        if ("sign".equals(target)) {
            signApk = apk;
            signApkPkg = pkg;
            signApkVersion = version;
            signApkSize = size;
            resetSign();
            toast("已选择：" + apk.getName());
        } else {
            localApk = apk;
            localApkPkg = pkg;
            localApkVersion = version;
            localApkSize = size;
            showDirectInstallSheet();
            toast("已选择：" + apk.getName());
        }
        appendLog("已解析安装包：" + pkg + " " + version);
    }

    private File copyToCache(Uri uri) throws Exception {
        String name = queryDisplayName(uri);
        if (name == null || !name.toLowerCase(Locale.US).endsWith(".apk")) name = "local.apk";
        name = name.replaceAll("[^A-Za-z0-9._-]", "_");
        File dir = new File(getCacheDir(), "apk");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("无法创建缓存目录");
        File dest = new File(dir, name);
        try (InputStream in = getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(dest)) {
            if (in == null) throw new Exception("无法打开所选文件");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
        }
        return dest;
    }

    private String queryDisplayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return cursor.getString(idx);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    // ==================== 本地 APK 直装 ====================

    private void showDirectInstallSheet() {
        if (localApk == null) return;
        Ui.Sheet s = new Ui.Sheet(this, "直接安装", "确认安装包后推送到车机安装。");
        directSheet = s;
        LinearLayout body = s.body;

        Ui.NeuPanel info = new Ui.NeuPanel(this, Ui.Style.INSET, 14, 4);
        info.setBoxPadding(12, 10, 12, 10);
        info.setOrientation(LinearLayout.VERTICAL);
        info.addView(Ui.text(this, localApk.getName(), 14f, Ui.TXT1, true));
        TextView meta = Ui.text(this, "包名 " + localApkPkg + "\n版本 " + localApkVersion
                + "    大小 " + formatSize(localApkSize), 12.5f, Ui.TXT2, false);
        meta.setLineSpacing(dp(2), 1f);
        info.addView(meta, lpTop(MATCH, WRAP, 4));
        body.addView(info, lpTop(MATCH, WRAP, 4));

        directDep = Ui.noteBox(this, installDepText());
        body.addView(directDep, lpTop(MATCH, WRAP, 2));

        directInstallBtn = Ui.button(this, "安装到车机", Ui.Style.PRIMARY);
        directInstallBtn.setOnClickListener(v -> installLocalApk());
        body.addView(directInstallBtn);

        directLaunchBtn = Ui.button(this, "启动应用", Ui.Style.RAISED);
        directLaunchBtn.setVisibility(View.GONE);
        directLaunchBtn.setOnClickListener(v ->
                launchApp(localApkPkg, directLaunchBox, directLaunchCmd, directLaunchOut));
        body.addView(directLaunchBtn);

        directLaunchBox = new LinearLayout(this);
        directLaunchBox.setOrientation(LinearLayout.VERTICAL);
        directLaunchBox.setBackground(new Ui.NeuDrawable(this, Ui.Style.INSET, 14, 4));
        directLaunchBox.setPadding(dp(16), dp(12), dp(16), dp(12));
        directLaunchCmd = mono("", Ui.TXT1);
        directLaunchOut = mono("", Ui.TXT3);
        directLaunchBox.addView(directLaunchCmd);
        directLaunchBox.addView(directLaunchOut, lpTop(WRAP, WRAP, 2));
        directLaunchBox.setVisibility(View.GONE);
        body.addView(directLaunchBox, lpTop(MATCH, WRAP, 4));

        directProgressBox = new LinearLayout(this);
        directProgressBox.setOrientation(LinearLayout.VERTICAL);
        directProgressBox.setVisibility(View.GONE);
        directProgressBar = new Ui.NeuProgress(this);
        directProgressText = Ui.text(this, "", 12.5f, Ui.TXT3, false);
        directProgressText.setLineSpacing(dp(2), 1f);
        directProgressBox.addView(directProgressBar, lp(MATCH, dp(16)));
        directProgressBox.addView(directProgressText, lpTop(MATCH, WRAP, 3));
        directInstallLog = buildInstallLogView();
        directProgressBox.addView(directInstallLog, lpTop(MATCH, WRAP, 4));
        body.addView(directProgressBox, lpTop(MATCH, WRAP, 4));

        activeInstall = "";
        installLogLines.clear();
        s.show();
    }

    private void installLocalApk() {
        if (localApk == null) {
            toast("请先选择 APK 文件");
            return;
        }
        if (!adbManager.isConnected()) {
            toast("请先连接车机");
            appendLog("warn", "安装 APK 需要已连接的车机");
            return;
        }
        if (directProgressBox == null) return;
        beginInstallUi("direct");
        directProgressBox.setVisibility(View.VISIBLE);
        directProgressBar.setProgress(0);
        directProgressText.setText("准备推送安装包到车机…");
        directInstallBtn.setEnabled(false);
        appendLog("开始安装：" + localApkPkg + " " + localApkVersion);
        submitWorker(() -> {
            final boolean ok = adbManager.installApk(localApk.getAbsolutePath(),
                    "ci_local_" + System.currentTimeMillis() + ".apk", localApkPkg);
            postUi(() -> {
                String failReason = adbManager.getLastInstallError();
                directInstallBtn.setEnabled(true);
                directProgressBar.setProgress(100);
                directProgressText.setText(ok ? "安装成功：" + localApkPkg
                        : (failReason.isEmpty() ? "安装失败，请查看日志" : "安装失败：" + failReason));
                if (ok) {
                    toast("已安装到车机");
                    appendLog("本地 APK 安装完成：" + localApkPkg + " " + localApkVersion);
                    directLaunchBtn.setVisibility(View.VISIBLE);
                } else {
                    toast(failReason.isEmpty() ? "安装失败" : "安装失败：" + failReason);
                    appendLog("error", "本地 APK 安装失败：" + localApkPkg
                            + (failReason.isEmpty() ? "" : "（" + failReason + "）"));
                }
            });
        });
    }

    private void beginInstallUi(String target) {
        activeInstall = target;
        installLogLines.clear();
        TextView logView = "sign".equals(target) ? signInstallLog : directInstallLog;
        if (logView != null) {
            logView.setText("");
            logView.setVisibility(View.GONE);
        }
        TextView status = "sign".equals(target) ? tvSignProgressText : directProgressText;
        if (status != null) status.setText("准备安装…");
    }

    private void updateInstallProgressUi(int percent) {
        if ("sign".equals(activeInstall)) {
            if (signProgressBar != null) signProgressBar.setProgress(percent);
        } else if ("direct".equals(activeInstall)) {
            if (directProgressBar != null) directProgressBar.setProgress(percent);
        }
    }

    private void appendInstallLogUi(String message) {
        if (message == null) return;
        String line = message.replace('\r', ' ').replace('\n', ' ').trim();
        if (line.isEmpty()) return;
        if (line.length() > 160) line = line.substring(0, 160) + "…";
        installLogLines.add(line);
        while (installLogLines.size() > 4) installLogLines.remove(0);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < installLogLines.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(installLogLines.get(i));
        }
        TextView logView = "sign".equals(activeInstall) ? signInstallLog : directInstallLog;
        TextView status = "sign".equals(activeInstall) ? tvSignProgressText : directProgressText;
        if (logView != null) {
            logView.setText(sb.toString());
            logView.setVisibility(View.VISIBLE);
        }
        if (status != null) status.setText(line);
    }

    private void launchApp(String pkg, LinearLayout box, TextView cmd, TextView out) {
        if (pkg == null || pkg.isEmpty()) {
            toast("没有可启动的应用");
            return;
        }
        if (!adbManager.isConnected()) {
            toast("请先连接车机");
            appendLog("warn", "启动应用需要已连接的车机");
            return;
        }
        final String command = "monkey -p " + pkg + " -c android.intent.category.LAUNCHER 1";
        box.setVisibility(View.VISIBLE);
        cmd.setText("$ adb shell " + command);
        out.setText("Password: ******");
        appendLog("启动车机应用：" + command);
        submitWorker(() -> {
            final String result = CarApps.launch(adbManager, pkg);
            postUi(() -> {
                out.setText("Password: ******\n" + (result.isEmpty() ? "（车机未返回输出）" : result));
                if (result.contains("Events injected")) {
                    toast("已启动应用");
                    appendLog("已启动车机应用：" + pkg);
                } else if (result.isEmpty() || "命令已执行".equals(result)) {
                    toast("已下发启动命令，未收到车机回执");
                    appendLog("warn", "已下发启动命令，未收到车机回执：" + pkg);
                } else {
                    toast("启动失败");
                    appendLog("error", "启动失败：" + pkg + "（" + result + "）");
                }
            });
        });
    }

    // ==================== 平台签名 ====================

    private void startSign() {
        if (signApk == null) {
            toast("请先选择 APK 文件");
            return;
        }
        if (signPlatformIndex < 0 || signPlatformIndex >= Platform.SIGN_ALL.length) {
            toast("请先选择签名平台");
            openSignPlatformPicker();
            return;
        }
        final Platform platform = Platform.SIGN_ALL[signPlatformIndex];
        final boolean custom = platform == Platform.CUSTOM;
        if (custom && !customSerial.matches("[0-9a-f]{1,32}")) {
            toast("请选择自定义平台并填写证书序列号");
            openSignPlatformPicker();
            return;
        }
        final String serialHex = custom ? customSerial : platform.serial;
        if (signInstallLog != null) {
            signInstallLog.setText("");
            signInstallLog.setVisibility(View.GONE);
        }
        installLogLines.clear();
        signProgressBox.setVisibility(View.VISIBLE);
        signProgressBar.setProgress(10);
        tvSignProgressText.setText("正在为「" + platform.name + "」生成密钥与证书…");
        btnSignAction.setEnabled(false);
        btnSignPick.setEnabled(false);
        submitWorker(() -> {
            try {
                File dir = new File(getCacheDir(), "sign");
                if (!dir.exists() && !dir.mkdirs()) throw new Exception("无法创建签名缓存目录");
                String base = signApk.getName();
                if (base.toLowerCase(Locale.US).endsWith(".apk")) {
                    base = base.substring(0, base.length() - 4);
                }
                String outName = platform.prefix + "-" + base + ".apk";
                File out = new File(dir, outName);
                int minSdk = ApkSignHelper.readMinSdk(this, signApk);
                ApkSignHelper.Result result = ApkSignHelper.sign(signApk, out, serialHex, minSdk);
                final String serial = result.serialHex;
                postUi(() -> {
                    btnSignPick.setEnabled(true);
                    signProgressBar.setProgress(100);
                    tvSignProgressText.setText("签名完成，证书序列号 " + serial);
                    signedFile = result.output;
                    signedFileName = outName;
                    btnSignLaunchApp.setVisibility(View.GONE);
                    signLaunchBox.setVisibility(View.GONE);
                    renderSign();
                    toast("签名完成：" + outName);
                    appendLog("APK 签名完成：" + outName + "（" + platform.name + " 平台）");
                });
            } catch (Exception e) {
                postUi(() -> {
                    btnSignPick.setEnabled(true);
                    signProgressBar.setProgress(0);
                    tvSignProgressText.setText("签名失败：" + e.getMessage());
                    renderSign();
                    toast("签名失败：" + e.getMessage());
                    appendLog("error", "APK 签名失败：" + e.getMessage());
                });
            }
        });
    }

    private void resetSign() {
        signedFile = null;
        signedFileName = "";
        if (signProgressBox != null) {
            signProgressBox.setVisibility(View.GONE);
            signProgressBar.setProgress(0);
        }
        if (signInstallLog != null) {
            signInstallLog.setText("");
            signInstallLog.setVisibility(View.GONE);
        }
        if ("sign".equals(activeInstall)) {
            activeInstall = "";
            installLogLines.clear();
        }
        if (btnSignLaunchApp != null) btnSignLaunchApp.setVisibility(View.GONE);
        if (signLaunchBox != null) signLaunchBox.setVisibility(View.GONE);
        if (btnSignPick != null) btnSignPick.setEnabled(true);
        renderSign();
    }

    private void installSignedApk() {
        if (signedFile == null) {
            toast("请先完成签名");
            return;
        }
        if (!adbManager.isConnected()) {
            toast("请先连接车机");
            appendLog("warn", "安装签名包需要已连接的车机");
            return;
        }
        beginInstallUi("sign");
        signProgressBox.setVisibility(View.VISIBLE);
        signProgressBar.setProgress(0);
        tvSignProgressText.setText("准备推送签名包到车机…");
        btnSignAction.setEnabled(false);
        btnSignPick.setEnabled(false);
        submitWorker(() -> {
            final boolean ok = adbManager.installApk(signedFile.getAbsolutePath(),
                    "ci_sign_" + System.currentTimeMillis() + ".apk", signApkPkg);
            postUi(() -> {
                String failReason = adbManager.getLastInstallError();
                btnSignPick.setEnabled(true);
                signProgressBar.setProgress(100);
                tvSignProgressText.setText(ok ? "安装成功"
                        : (failReason.isEmpty() ? "安装失败，请查看日志" : "安装失败：" + failReason));
                if (ok) {
                    toast("签名包已安装到车机");
                    appendLog("签名包安装完成：" + signedFileName);
                    btnSignLaunchApp.setVisibility(View.VISIBLE);
                } else {
                    toast(failReason.isEmpty() ? "安装失败" : "安装失败：" + failReason);
                    appendLog("error", "签名包安装失败：" + signedFileName
                            + (failReason.isEmpty() ? "" : "（" + failReason + "）"));
                }
                renderSign();
            });
        });
    }

    // ==================== 交互终端 ====================

    private void ensureTerminal() {
        if (terminal != null) return;
        if (tvTerminal.length() == 0) {
            appendTerminal("ADB 命令模式 · 等待连接车机，输入 pm list packages 之类的命令。\n");
        }
        if (!adbManager.isConnected()) return;
        terminal = new AdbTerminal(adbManager, new AdbTerminal.Listener() {
            @Override
            public void onOutput(String text) {
                postUi(() -> appendTerminal(text));
            }

            @Override
            public void onStatus(String message, boolean error) {
                postUi(() -> appendTerminal((error ? "[!] " : "[*] ") + message + "\n"));
            }
        });
        terminal.open();
        btnTerminalMode.setText("切到 Shell");
        tvTerminalSub.setText("ADB 命令 · 每条单独执行");
        main.postDelayed(terminalPump, 150L);
    }

    private void toggleTerminalMode() {
        if (!adbManager.isConnected()) {
            toast("切换终端模式需要先连接车机");
            return;
        }
        if (terminal == null) ensureTerminal();
        if (terminal == null) return;
        boolean toShell = terminal.mode() == AdbTerminal.Mode.COMMAND;
        terminal.setMode(toShell ? AdbTerminal.Mode.SHELL : AdbTerminal.Mode.COMMAND);
        btnTerminalMode.setText(toShell ? "切到 ADB 命令" : "切到 Shell");
        tvTerminalSub.setText(toShell ? "交互式 shell · cd 等状态保留" : "ADB 命令 · 每条单独执行");
        appendTerminal("\n[*] " + (toShell ? "已切到交互式 shell 模式" : "已切到 ADB 命令模式") + "\n");
    }

    private void sendTerminalCommand() {
        if (!adbManager.isConnected()) {
            toast("使用终端需要先连接车机");
            return;
        }
        if (terminal == null) {
            ensureTerminal();
            if (terminal == null) return;
        }
        String cmd = etTerminal.getText().toString().trim();
        if (cmd.isEmpty()) return;
        etTerminal.setText("");
        terminal.send(cmd);
    }

    private void sendCommand(String cmd) {
        if (!adbManager.isConnected()) {
            toast("使用终端需要先连接车机");
            return;
        }
        if (terminal == null) {
            ensureTerminal();
            if (terminal == null) return;
        }
        etTerminal.setText(cmd);
        sendTerminalCommand();
    }

    private void appendTerminal(String text) {
        if (tvTerminal == null) return;
        SpannableStringBuilder sb = new SpannableStringBuilder(text);
        sb.setSpan(new ForegroundColorSpan(terminalColor(text)),
                0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tvTerminal.append(sb);
        svTerminal.post(() -> svTerminal.fullScroll(ScrollView.FOCUS_DOWN));
    }

    private int terminalColor(String text) {
        String t = text.trim();
        if (t.startsWith("$")) return Ui.ACCENT;
        if (t.startsWith("Password:")) return Ui.TXT3;
        if (t.startsWith("[!]") || t.contains("失败")) return Ui.WARN;
        if (t.startsWith("[*]") || t.startsWith("adb shell")) return Ui.OK;
        return Ui.TXT1;
    }

    // ==================== 日志与分享 ====================

    private void appendLog(String message) {
        appendLog(levelOf(message), message);
    }

    private void appendLog(String level, String message) {
        postUi(() -> {
            if (destroyed) return;
            logs.add(0, new LogItem(nowTime(), level, message));
            while (logs.size() > 500) logs.remove(logs.size() - 1);
            renderLogs();
        });
    }

    private String levelOf(String message) {
        if (message == null) return "info";
        if (message.contains("失败") || message.contains("异常")) return "error";
        if (message.contains("断开") || message.contains("未连接")) return "warn";
        if (message.contains("成功") || message.contains("完成")) return "ok";
        return "info";
    }

    private String nowTime() {
        Calendar c = Calendar.getInstance();
        return String.format(Locale.US, "%02d:%02d:%02d",
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND));
    }

    private void openShareSheet() {
        Ui.Sheet dialog = new Ui.Sheet(this, "分享日志", null);
        dialog.body.addView(sheetRow("复制日志内容", "复制到剪贴板", v -> {
            dialog.dismiss();
            copyLogs();
        }));
        dialog.body.addView(sheetRow("分享诊断日志文件", "调用系统分享面板", v -> {
            dialog.dismiss();
            shareDiagFile();
        }));
        dialog.addAction("取消", false, v -> dialog.dismiss());
        dialog.show();
    }

    private void copyLogs() {
        StringBuilder sb = new StringBuilder();
        synchronized (logs) {
            for (int i = logs.size() - 1; i >= 0; i--) {
                LogItem item = logs.get(i);
                sb.append(item.time).append("  ").append(item.level).append("  ").append(item.text).append("\n");
            }
        }
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("岁岁长安工具箱 日志", sb.toString()));
            toast("日志已复制到剪贴板");
        } catch (Exception e) {
            toast("复制失败: " + e.getMessage());
        }
    }

    private void shareDiagFile() {
        adbManager.flushDiagLog();
        String path = adbManager.getDiagLogPath();
        if (path == null) {
            toast("暂无诊断日志");
            return;
        }
        File file = new File(path);
        if (!file.exists()) {
            toast("日志文件不存在");
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.app_name) + " 诊断日志");
            send.setClipData(ClipData.newRawUri("adb-log", uri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, "分享诊断日志"));
        } catch (Exception e) {
            try {
                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("text/plain");
                send.putExtra(Intent.EXTRA_TEXT, readText(file));
                startActivity(Intent.createChooser(send, "分享诊断日志"));
            } catch (Exception e2) {
                toast("分享失败: " + e2.getMessage());
            }
        }
    }

    private String readText(File file) {
        StringBuilder sb = new StringBuilder();
        try (InputStream in = new java.io.FileInputStream(file)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) sb.append(new String(buf, 0, n, "UTF-8"));
        } catch (Exception ignored) {
        }
        return sb.toString();
    }

    private void copyLatestCrash() {
        String text = CrashLog.latest(this);
        if (text.isEmpty()) {
            toast("还没有崩溃记录");
            return;
        }
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("crash-log", text));
            toast("崩溃日志已复制");
        } catch (Throwable t) {
            toast("复制失败：" + t);
        }
    }

    private void openProjectUrl() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/xiaoanaaa/diplay-toolbox")));
        } catch (Exception e) {
            toast("没有可用的浏览器");
        }
    }

    // ==================== 工具 ====================

    private String appVersion() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName == null ? "1.0.0" : info.versionName;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    private static String formatSize(long bytes) {
        if (bytes <= 0) return "0B";
        if (bytes < 1024) return bytes + "B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1fKB", bytes / 1024.0);
        if (bytes < 1024L * 1024 * 1024) return String.format(Locale.US, "%.1fMB", bytes / 1048576.0);
        return String.format(Locale.US, "%.2fGB", bytes / 1073741824.0);
    }

    private static final class LogItem {
        final String time;
        final String level;
        final String text;

        LogItem(String time, String level, String text) {
            this.time = time;
            this.level = level;
            this.text = text;
        }
    }
}
