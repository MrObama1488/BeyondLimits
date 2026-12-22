package dev.beyondlimits.integration.resources;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * Bounded structural validator for runtime PNG assets.
 *
 * <p>This validator intentionally accepts only non-interlaced RGBA8 PNG files.
 * It validates chunk ordering, CRCs, dimensions, and container integrity without
 * allocating a decoded image or depending on client rendering classes.</p>
 */
public final class PngAssetValidator {
    private static final byte[] SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };
    private static final Set<String> KNOWN_CRITICAL_CHUNKS =
            Set.of("IHDR", "PLTE", "IDAT", "IEND");

    private PngAssetValidator() {}

    public static Validation validate(InputStream input) throws IOException {
        return validate(input, Limits.defaults());
    }

    public static Validation validate(InputStream input, Limits limits) throws IOException {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(limits, "limits");

        byte[] png = readBounded(input, limits.maxFileBytes());
        if (png.length < 57) {
            throw new PngValidationException("PNG is too short to contain required chunks");
        }
        for (int i = 0; i < SIGNATURE.length; i++) {
            if (png[i] != SIGNATURE[i]) {
                throw new PngValidationException("Invalid PNG signature");
            }
        }

        ByteBuffer data = ByteBuffer.wrap(png).order(ByteOrder.BIG_ENDIAN);
        int offset = SIGNATURE.length;
        boolean firstChunk = true;
        boolean sawIdat = false;
        boolean idatEnded = false;
        boolean sawPlte = false;
        boolean sawIend = false;
        int width = 0;
        int height = 0;
        long idatBytes = 0L;
        ByteArrayOutputStream compressedData = new ByteArrayOutputStream();

        while (offset < png.length) {
            if (png.length - offset < 12) {
                throw new PngValidationException("Truncated PNG chunk header or CRC");
            }

            long unsignedLength = Integer.toUnsignedLong(data.getInt(offset));
            offset += 4;
            if (unsignedLength > Integer.MAX_VALUE || unsignedLength > png.length - offset - 8L) {
                throw new PngValidationException("PNG chunk length exceeds remaining file data");
            }
            int chunkLength = (int) unsignedLength;

            byte[] typeBytes = new byte[4];
            System.arraycopy(png, offset, typeBytes, 0, 4);
            offset += 4;
            String type = new String(typeBytes, StandardCharsets.US_ASCII);
            validateChunkType(type);

            int chunkDataOffset = offset;
            int crcOffset = chunkDataOffset + chunkLength;
            long expectedCrc = Integer.toUnsignedLong(data.getInt(crcOffset));
            CRC32 crc = new CRC32();
            crc.update(typeBytes);
            crc.update(png, chunkDataOffset, chunkLength);
            if (crc.getValue() != expectedCrc) {
                throw new PngValidationException("CRC mismatch in " + type + " chunk");
            }
            offset = crcOffset + 4;

            if (firstChunk) {
                if (!"IHDR".equals(type) || chunkLength != 13) {
                    throw new PngValidationException("IHDR must be the first chunk and contain 13 bytes");
                }
                width = data.getInt(chunkDataOffset);
                height = data.getInt(chunkDataOffset + 4);
                int bitDepth = Byte.toUnsignedInt(png[chunkDataOffset + 8]);
                int colorType = Byte.toUnsignedInt(png[chunkDataOffset + 9]);
                int compression = Byte.toUnsignedInt(png[chunkDataOffset + 10]);
                int filter = Byte.toUnsignedInt(png[chunkDataOffset + 11]);
                int interlace = Byte.toUnsignedInt(png[chunkDataOffset + 12]);

                if (width <= 0 || height <= 0
                        || width > limits.maxWidth() || height > limits.maxHeight()
                        || (long) width * height > limits.maxPixels()) {
                    throw new PngValidationException("PNG dimensions exceed configured limits");
                }
                if (bitDepth != 8 || colorType != 6) {
                    throw new PngValidationException("Only RGBA8 PNG assets are supported");
                }
                if (compression != 0 || filter != 0 || interlace != 0) {
                    throw new PngValidationException("Unsupported PNG compression, filter, or interlace mode");
                }
                firstChunk = false;
                continue;
            }

            if ("IHDR".equals(type)) {
                throw new PngValidationException("Duplicate IHDR chunk");
            }
            if ("PLTE".equals(type)) {
                if (sawPlte || sawIdat || chunkLength == 0 || chunkLength > 768 || chunkLength % 3 != 0) {
                    throw new PngValidationException("Invalid or misplaced PLTE chunk");
                }
                sawPlte = true;
            } else if ("IDAT".equals(type)) {
                if (idatEnded) {
                    throw new PngValidationException("IDAT chunks must be consecutive");
                }
                sawIdat = true;
                idatBytes += chunkLength;
                compressedData.write(png, chunkDataOffset, chunkLength);
            } else {
                if (sawIdat && !"IEND".equals(type)) {
                    idatEnded = true;
                }
                if (Character.isUpperCase(type.charAt(0)) && !KNOWN_CRITICAL_CHUNKS.contains(type)) {
                    throw new PngValidationException("Unknown critical PNG chunk: " + type);
                }
            }

            if ("IEND".equals(type)) {
                if (chunkLength != 0 || !sawIdat) {
                    throw new PngValidationException("Invalid IEND chunk or missing image data");
                }
                sawIend = true;
                if (offset != png.length) {
                    throw new PngValidationException("Unexpected bytes after IEND");
                }
                break;
            }
        }

        if (firstChunk || !sawIdat || !sawIend || idatBytes == 0L) {
            throw new PngValidationException("PNG is missing required IHDR, IDAT, or IEND data");
        }
        validateImageData(compressedData.toByteArray(), width, height);
        return new Validation(width, height, png.length, idatBytes, true);
    }


    /**
     * Inflates the concatenated IDAT zlib stream without retaining decoded pixels.
     * The expected output is derived from the validated dimensions and is therefore bounded
     * by Limits.maxPixels plus one filter byte per row.
     */
    private static void validateImageData(byte[] compressed, int width, int height)
            throws PngValidationException {
        long rowBytes = 1L + (long) width * 4L;
        long expectedBytes = rowBytes * height;
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(compressed);
            byte[] buffer = new byte[8192];
            long produced = 0L;
            while (!inflater.finished()) {
                int count;
                try {
                    count = inflater.inflate(buffer);
                } catch (DataFormatException exception) {
                    throw new PngValidationException("Invalid IDAT zlib stream: " + exception.getMessage());
                }
                if (count > 0) {
                    if (produced > expectedBytes - count) {
                        throw new PngValidationException("IDAT expands beyond the expected PNG scanline size");
                    }
                    for (int i = 0; i < count; i++) {
                        long position = produced + i;
                        if (position % rowBytes == 0 && Byte.toUnsignedInt(buffer[i]) > 4) {
                            throw new PngValidationException("Invalid PNG scanline filter type");
                        }
                    }
                    produced += count;
                } else if (inflater.needsDictionary()) {
                    throw new PngValidationException("IDAT zlib stream requires an unsupported dictionary");
                } else if (inflater.needsInput()) {
                    throw new PngValidationException("Truncated IDAT zlib stream");
                } else {
                    throw new PngValidationException("IDAT zlib stream made no progress");
                }
            }
            if (produced != expectedBytes) {
                throw new PngValidationException("IDAT scanline data length does not match PNG dimensions");
            }
            if (inflater.getRemaining() != 0) {
                throw new PngValidationException("Unexpected trailing bytes in IDAT zlib stream");
            }
        } finally {
            inflater.end();
        }
    }

    private static byte[] readBounded(InputStream input, int maxBytes) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream(Math.min(maxBytes, 8192));
        byte[] buffer = new byte[8192];
        int read;
        while ((read = input.read(buffer)) != -1) {
            if (output.size() > maxBytes - read) {
                throw new PngValidationException("PNG exceeds maximum file size of " + maxBytes + " bytes");
            }
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private static void validateChunkType(String type) throws PngValidationException {
        for (int i = 0; i < type.length(); i++) {
            char c = type.charAt(i);
            if (!((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z'))) {
                throw new PngValidationException("Invalid PNG chunk type");
            }
        }
        if (Character.isLowerCase(type.charAt(2))) {
            throw new PngValidationException("PNG reserved chunk-type bit must be zero");
        }
    }

    public record Limits(int maxWidth, int maxHeight, long maxPixels, int maxFileBytes) {
        public Limits {
            if (maxWidth <= 0 || maxHeight <= 0 || maxPixels <= 0L || maxFileBytes < 57) {
                throw new IllegalArgumentException("PNG validation limits must be positive and usable");
            }
        }

        public static Limits defaults() {
            return new Limits(4096, 4096, 16_777_216L, 32 * 1024 * 1024);
        }
    }

    /** Metadata proven by the PNG container; alpha pixel values are not decoded. */
    public record Validation(int width, int height, int fileBytes, long compressedImageBytes,
                             boolean hasAlphaChannel) {}

    public static final class PngValidationException extends IOException {
        public PngValidationException(String message) {
            super(message);
        }
    }
}
