package com.example.steg;

import java.awt.image.BufferedImage;

public class StegService {

    private static final int MAGIC = 0x53544547; // "STEG"

    public BufferedImage encodeLSB(BufferedImage src, byte[] payload) {
        if (src == null) throw new IllegalArgumentException("Image is null");
        if (payload == null) payload = new byte[0];

        int width = src.getWidth();
        int height = src.getHeight();
        // 32 bits magic + 32 bits length + payload bits
        int neededBits = 32 + 32 + payload.length * 8;
        int capacityBits = width * height * 3;

        if (neededBits > capacityBits) {
            throw new IllegalArgumentException("Message too large for this image. Capacity=" + capacityBits + " bits, needed=" + neededBits);
        }

        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

        // Prepare bits: MAGIC + Length + Payload
        BitStream stream = new BitStream(neededBits);
        stream.add(MAGIC, 32);
        stream.add(payload.length, 32);
        for (byte b : payload) {
            stream.add(b, 8);
        }

        int bitIdx = 0;
        int totalBits = stream.size();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int argb = src.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = (argb) & 0xFF;

                if (bitIdx < totalBits) r = (r & 0xFE) | stream.get(bitIdx++);
                if (bitIdx < totalBits) g = (g & 0xFE) | stream.get(bitIdx++);
                if (bitIdx < totalBits) b = (b & 0xFE) | stream.get(bitIdx++);

                int newArgb = (a << 24) | (r << 16) | (g << 8) | b;
                out.setRGB(x, y, newArgb);
            }
        }
        return out;
    }

    public byte[] decodeLSB(BufferedImage img) {
        if (img == null) throw new IllegalArgumentException("Image is null");

        int width = img.getWidth();
        int height = img.getHeight();
        int capacityBits = width * height * 3;

        // Extract all LSBs into a stream reader
        // For efficiency, we can read on demand, but a simple reader is easier to reason about 
        // given we need to look for a magic validity.
        
        long maxHeaderBits = 64; // Magic (32) + Len (32)
        if (capacityBits < maxHeaderBits) throw new IllegalArgumentException("Image too small");

        LsbReader reader = new LsbReader(img);
        
        // Try to read Magic
        int magic = reader.readInt(32);
        
        int length;
        if (magic == MAGIC) {
            // New format
            length = reader.readInt(32);
        } else {
            // Legacy format or garbage. Fallback: Assume first 32 bits were length.
            // In legacy, the first 32 bits ARE the length. We just read them as 'magic'.
            length = magic;
            // Note: If 'magic' was actually garbage data, 'length' might be huge.
            // We need sanity checks.
        }

        // Sanity check on length
        if (length < 0 || length > 200_000_000) { // arbitrary sanity limit (200MB)
            throw new IllegalArgumentException("Invalid message length detected: " + length + ". Image might not contain a message.");
        }
        
        long neededDataBits = (long) length * 8;
        // Verify we have enough remaining bits
        // If legacy: we read 32 bits (length), so remaining capacity is capacity - 32
        // If new: we read 64 bits (magic + length), so remaining is capacity - 64
        // The reader tracks current position.
        
        if (reader.remaining() < neededDataBits) {
             throw new IllegalArgumentException("Header indicates " + length + " bytes, but image isn't large enough.");
        }

        byte[] data = new byte[length];
        for (int i = 0; i < length; i++) {
            data[i] = (byte) reader.readInt(8);
        }
        return data;
    }

    // Helper to manage checking/setting bits
    private static class BitStream {
        private final int[] bits;
        private int count = 0;

        public BitStream(int capacity) {
            bits = new int[capacity];
        }
        public void add(int value, int numBits) {
            for (int i = numBits - 1; i >= 0; i--) {
                bits[count++] = (value >>> i) & 1;
            }
        }
        public int get(int idx) { return bits[idx]; }
        public int size() { return count; }
    }

    private static class LsbReader {
        private final BufferedImage img;
        private final int width, height;
        private int x = 0, y = 0, ch = 0; // 0=r, 1=g, 2=b

        public LsbReader(BufferedImage img) {
            this.img = img;
            this.width = img.getWidth();
            this.height = img.getHeight();
        }

        public int readInt(int bits) {
            int val = 0;
            for (int i = 0; i < bits; i++) {
                if (y >= height) throw new IndexOutOfBoundsException("End of image reached");
                int rgb = img.getRGB(x, y);
                int bit = 0;
                if (ch == 0) bit = (rgb >> 16) & 1;
                else if (ch == 1) bit = (rgb >> 8) & 1;
                else bit = rgb & 1;

                val = (val << 1) | bit;
                advance();
            }
            return val;
        }
        
        public long remaining() {
             long total = (long) width * height * 3;
             long used = (long) y * width * 3 + x * 3 + ch;
             return total - used;
        }

        private void advance() {
            ch++;
            if (ch > 2) {
                ch = 0;
                x++;
                if (x >= width) {
                    x = 0;
                    y++;
                }
            }
        }
    }
}
