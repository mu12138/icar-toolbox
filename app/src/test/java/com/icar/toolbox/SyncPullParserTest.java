package com.icar.toolbox;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SyncPullParserTest {

    private static byte[] packet(int id, byte[] payload) {
        ByteBuffer buf = ByteBuffer.allocate(8 + payload.length).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(id).putInt(payload.length).put(payload);
        return buf.array();
    }

    @Test
    public void writesDataAcrossSplitPacketsAndFinishesOnDone() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        SyncPullParser parser = new SyncPullParser(out);
        byte[] data = packet(SyncPullParser.ID_DATA, "APKDATA".getBytes());
        parser.feed(Arrays.copyOfRange(data, 0, 3));
        parser.feed(Arrays.copyOfRange(data, 3, data.length - 2));
        parser.feed(Arrays.copyOfRange(data, data.length - 2, data.length));
        parser.feed(packet(SyncPullParser.ID_DONE, new byte[0]));

        assertArrayEquals("APKDATA".getBytes(), out.toByteArray());
        assertTrue(parser.isDone());
        assertNull(parser.error());
        assertEquals(7, parser.total());
    }

    @Test
    public void handlesMultipleDataPacketsAndTrailingDone() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        SyncPullParser parser = new SyncPullParser(out);
        parser.feed(packet(SyncPullParser.ID_DATA, "hello ".getBytes()));
        assertFalse(parser.isDone());
        parser.feed(packet(SyncPullParser.ID_DATA, "world".getBytes()));
        parser.feed(packet(SyncPullParser.ID_DONE, new byte[0]));

        assertEquals("hello world", out.toString());
        assertEquals(11, parser.total());
        assertNull(parser.error());
    }

    @Test
    public void capturesFailMessage() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        SyncPullParser parser = new SyncPullParser(out);
        parser.feed(packet(SyncPullParser.ID_FAIL, "open failed: EACCES".getBytes()));

        assertTrue(parser.isDone());
        assertNotNull(parser.error());
        assertTrue(parser.error().contains("EACCES"));
        assertEquals(0, out.size());
    }
}
