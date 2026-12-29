package com.icar.toolbox;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CarAppsTest {

    @Test
    public void parsesPackageListWithApkPaths() {
        String out = "package:/system/app/Map/Map.apk=com.autonavi.amapauto\n"
                + "package:/data/app/~~abc/demo/base.apk=com.example.demo\n";
        Map<String, CarApps.Item> map = CarApps.parsePackageList(out);
        assertEquals(2, map.size());
        assertEquals("/system/app/Map/Map.apk",
                map.get("com.autonavi.amapauto").apkPath);
        assertEquals("com.example.demo", map.get("com.example.demo").pkg);
    }

    @Test
    public void buildsSafeApkFileName() {
        CarApps.Item item = new CarApps.Item();
        item.pkg = "com.autonavi.amapauto";
        item.version = "V3.15.872:beta";
        assertEquals("com.autonavi.amapauto_V3.15.872_beta.apk", CarApps.apkFileName(item));
    }

    @Test
    public void parsesDumpsysVersionAndSystemFlag() {
        String dump = "Package [com.autonavi.amapauto] (abc):\n"
                + "  versionName=V3.15.872\n"
                + "  pkgFlags=[ SYSTEM HAS_CODE ALLOW_CLEAR_USER_DATA ]\n";
        Map<String, String[]> details = CarApps.parseDumpsys(dump);
        String[] detail = details.get("com.autonavi.amapauto");
        assertEquals("V3.15.872", detail[0]);
        assertEquals("1", detail[1]);
        assertTrue(detail[0].startsWith("V3."));
    }
}
