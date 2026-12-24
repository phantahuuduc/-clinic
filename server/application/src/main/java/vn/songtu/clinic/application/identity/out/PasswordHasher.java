package vn.songtu.clinic.application.identity.out;

public interface PasswordHasher {

    String hash(String raw);

    boolean matches(String raw, String hash);
}
