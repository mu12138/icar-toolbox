# 岁岁长安工具箱（安卓端）

版本：**1.0.27**（versionCode 28）  
包名：`com.icar.toolbox`

面向自有车机的本地工具箱：手机通过 USB OTG 或无线 ADB 连接车机，完成本地 APK 直装、按平台签名、无线调试开启与问题排查。界面采用**岁岁长安新拟态白色**主题（浅灰蓝底、双向柔和阴影、蓝色主色）。

本工具基于开源项目https://github.com/xiaoanaaa/diplay-toolbox 修改而来。

## 功能

- **直装本地 APK**：选择本地 APK，校验车机 shell 权限后推送并安装，可一键启动
- **安装失败中文提示**：签名冲突、版本降级、存储不足等失败原因直接显示；安装前清理车机残留临时包
- **平台签名**：梧桐 / 飞鱼 / 一代CS75P / UNI-T基础款 / CS55PLUS蓝鲸版，另支持自定义证书序列号
- **按车记住签名平台**：同一辆车选过一次平台后，再次进入签名页自动恢复；换车仍需重新选择
- **无线 ADB**：多路径尝试 `adb tcpip`、`setprop` 重启 adbd、无线调试开关、持久属性，自动切到无线连接
- **设备与排查**：USB 设备列表与 USB 检测、请求 USB 授权、局域网搜索、手动填写 IP 连接；USB 断线后自动重连（最长 3 分钟，避免安装失败后必须重新插拔数据线）
- **ADB 终端**：单次命令模式与交互式 shell 模式
- **运行日志**：复制日志内容、分享诊断日志文件
- **使用教程 / 关于 / 免责声明**
- **免责声明与风险提示**：首次启动需阅读条款并输入「我同意」后方可进入
- **快捷操作**：隐藏空调栏 / 隐藏状态栏 / 一键去黑块 / 恢复界面布局
- **禁用应用**：首页快捷操作进入独立页面，10 个车机应用的禁用 / 启用开关
- **车机应用**：从「禁用应用」页顶部进入，读取车机已安装应用，支持打开应用或提取 APK 到手机下载目录

## 界面

页面预览（由 Robolectric 原生 Skia 渲染）位于 `shots/`：

- `shots/home.png`、`shots/home_connected.png`
- `shots/home_banners.png`
- `shots/sign.png`、`shots/sign_selected.png`、`shots/sign_signed.png`、`shots/sheet_platforms.png`
- `shots/apps.png`
- `shots/installed.png`
- `shots/sheet_direct_install.png`、`shots/sheet_direct_installing.png`
- `shots/sign_installing.png`
- `shots/terminal.png`、`shots/log.png`
- `shots/guide.png`、`shots/about.png`
- `shots/gate_disclaimer.png`、`shots/gate_disclaimer_filled.png`、`shots/sheet_device.png`
- `shots/icon_preview.png`

## 目录

```
app/src/main/java/com/icar/toolbox/   界面与业务代码（Ui / MainActivity / AdbManager 等）
app/src/main/res/                     资源、图标、清单配置
app/src/test/                         单元测试与截图渲染（Robolectric）
tools/gen_icons.py                    启动图标生成脚本
keystore/                             发布签名密钥与 release.properties（本地保留，不提交）
dist/                                 已签名安装包（本地构建产物，不提交）
```

## 构建

环境：JDK 17、Android SDK（`compileSdk 34`，AGP 8.8 会使用 Build Tools 35.0.0，缺失时可自动下载）。

```bash
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
./gradlew :app:testDebugUnitTest
```

Windows 下把 `export` 换成设置 `ANDROID_HOME` 环境变量（或写 `local.properties` 的 `sdk.dir`），使用 `gradlew.bat`。

仓库不包含发布签名密钥。需要签名 release 时，在本地创建 `keystore/release.properties`
（`storeFile` / `storePassword` / `keyAlias` / `keyPassword`）和对应的 JKS 文件；
后续升级必须继续使用同一把密钥，否则无法覆盖安装。

## 测试

- `MainActivitySmokeTest`：Activity 启动与页面构建
- `UiScreenshotTest`：页面、免责声明弹层与底部面板渲染成 PNG
- `DisclaimerGateTest`：未输入「我同意」前不可进入，输入后可确认并进入
- `ApkSignHelperTest`：用真实 APK 验证平台签名链路
- 其余测试：应用列表解析、ADB sync 拉取、断线自动重连、按车记住签名平台、安装失败原因、页面截图等

## 说明

- 默认车机 shell 密码内置于安装包，界面不显示明文；车机改过密码可在「车机 shell 密码」中覆盖
- 仅用于自有车辆或已获授权设备；应用不会上传任何个人信息，诊断日志保存在本机
- 更新源默认留空（`MainActivity.UPDATE_URL = ""`），不联网检查更新；如需启用，在源码中填写自己的 version.json 地址（code / version / url / code_text / note / notice / notice_url / notice_btn）
- 仓库不包含签名密钥、构建产物、个人主页/网盘链接、捐赠信息或聊天记录
- 完整免责声明与风险提示见 [DISCLAIMER.md](DISCLAIMER.md)，内容与 App 首次启动时显示的条款一致

## 开源许可

本项目基于 [diplay-toolbox](https://github.com/xiaoanaaa/diplay-toolbox) 修改，遵循 MIT License，
详见 [LICENSE](LICENSE)。
