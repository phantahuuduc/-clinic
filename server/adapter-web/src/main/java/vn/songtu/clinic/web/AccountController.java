package vn.songtu.clinic.web;

import java.time.Duration;
import java.time.Instant;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.songtu.clinic.application.identity.in.AccountUseCases;
import vn.songtu.clinic.application.identity.in.AccountUseCases.Me;
import vn.songtu.clinic.application.identity.in.AccountUseCases.Register;
import vn.songtu.clinic.application.identity.in.AccountUseCases.Session;
import vn.songtu.clinic.application.shared.Actor;

@RestController
@RequestMapping("/api/v1")
public class AccountController {

    private static final String COOKIE = "st_refresh";

    record VerifyBody(String email, String otp) { }
    record LoginBody(String login, String password) { }
    record ForgotBody(String email) { }
    record ResetBody(String token, String password) { }
    record PasswordBody(String current, String password) { }
    record SessionBody(String accessToken, Instant expiresAt, Me me) { }

    private final AccountUseCases accounts;

    public AccountController(AccountUseCases accounts) { this.accounts = accounts; }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void register(@RequestBody Register body, ClientIp ip) { accounts.register(body, ip.value()); }

    @PostMapping("/auth/verify")
    public ResponseEntity<SessionBody> verify(@RequestBody VerifyBody body, ClientIp ip) { return session(accounts.verify(body.email(), body.otp(), ip.value())); }

    @PostMapping("/auth/login")
    public ResponseEntity<SessionBody> login(@RequestBody LoginBody body, ClientIp ip) { return session(accounts.login(body.login(), body.password(), ip.value())); }

    @PostMapping("/auth/refresh")
    public ResponseEntity<SessionBody> refresh(@CookieValue(value = COOKIE, required = false) String token) { return session(accounts.refresh(token)); }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(@CookieValue(value = COOKIE, required = false) String token) {
        accounts.logout(token);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
    }

    @PostMapping("/auth/password/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgot(@RequestBody ForgotBody body, ClientIp ip) { accounts.forgotPassword(body.email(), ip.value()); }

    @PostMapping("/auth/password/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@RequestBody ResetBody body) { accounts.resetPassword(body.token(), body.password()); }

    @GetMapping("/account")
    public Me me(Actor actor) { return accounts.me(actor); }

    @PutMapping("/account/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(Actor actor, @RequestBody PasswordBody body) { accounts.changePassword(actor, body.current(), body.password()); }

    /** Refresh token chỉ nằm trong cookie HttpOnly; JavaScript không đọc được. */
    private static ResponseEntity<SessionBody> session(Session s) {
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie(s.refreshToken(), Duration.ofDays(7)))
            .body(new SessionBody(s.accessToken(), s.accessExpiresAt(), s.me()));
    }

    private static String cookie(String value, Duration age) {
        return ResponseCookie.from(COOKIE, value).httpOnly(true).secure(true).sameSite("Strict").path("/api/v1/auth").maxAge(age).build().toString();
    }
}
