package vn.songtu.clinic.infra;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import vn.songtu.clinic.application.identity.out.PasswordHasher;

public final class BcryptPasswordHasher implements PasswordHasher {

    private final BCryptPasswordEncoder encoder;

    public BcryptPasswordHasher(int cost) { encoder = new BCryptPasswordEncoder(cost); }

    @Override
    public String hash(String raw) { return encoder.encode(raw); }

    @Override
    public boolean matches(String raw, String hash) { return encoder.matches(raw, hash); }
}
