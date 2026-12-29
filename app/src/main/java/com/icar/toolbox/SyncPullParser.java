package com.icar.toolbox;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.concurrent.CountDownLatch;

/**
 * 解析 adb sync RECV 响应：DATA 头 + 数据 ... DONE / FAIL。
 * 数据可能被拆在多个 ADB WRTE 包里，这里按字节流续接。
 */
final class SyncPullParser {

    static final int ID_DATA = 0x41544144; // "DATA"
    static final int ID_DONE = 0x454E4F44; // "DONE"
    static final int ID_FAIL = 0x4C494146; // "FAIL"

    private final OutputStream out;
    private final byte[] header = new byte[8];
    private int headerPos;
    private int dataRemaining;
    private int failRemaining;
    private final ByteArrayOutputStream failMessage = new ByteArrayOutputStream();

    final CountDownLatch finishLatch = new CountDownLatch(1);
    private boolean ok;
    private String error;
    private long total;

    SyncPullParser(OutputStream out) {
        this.out = out;
    }

    void feed(byte[] data) {
        if (data == null || isDone()) return;
        int pos = 0;
        try {
            while (pos < data.length && !isDone()) {
                if (failRemaining > 0) {
                    int take = Math.min(failRemaining, data.length - pos);
                    failMessage.write(data, pos, take);
                    failRemaining -= take;
                    pos += take;
                    if (failRemaining == 0) {
                        fail("车机拒绝读取文件: " + new String(failMessage.toByteArray(), "UTF-8"));
                    }
                    continue;
                }
                if (dataRemaining > 0) {
                    int take = Math.min(dataRemaining, data.length - pos);
                    out.write(data, pos, take);
                    dataRemaining -= take;
                    total += take;
                    pos += take;
                    continue;
                }
                int take = Math.min(8 - headerPos, data.length - pos);
                System.arraycopy(data, pos, header, headerPos, take);
                headerPos += take;
                pos += take;
                if (headerPos == 8) {
                    headerPos = 0;
                    int id = getInt(header, 0);
                    int len = getInt(header, 4);
                    if (id == ID_DATA) {
                        if (len < 0 || len > 8 * 1024 * 1024) {
                            fail("数据包长度异常: " + len);
                            return;
                        }
                        dataRemaining = len;
                    } else if (id == ID_DONE) {
                        ok = true;
                        finishLatch.countDown();
                        return;
                    } else if (id == ID_FAIL) {
                        if (len < 0 || len > 4096) {
                            fail("车机拒绝读取文件");
                            return;
                        }
                        if (len == 0) {
                            fail("车机拒绝读取文件");
                            return;
                        }
                        failRemaining = len;
                        failMessage.reset();
                    } else {
                        fail("未知 sync 响应: 0x" + Integer.toHexString(id));
                        return;
                    }
                }
            }
        } catch (IOException e) {
            fail("写入本地文件失败: " + e.getMessage());
        }
    }

    /** 连接断开或读取线程失败时由 AdbManager 调用 */
    void fail(String message) {
        if (isDone()) return;
        error = message == null ? "拉取失败" : message;
        finishLatch.countDown();
    }

    boolean isDone() {
        return ok || error != null;
    }

    boolean isOk() {
        return ok;
    }

    String error() {
        return error;
    }

    long total() {
        return total;
    }

    private static int getInt(byte[] buf, int offset) {
        return (buf[offset] & 0xFF)
                | ((buf[offset + 1] & 0xFF) << 8)
                | ((buf[offset + 2] & 0xFF) << 16)
                | ((buf[offset + 3] & 0xFF) << 24);
    }
}
