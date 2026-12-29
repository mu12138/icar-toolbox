package com.icar.toolbox;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class InstallFailureReasonTest {

    @Test
    public void explainsSignatureMismatchClearly() {
        String out = "avc: denied { read } for scontext=u:r:system_server:s0 "
                + "tcontext=u:object_r:sdcardfs:s0 tclass=file permissive=1 "
                + "Failure [INSTALL_FAILED_UPDATE_INCOMPATIBLE: Package com.ucarhu.demo "
                + "signatures do not match previously installed version; ignoring!]";
        String reason = AdbManager.installFailureReason(out);
        assertTrue(reason.contains("签名"));
        assertTrue(reason.contains("卸载") || reason.contains("包名"));
    }

    @Test
    public void explainsVersionDowngrade() {
        String reason = AdbManager.installFailureReason(
                "Failure [INSTALL_FAILED_VERSION_DOWNGRADE]");
        assertTrue(reason.contains("版本"));
    }
}
