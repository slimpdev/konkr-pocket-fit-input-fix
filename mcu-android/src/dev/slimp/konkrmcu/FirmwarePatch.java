package dev.slimp.konkrmcu;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Exact KR02 B stock v8 -> v8.1 Alpha 6 transformation; never touches hardware. */
public final class FirmwarePatch {
    public static final int SIZE = 58568, OFFSET = 0x8828;
    public static final String STOCK_SHA = "fd48a4b0852e3f888874cf1acce4ca2cfd7225ad3b40581e144d69a6a9f1e3cd";
    public static final String PATCH_SHA = "23b688c47f481ba1128fb61a805c63d131a9853380eaef96dc46b8e81dad0ff3";
    private FirmwarePatch() {}
    public static String sha256(byte[] input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(input);
            StringBuilder result = new StringBuilder(64);
            for (byte b : digest) result.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
            return result.toString();
        } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
    public static byte[] apply(byte[] stock) {
        if (stock.length != SIZE || !STOCK_SHA.equals(sha256(stock)))
            throw new IllegalArgumentException("Not the exact original KR02 B stock v8 image");
        if (stock[OFFSET] != 0x48 || stock[OFFSET + 1] != 0x43)
            throw new IllegalArgumentException("Unexpected instruction");
        byte[] candidate = stock.clone();
        candidate[OFFSET] = 0x20;
        candidate[OFFSET + 1] = 0x20;
        if (!PATCH_SHA.equals(sha256(candidate))) throw new IllegalStateException("Patched image SHA-256 mismatch");
        return candidate;
    }
}
