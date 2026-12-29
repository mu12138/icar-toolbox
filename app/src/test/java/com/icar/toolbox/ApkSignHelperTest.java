package com.icar.toolbox;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Assume;
import org.junit.Test;

import java.io.File;

/** 直接用真实 APK 验证平台签名链路（apksig + BouncyCastle）。 */
public class ApkSignHelperTest {

    @Test
    public void signsApkWithPlatformSerial() throws Exception {
        File input = new File("build/outputs/apk/debug/app-debug.apk");
        Assume.assumeTrue(input.exists());

        File out = new File(System.getProperty("java.io.tmpdir"), "toolbox-sign-test.apk");
        if (out.exists()) assertTrue(out.delete());
        ApkSignHelper.Result r = ApkSignHelper.sign(input, out, "ddb66eefd98476f3", 24);
        assertNotNull(r);
        assertTrue(out.exists());
        assertTrue(out.length() > 0);
        assertTrue(r.serialHex.toLowerCase().contains("ddb66eefd98476f3"));
    }
}
