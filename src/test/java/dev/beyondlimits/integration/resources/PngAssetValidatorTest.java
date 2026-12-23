package dev.beyondlimits.integration.resources;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PngAssetValidatorTest {
    @Test
    void acceptsValidRgba8PngAndReportsMetadata() throws Exception {
        byte[] png = minimalRgbaPng(32, 16);

        PngAssetValidator.Validation result =
                PngAssetValidator.validate(new ByteArrayInputStream(png));

        assertEquals(32, result.width());
        assertEquals(16, result.height());
        assertEquals(png.length, result.fileBytes());
        assertTrue(result.compressedImageBytes() > 0);
        assertTrue(result.hasAlphaChannel());
    }

    @Test
    void rejectsInvalidSignature() throws Exception {
        byte[] png = minimalRgbaPng(1, 1);
        png[0] = 0;

        assertInvalid(png);
    }

    @Test
    void rejectsCorruptedChunkCrc() throws Exception {
        byte[] png = minimalRgbaPng(1, 1);
        png[29] ^= 0x01;

        assertInvalid(png);
    }

    @Test
    void rejectsNonRgba8ColorFormat() throws Exception {
        byte[] png = minimalRgbaPng(1, 1);
        png[25] = 2;
        rewriteChunkCrc(png, 12, 13);

        assertInvalid(png);
    }

    @Test
    void rejectsDimensionsAboveConfiguredLimit() throws Exception {
        byte[] png = minimalRgbaPng(64, 64);
        PngAssetValidator.Limits limits =
                new PngAssetValidator.Limits(32, 32, 1024, 4096);

        assertThrows(PngAssetValidator.PngValidationException.class,
                () -> PngAssetValidator.validate(new ByteArrayInputStream(png), limits));
    }

    @Test
    void rejectsCorruptIdatZlibStream() throws Exception {
        byte[] png = minimalRgbaPng(1, 1);
        int idatOffset = findChunk(png, "IDAT");
        png[idatOffset + 8] ^= 0x7F;
        rewriteChunkCrcAt(png, idatOffset);

        assertInvalid(png);
    }

    @Test
    void rejectsInflatedScanlineLengthMismatch() throws Exception {
        byte[] png = pngWithRawData(1, 1, new byte[4]);

        assertInvalid(png);
    }

    @Test
    void rejectsDuplicateIhdr() throws Exception {
        byte[] png = minimalRgbaPng(1, 1);
        byte[] duplicateHeader =
                chunk("IHDR", Arrays.copyOfRange(png, 16, 29));
        byte[] malformed = insert(png, 33, duplicateHeader);

        assertInvalid(malformed);
    }

    @Test
    void rejectsMissingIend() throws Exception {
        byte[] png = minimalRgbaPng(1, 1);
        byte[] malformed = Arrays.copyOf(png, png.length - 12);

        assertInvalid(malformed);
    }

    @Test
    void rejectsUnknownCriticalChunk() throws Exception {
        byte[] png = minimalRgbaPng(1, 1);
        byte[] unknownCriticalChunk = chunk("ABCD", new byte[0]);
        byte[] malformed = insert(png, 33, unknownCriticalChunk);

        assertInvalid(malformed);
    }

    @Test
    void rejectsNonConsecutiveIdatChunks() throws Exception {
        byte[] png = minimalRgbaPng(1, 1);
        int idatOffset = findChunk(png, "IDAT");
        int payloadLength = readInt(png, idatOffset);
        int payloadStart = idatOffset + 8;
        int split = Math.max(1, payloadLength / 2);

        byte[] firstIdat = chunk("IDAT",
                Arrays.copyOfRange(png, payloadStart, payloadStart + split));
        byte[] ancillary = chunk("tEXt", new byte[]{'k', 0, 'v'});
        byte[] secondIdat = chunk("IDAT",
                Arrays.copyOfRange(png, payloadStart + split, payloadStart + payloadLength));

        byte[] prefix = Arrays.copyOfRange(png, 0, idatOffset);
        byte[] suffix = Arrays.copyOfRange(
                png, payloadStart + payloadLength + 4, png.length);
        byte[] malformed = concat(prefix, firstIdat, ancillary, secondIdat, suffix);

        assertInvalid(malformed);
    }

    @Test
    void rejectsTruncatedFile() throws Exception {
        byte[] png = minimalRgbaPng(1, 1);
        byte[] truncated = Arrays.copyOf(png, png.length - 4);

        assertInvalid(truncated);
    }

    private static void assertInvalid(byte[] png) {
        assertThrows(PngAssetValidator.PngValidationException.class,
                () -> PngAssetValidator.validate(new ByteArrayInputStream(png)));
    }

    private static byte[] minimalRgbaPng(int width, int height) throws IOException {
        return pngWithRawData(width, height,
                new byte[height * (1 + width * 4)]);
    }

    private static byte[] pngWithRawData(int width, int height, byte[] raw)
            throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        output.write(new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        });

        ByteArrayOutputStream header = new ByteArrayOutputStream();
        DataOutputStream headerData = new DataOutputStream(header);
        headerData.writeInt(width);
        headerData.writeInt(height);
        headerData.writeByte(8);
        headerData.writeByte(6);
        headerData.writeByte(0);
        headerData.writeByte(0);
        headerData.writeByte(0);

        writeChunk(output, "IHDR", header.toByteArray());
        writeChunk(output, "IDAT", deflate(raw));
        writeChunk(output, "IEND", new byte[0]);
        return output.toByteArray();
    }

    private static byte[] deflate(byte[] raw) {
        Deflater deflater = new Deflater();
        try {
            deflater.setInput(raw);
            deflater.finish();
            byte[] buffer = new byte[raw.length + 64];
            int length = deflater.deflate(buffer);
            return Arrays.copyOf(buffer, length);
        } finally {
            deflater.end();
        }
    }

    private static byte[] chunk(String name, byte[] payload) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        writeChunk(output, name, payload);
        return output.toByteArray();
    }

    private static void writeChunk(
            ByteArrayOutputStream output, String name, byte[] payload) throws IOException {
        DataOutputStream data = new DataOutputStream(output);
        byte[] type = name.getBytes(StandardCharsets.US_ASCII);
        data.writeInt(payload.length);
        data.write(type);
        data.write(payload);

        CRC32 crc = new CRC32();
        crc.update(type);
        crc.update(payload);
        data.writeInt((int) crc.getValue());
    }

    private static byte[] insert(byte[] source, int offset, byte[] addition) {
        return concat(
                Arrays.copyOfRange(source, 0, offset),
                addition,
                Arrays.copyOfRange(source, offset, source.length));
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            output.writeBytes(part);
        }
        return output.toByteArray();
    }

    private static int findChunk(byte[] png, String name) {
        int offset = 8;
        while (offset + 12 <= png.length) {
            int length = readInt(png, offset);
            if (name.equals(new String(
                    png, offset + 4, 4, StandardCharsets.US_ASCII))) {
                return offset;
            }
            offset += 12 + length;
        }
        throw new AssertionError("Missing chunk " + name);
    }

    private static int readInt(byte[] bytes, int offset) {
        return ((bytes[offset] & 0xFF) << 24)
                | ((bytes[offset + 1] & 0xFF) << 16)
                | ((bytes[offset + 2] & 0xFF) << 8)
                | (bytes[offset + 3] & 0xFF);
    }

    private static void rewriteChunkCrcAt(byte[] png, int chunkOffset) {
        int payloadLength = readInt(png, chunkOffset);
        rewriteChunkCrc(png, chunkOffset + 4, payloadLength);
    }

    private static void rewriteChunkCrc(
            byte[] png, int typeOffset, int payloadLength) {
        CRC32 crc = new CRC32();
        crc.update(png, typeOffset, 4 + payloadLength);

        int crcOffset = typeOffset + 4 + payloadLength;
        int value = (int) crc.getValue();
        png[crcOffset] = (byte) (value >>> 24);
        png[crcOffset + 1] = (byte) (value >>> 16);
        png[crcOffset + 2] = (byte) (value >>> 8);
        png[crcOffset + 3] = (byte) value;
    }
}
