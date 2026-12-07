package com.hospital.sanjose.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.bouncycastle.crypto.generators.SCrypt;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

public final class WerkzeugCompatiblePasswordEncoder implements PasswordEncoder {
    private static final Pattern SCRYPT_METHOD =
            Pattern.compile("scrypt:(\\d+):(\\d+):(\\d+)");
    private static final Pattern PBKDF2_METHOD =
            Pattern.compile("pbkdf2:(sha256|sha512)(?::(\\d+))?");
    private static final int MAX_SCRYPT_COST = 131_072;
    private static final int MAX_PBKDF2_ITERATIONS = 2_000_000;

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(12);

    @Override
    public String encode(CharSequence rawPassword) {
        return bcrypt.encode(rawPassword);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }
        if (isBcrypt(encodedPassword)) {
            return bcrypt.matches(rawPassword, encodedPassword);
        }

        String[] parts = encodedPassword.split("\\$", -1);
        if (parts.length != 3 || parts[0].length() > 64
                || parts[1].isEmpty() || parts[1].length() > 128
                || !isValidHex(parts[2])) {
            return false;
        }

        Matcher scrypt = SCRYPT_METHOD.matcher(parts[0]);
        if (scrypt.matches()) {
            return matchesScrypt(rawPassword, parts[1], parts[2], scrypt);
        }

        Matcher pbkdf2 = PBKDF2_METHOD.matcher(parts[0]);
        if (pbkdf2.matches()) {
            return matchesPbkdf2(rawPassword, parts[1], parts[2], pbkdf2);
        }
        return false;
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
        if (!isBcrypt(encodedPassword)) {
            return true;
        }
        return bcrypt.upgradeEncoding(encodedPassword);
    }

    private boolean matchesScrypt(
            CharSequence rawPassword, String salt, String expectedHex, Matcher method) {
        int cost = parseInt(method.group(1));
        int blockSize = parseInt(method.group(2));
        int parallelization = parseInt(method.group(3));
        if (cost < 2 || cost > MAX_SCRYPT_COST || (cost & (cost - 1)) != 0
                || blockSize < 1 || blockSize > 16
                || (long) cost * blockSize > 262_144
                || parallelization < 1 || parallelization > 2
                || expectedHex.length() > 128) {
            return false;
        }

        byte[] expected = HexFormat.of().parseHex(expectedHex);
        byte[] actual = SCrypt.generate(
                rawPassword.toString().getBytes(StandardCharsets.UTF_8),
                salt.getBytes(StandardCharsets.UTF_8),
                cost,
                blockSize,
                parallelization,
                expected.length);
        return MessageDigest.isEqual(actual, expected);
    }

    private boolean matchesPbkdf2(
            CharSequence rawPassword, String salt, String expectedHex, Matcher method) {
        int iterations = method.group(2) == null ? 1_000_000 : parseInt(method.group(2));
        if (iterations < 1 || iterations > MAX_PBKDF2_ITERATIONS
                || expectedHex.length() > 128) {
            return false;
        }

        byte[] expected = HexFormat.of().parseHex(expectedHex);
        String algorithm = "Hmac" + method.group(1).toUpperCase();
        byte[] actual = pbkdf2(
                rawPassword.toString().getBytes(StandardCharsets.UTF_8),
                salt.getBytes(StandardCharsets.UTF_8),
                iterations,
                expected.length,
                algorithm);
        return MessageDigest.isEqual(actual, expected);
    }

    private static byte[] pbkdf2(
            byte[] password, byte[] salt, int iterations, int keyLength, String algorithm) {
        try {
            Mac mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(password, algorithm));
            int digestLength = mac.getMacLength();
            byte[] derivedKey = new byte[keyLength];
            int blocks = (keyLength + digestLength - 1) / digestLength;

            for (int block = 1; block <= blocks; block++) {
                mac.update(salt);
                byte[] current = mac.doFinal(ByteBuffer.allocate(Integer.BYTES).putInt(block).array());
                byte[] result = current.clone();
                for (int iteration = 1; iteration < iterations; iteration++) {
                    current = mac.doFinal(current);
                    for (int index = 0; index < result.length; index++) {
                        result[index] ^= current[index];
                    }
                }
                int offset = (block - 1) * digestLength;
                System.arraycopy(result, 0, derivedKey, offset,
                        Math.min(digestLength, keyLength - offset));
            }
            return derivedKey;
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("El algoritmo PBKDF2 no esta disponible.", exception);
        }
    }

    private static boolean isBcrypt(String encodedPassword) {
        return encodedPassword.startsWith("$2a$")
                || encodedPassword.startsWith("$2b$")
                || encodedPassword.startsWith("$2y$");
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    private static boolean isValidHex(String value) {
        return !value.isEmpty()
                && value.length() % 2 == 0
                && value.length() <= 128
                && value.matches("[0-9a-fA-F]+");
    }
}
