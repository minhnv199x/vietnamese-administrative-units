package vn.pmtn.vnadmin.address;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** SHA-256 hex of {@code wardCode + '\\n' + trim(text)}. */
public final class AddressHasher {

    private AddressHasher() {}

    public static String rawHash(String wardCode, String rawAddress) {
        return sha256(wardCode, rawAddress);
    }

    public static String normalizedHash(String wardCode, String normalizedAddress) {
        return sha256(wardCode, normalizedAddress);
    }

    private static String sha256(String wardCode, String text) {
        String payload = nullToEmpty(wardCode) + "\n" + nullToEmpty(text).trim();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
