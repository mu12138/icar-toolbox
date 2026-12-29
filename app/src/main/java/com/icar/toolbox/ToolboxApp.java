package com.icar.toolbox;

import android.app.Application;

/** 进程入口：安装全局崩溃捕获。 */
public class ToolboxApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        CrashLog.install(this);
    }
}
