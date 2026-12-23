package cn.coderule.common.util.io.binary;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import org.apache.commons.codec.DecoderException;
import org.junit.jupiter.api.Test;

public class ByteUtilTest {

    @Test
    public void encodeHexStringDefaultsToLowerCase() {
        byte[] data = {0x00, (byte) 0xab, (byte) 0xff};

        assertEquals("00abff", ByteUtil.encodeHexString(data));
        assertEquals("00ABFF", ByteUtil.encodeHexString(data, false));
    }

    @Test
    public void toByteLongIsBigEndian() {
        assertArrayEquals(new byte[]{1, 2, 3, 4, 5, 6, 7, 8}, ByteUtil.toByte(0x0102030405060708L));
    }

    @Test
    public void setAndGetBit() {
        assertEquals(1, ByteUtil.setBit(0, 0, true));
        assertEquals(Integer.MIN_VALUE, ByteUtil.setBit(0, 31, true), "bit 31 is the sign bit");
        assertEquals(0xef, ByteUtil.setBit(0xff, 4, false));
        assertTrue(ByteUtil.getBit(ByteUtil.setBit(0, 7, true), 7));

        for (int bit = 0; bit < 32; bit++) {
            int value = ByteUtil.setBit(0, bit, true);
            assertTrue(ByteUtil.getBit(value, bit), "bit " + bit + " is set");
            assertEquals(0, ByteUtil.setBit(value, bit, false), "bit " + bit + " is cleared again");
        }
    }

    @Test
    public void cleanBufferAcceptsAnyBuffer() {
        ByteUtil.cleanBuffer(ByteBuffer.allocate(8));
        ByteUtil.cleanBuffer(ByteBuffer.allocateDirect(8));
    }

    @Test
    public void directBufferAddressIsZeroForHeapBuffers() {
        assertNotEquals(0L, ByteUtil.directBufferAddress(ByteBuffer.allocateDirect(8)));
        assertEquals(0L, ByteUtil.directBufferAddress(ByteBuffer.allocate(8)));
    }

    @Test
    public void decodeHexReadsBothCases() {
        assertArrayEquals(new byte[]{0x00, (byte) 0xab, (byte) 0xff}, ByteUtil.decodeHex("00aBFF"));

        byte[] data = new byte[256];
        new Random(7).nextBytes(data);
        assertArrayEquals(data, ByteUtil.decodeHex(ByteUtil.encodeHexString(data)));
        assertArrayEquals(data, ByteUtil.decodeHex(ByteUtil.encodeHexString(data, false)));
    }

    @Test
    public void decodeHexReturnsEmptyForEmptyAndNullForNull() {
        assertEquals(0, ByteUtil.decodeHex("").length);
        assertNull(ByteUtil.decodeHex(null));
    }

    @Test
    public void decodeHexRejectsAnOddNumberOfDigits() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ByteUtil.decodeHex("abc"));

        assertTrue(e.getCause() instanceof DecoderException, "the codec exception is kept as the cause");
    }

    @Test
    public void decodeHexRejectsNonHexCharacters() {
        assertThrows(IllegalArgumentException.class, () -> ByteUtil.decodeHex("00zz"));
        assertThrows(IllegalArgumentException.class, () -> ByteUtil.decodeHex("00 ff"));
    }

    @Test
    public void toByteIntegerAndShortAreBigEndian() {
        assertArrayEquals(new byte[]{1, 2, 3, 4}, ByteUtil.toByte(0x01020304));
        assertArrayEquals(new byte[]{1, 2}, ByteUtil.toByte((short) 0x0102));

        // the literal type picks the width: 4 bytes for an int, 8 for a long, 2 for a short
        assertEquals(4, ByteUtil.toByte(1).length);
        assertEquals(8, ByteUtil.toByte(1L).length);
        assertEquals(2, ByteUtil.toByte((short) 1).length);
    }

    @Test
    public void toLongIntShortReadBackWhatToByteWrote() {
        long[] longs = {0L, 1L, -1L, Long.MIN_VALUE, Long.MAX_VALUE, 0x0102030405060708L};
        for (long value : longs) {
            assertEquals(value, ByteUtil.toLong(ByteUtil.toByte(value)));
        }
        int[] ints = {0, 1, -1, Integer.MIN_VALUE, Integer.MAX_VALUE};
        for (int value : ints) {
            assertEquals(value, ByteUtil.toInt(ByteUtil.toByte(value)));
        }
        short[] shorts = {0, 1, -1, Short.MIN_VALUE, Short.MAX_VALUE};
        for (short value : shorts) {
            assertEquals(value, ByteUtil.toShort(ByteUtil.toByte(value)));
        }
    }

    @Test
    public void toLongIntShortReadTheFirstBytes() {
        assertEquals(0x0102030405060708L, ByteUtil.toLong(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9}));
        assertEquals(0x01020304, ByteUtil.toInt(new byte[]{1, 2, 3, 4, 5, 6}));
        assertEquals((short) 0x0102, ByteUtil.toShort(new byte[]{1, 2, 3, 4}));
    }

    @Test
    public void toLongIntShortRejectShortArraysAndNull() {
        assertThrows(BufferUnderflowException.class, () -> ByteUtil.toLong(new byte[7]));
        assertThrows(BufferUnderflowException.class, () -> ByteUtil.toInt(new byte[3]));
        assertThrows(BufferUnderflowException.class, () -> ByteUtil.toShort(new byte[1]));
        assertThrows(NullPointerException.class, () -> ByteUtil.toLong(null));
        assertThrows(NullPointerException.class, () -> ByteUtil.toInt(null));
        assertThrows(NullPointerException.class, () -> ByteUtil.toShort(null));
    }

    @Test
    public void swappedReadersAreLittleEndian() {
        byte[] data = {1, 2, 3, 4, 5, 6, 7, 8};

        assertEquals(513, ByteUtil.readSwappedShort(data, 0), "the least significant byte comes first");
        assertEquals(67305985, ByteUtil.readSwappedInteger(data, 0));
        assertEquals(578437695752307201L, ByteUtil.readSwappedLong(data, 0));
    }

    @Test
    public void swappedWritersRoundTripAtAnOffset() {
        byte[] data = new byte[16];

        ByteUtil.writeSwappedShort(data, 1, (short) 0x0102);
        ByteUtil.writeSwappedInteger(data, 4, 0x01020304);
        ByteUtil.writeSwappedLong(data, 8, 0x0102030405060708L);

        assertEquals((short) 0x0102, ByteUtil.readSwappedShort(data, 1));
        assertEquals(0x01020304, ByteUtil.readSwappedInteger(data, 4));
        assertEquals(0x0102030405060708L, ByteUtil.readSwappedLong(data, 8));
        assertArrayEquals(
            new byte[]{0, 2, 1, 0, 4, 3, 2, 1, 8, 7, 6, 5, 4, 3, 2, 1},
            data,
            "bytes outside the written ranges are untouched"
        );
    }

    @Test
    public void littleEndianIsTheReverseOfBigEndian() {
        byte[] big = ByteUtil.toByte(0x01020304);
        byte[] little = new byte[4];
        ByteUtil.writeSwappedInteger(little, 0, 0x01020304);

        assertArrayEquals(new byte[]{big[3], big[2], big[1], big[0]}, little);
    }

    @Test
    public void hexDumpRendersOffsetHexAndAscii() {
        String eol = System.lineSeparator();

        assertEquals(
            "00000000 48 65 6C 6C 6F " + " ".repeat(33) + "Hello" + eol,
            ByteUtil.hexDump("Hello".getBytes(StandardCharsets.US_ASCII))
        );
    }

    @Test
    public void hexDumpUsesOneLinePer16Bytes() {
        String dump = ByteUtil.hexDump(new byte[20]);

        assertEquals(2, dump.lines().count());
        assertTrue(dump.startsWith("00000000 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 "), "the first line holds 16 bytes");
        assertTrue(dump.contains("00000010 00 00 00 00 "), "the second line carries the offset of 16");
    }

    @Test
    public void hexDumpOfNothingIsEmpty() {
        assertEquals("", ByteUtil.hexDump(new byte[0]));
        assertThrows(NullPointerException.class, () -> ByteUtil.hexDump(null));
    }
}
