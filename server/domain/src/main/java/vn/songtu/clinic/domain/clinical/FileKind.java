package vn.songtu.clinic.domain.clinical;

import java.util.Optional;

/** QT-15c: nhận dạng tệp bằng mấy byte đầu, không tin phần mở rộng. */
public enum FileKind {

    PDF("application/pdf", new int[] {0x25, 0x50, 0x44, 0x46, 0x2D}),
    JPG("image/jpeg", new int[] {0xFF, 0xD8, 0xFF}),
    PNG("image/png", new int[] {0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});

    public static final int MAX_BYTES = 10 * 1024 * 1024;
    public static final int MAX_PER_VISIT = 10;

    public final String mime;
    private final int[] signature;

    FileKind(String mime, int[] signature) {
        this.mime = mime;
        this.signature = signature;
    }

    public static Optional<FileKind> detect(byte[] content) {
        for (FileKind k : values()) if (k.matches(content)) return Optional.of(k);
        return Optional.empty();
    }

    private boolean matches(byte[] content) {
        if (content.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) if ((content[i] & 0xFF) != signature[i]) return false;
        return true;
    }
}
