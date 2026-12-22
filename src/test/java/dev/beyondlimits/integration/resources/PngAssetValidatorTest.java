package dev.beyondlimits.integration.resources;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

import static org.junit.jupiter.api.Assertions.*;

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
        assertThrows(PngAssetValidator.PngValidationException.class,
                () -> PngAssetValidator.validate(new ByteArrayInputStream(png)));
    }

    @Test
    void rejectsCorruptedChunkCrc() throws Exception {
        byte[] png = minimalRgbaPng(1, 1);
        png[29] ^= 0x01;
        assertThrows(PngAssetValidator.PngValidationException.class,
                () -> PngAssetValidator.validate(new ByteArrayInputStream(png)));
    }

    @Test
    void rejectsNonRgba8ColorFormat() throws Exception {
        byte[] png = minimalRgbaPng(1, 1);
        png[25] = 2;
        rewriteChunkCrc(png, 12, 13);
        assertThrows(PngAssetValidator.PngValidationException.class,
                () -> PngAssetValidator.validate(new ByteArrayInputStream(png)));
    }

    @Test
    void rejectsDimensionsAboveConfiguredLimit() throws Exception {
        byte[] png = minimalRgbaPng(64, 64);
        PngAssetValidator.Limits limits = new PngAssetValidator.Limits(32, 32, 1024, 4096);
        assertThrows(PngAssetValidator.PngValidationException.class,
                () -> PngAssetValidator.validate(new ByteArrayInputStream(png), limits));
    }

    @Test
    void rejectsTruncatedFile() throws Exception {
        byte[] png = minimalRgbaPng(1, 1);
        byte[] truncated = java.util.Arrays.copyOf(png, png.length - 4);
        assertThrows(PngAssetValidator.PngValidationException.class,
                () -> PngAssetValidator.validate(new ByteArrayInputStream(truncated)));
    }

    private static byte[] minimalRgbaPng(int width, int height) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        output.write(new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});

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

        byte[] raw = new byte[height * (1 + width * 4)];
        byte[] compressed = deflate(raw);
        writeChunk(output, "IDAT", compressed);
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
            return java.util.Arrays.copyOf(buffer, length);
        } finally {
            deflater.end();
        }
    }

    private static void writeChunk(ByteArrayOutputStream output, String name, byte[] payload)
            throws IOException {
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

    private static void rewriteChunkCrc(byte[] png, int typeOffset, int payloadLength) {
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
