package vn.songtu.clinic.infra;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import vn.songtu.clinic.application.clinical.out.FileStore;

/** Tệp y tế nằm ngoài thư mục web, chỉ đọc được qua liên kết đã ký. */
public final class DiskFileStore implements FileStore {

    private final Path root;

    public DiskFileStore(Path root) { this.root = root.toAbsolutePath().normalize(); }

    @Override
    public void put(String key, byte[] content) {
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Path temp = Files.createTempFile(target.getParent(), "tai-len", ".tmp");
            Files.write(temp, content);
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE); // không bao giờ có tệp dở dang mang tên thật
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public byte[] get(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path resolve(String key) {
        Path p = root.resolve(key).normalize();
        if (!p.startsWith(root)) throw new IllegalArgumentException("Khóa tệp không hợp lệ.");
        return p;
    }
}
