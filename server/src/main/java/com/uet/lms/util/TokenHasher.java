package com.uet.lms.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

@Component
public class TokenHasher {
    private final String aesKeyBase64;
    private final SecureRandom random = new SecureRandom();

    public TokenHasher(@Value("${lms.token-aes-key:}") String aesKeyBase64) {
        this.aesKeyBase64 = aesKeyBase64;
    }

    public String hash(String raw) {
        if (raw == null) {
            return null;
        }
        if (aesKeyBase64 != null && !aesKeyBase64.isBlank()) {
            return "enc:" + encrypt(raw);
        }
        return "sha:" + sha256(raw);
    }

    public boolean matches(String raw, String stored) {
        if (raw == null || stored == null) {
            return false;
        }
        if (stored.startsWith("enc:")) {
            try {
                return raw.equals(decrypt(stored.substring(4)));
            } catch (Exception ex) {
                return false;
            }
        }
        String expected = stored.startsWith("sha:") ? stored.substring(4) : stored;
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                sha256(raw).getBytes(StandardCharsets.UTF_8));
    }

    public String sha256(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to hash token", ex);
        }
    }

    private String encrypt(String raw) {
        try {
            byte[] key = Base64.getDecoder().decode(aesKeyBase64);
            byte[] iv = new byte[12];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            byte[] encrypted = cipher.doFinal(raw.getBytes(StandardCharsets.UTF_8));
            ByteBuffer buffer = ByteBuffer.allocate(iv.length + encrypted.length);
            buffer.put(iv);
            buffer.put(encrypted);
            return Base64.getEncoder().encodeToString(buffer.array());
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to encrypt token", ex);
        }
    }

    private String decrypt(String payload) throws Exception {
        byte[] all = Base64.getDecoder().decode(payload);
        byte[] key = Base64.getDecoder().decode(aesKeyBase64);
        byte[] iv = new byte[12];
        byte[] encrypted = new byte[all.length - 12];
        System.arraycopy(all, 0, iv, 0, 12);
        System.arraycopy(all, 12, encrypted, 0, encrypted.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    }
}
