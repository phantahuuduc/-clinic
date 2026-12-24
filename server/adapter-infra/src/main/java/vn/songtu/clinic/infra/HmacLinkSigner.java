package vn.songtu.clinic.infra;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import vn.songtu.clinic.application.clinical.out.LinkSigner;

/** Ký đường dẫn tải tệp. Khóa được dẫn xuất riêng, không dùng thẳng bí mật của JWT. */
public final class HmacLinkSigner implements LinkSigner {

    private static final String ALGORITHM = "HmacSHA256";
    private final SecretKeySpec key;

    public HmacLinkSigner(String secret) {
        key = new SecretKeySpec(mac(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM), "file-links"), ALGORITHM);
    }

    @Override
    public String sign(String value) { return HexFormat.of().formatHex(mac(key, value)); }

    @Override
    public boolean verify(String value, String signature) {
        return signature != null && MessageDigest.isEqual(sign(value).getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] mac(SecretKeySpec key, String value) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
