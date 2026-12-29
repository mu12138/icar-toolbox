# 当前 release 未开启压缩混淆；如后续开启，保留入口类与第三方签名库。
-keep class com.icar.toolbox.ToolboxApp { <init>(); }
-keep class com.icar.toolbox.MainActivity { <init>(); }
-keep class com.android.apksig.** { *; }
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**
