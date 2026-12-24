package vn.songtu.clinic.bootstrap;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import vn.songtu.clinic.application.identity.in.AuthenticateUseCase;
import vn.songtu.clinic.web.ActorArguments;
import vn.songtu.clinic.web.ApiError;

/** Lớp quyền thứ nhất: vai trò theo đường dẫn. Mặc định đóng; đường dẫn mới phải được mở ở đây. */
@Configuration
class SecurityConfig implements WebMvcConfigurer {

    private static final String V1 = "/api/v1";

    private final ObjectMapper json;

    SecurityConfig(ObjectMapper json) { this.json = json; }

    @Bean
    SecurityFilterChain api(HttpSecurity http, AuthenticateUseCase authenticate) throws Exception {
        return http
            // Không cần token CSRF: API xác thực bằng header; cookie làm mới phiên là SameSite=Strict.
            .csrf(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives("default-src 'none'; frame-ancestors 'none'")))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/actuator/health", "/actuator/health/**", "/error").permitAll()
                .requestMatchers(HttpMethod.POST, V1 + "/auth/**", V1 + "/assistant/chat").permitAll()
                .requestMatchers(HttpMethod.GET, V1 + "/clinic", V1 + "/specialties", V1 + "/services", V1 + "/doctors", V1 + "/doctors/*", V1 + "/doctors/*/reviews",
                    V1 + "/availability", V1 + "/holidays", V1 + "/board", V1 + "/files/*").permitAll()
                .requestMatchers(V1 + "/account/**").authenticated()
                .requestMatchers(V1 + "/staff/**").hasAnyRole("ADMIN", "RECEPTIONIST", "DOCTOR")
                .requestMatchers(V1 + "/me/**").hasRole("PATIENT")
                .requestMatchers(V1 + "/desk/**").hasAnyRole("RECEPTIONIST", "ADMIN")
                .requestMatchers(V1 + "/doctor/**").hasRole("DOCTOR")
                .requestMatchers(V1 + "/admin/**").hasRole("ADMIN")
                .anyRequest().denyAll())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, x) -> write(res, 401, "SESSION_EXPIRED", "Phiên đăng nhập đã hết hạn. Đăng nhập lại."))
                .accessDeniedHandler((req, res, x) -> write(res, 403, "FORBIDDEN", "Tài khoản của bạn không có quyền làm việc này.")))
            .addFilterBefore(new TokenFilter(authenticate), AuthorizationFilter.class)
            .build();
    }

    private void write(HttpServletResponse res, int status, String code, String message) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        json.writeValue(res.getOutputStream(), new ApiError(code, message, Map.of(), Map.of(), null));
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) { resolvers.add(new ActorArguments()); }
}
