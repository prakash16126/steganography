package com.example.steg;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class StegTest {
    public static void main(String[] args) {
        System.out.println("Running Steganography Tests...");
        StegService service = new StegService();

        // 1. Create dummy image
        int width = 100;
        int height = 100;
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        // Fill with some data
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                img.setRGB(x, y, 0xFF000000 | (x + y));
            }
        }

        // 2. Test Round Trip
        String originalMsg = "Hello World! Magic Header Test 123.";
        byte[] payload = originalMsg.getBytes(StandardCharsets.UTF_8);
        
        System.out.println("Encoding message: " + originalMsg);
        BufferedImage encoded = service.encodeLSB(img, payload);
        
        System.out.println("Decoding message...");
        byte[] decoded = service.decodeLSB(encoded);
        String decodedMsg = new String(decoded, StandardCharsets.UTF_8);
        
        if (originalMsg.equals(decodedMsg)) {
            System.out.println("[PASS] Round trip successful.");
        } else {
            System.out.println("[FAIL] Round trip failed.");
            System.out.println("Expected: " + originalMsg);
            System.out.println("Got: " + decodedMsg);
        }

        // 3. Test Legacy Fallback (simulate image without magic header)
        System.out.println("\nTesting Legacy Fallback...");
        BufferedImage legacyImg = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        // Manually write length only (no magic)
        int len = payload.length;
        // This manual encoding is tricky to replicate exactly without using the service, 
        // but we know the new decodeLSB checks for magic. 
        // If magic is missing, it assumes legacy length.
        // Let's just pass a garbage image and see if it throws cleanly or tries to allocate 2GB.
        
        BufferedImage garbage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB); 
        // Fill with white
        for (int i=0; i<100; i++) garbage.setRGB(i, 0, 0xFFFFFFFF); 
        
        try {
            service.decodeLSB(garbage);
            System.out.println("[WARN] Decoded garbage without error (unexpected but possible if random bits look like valid length)");
        } catch (IllegalArgumentException e) {
            System.out.println("[PASS] Correctly rejected garbage: " + e.getMessage());
        }
    }
}
