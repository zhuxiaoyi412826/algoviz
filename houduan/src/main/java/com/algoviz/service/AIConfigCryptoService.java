package com.algoviz.service;

import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class AIConfigCryptoService {

    private static final String MASTER_KEY_ENV = "AI_CONFIG_MASTER_KEY";
    private static final int KEY_LENGTH = 32;
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH = 128;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    public String encrypt(String plainText) {
        try {
            byte[] iv = new byte[IV_LENGTH];
            SECURE_RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(masterKey(), "AES"), new GCMParameterSpec(TAG_LENGTH, iv));
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + encrypted.length)
                    .put(iv)
                    .put(encrypted)
                    .array());
        } catch (GeneralSecurityException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "API Key 加密失败");
        }
    }

    public String decrypt(String encryptedText) {
        try {
            byte[] data = Base64.getDecoder().decode(encryptedText);
            if (data.length <= IV_LENGTH + 16) {
                throw new IllegalArgumentException("Invalid encrypted data");
            }
            ByteBuffer buffer = ByteBuffer.wrap(data);
            byte[] iv = new byte[IV_LENGTH];
            buffer.get(iv);
            byte[] encrypted = new byte[buffer.remaining()];
            buffer.get(encrypted);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(masterKey(), "AES"), new GCMParameterSpec(TAG_LENGTH, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "API Key 解密失败，请检查 AI 主密钥配置");
        }
    }

    private byte[] masterKey() {
        String encodedKey = System.getenv(MASTER_KEY_ENV);
        if (encodedKey == null || encodedKey.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,
                    "未配置环境变量 AI_CONFIG_MASTER_KEY（Base64 编码的 32 字节主密钥）");
        }
        final byte[] key;
        try {
            key = Base64.getDecoder().decode(encodedKey.trim());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "AI_CONFIG_MASTER_KEY 不是有效的 Base64 编码");
        }
        if (key.length != KEY_LENGTH) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "AI_CONFIG_MASTER_KEY 解码后必须为 32 字节");
        }
        return key;
    }
}
