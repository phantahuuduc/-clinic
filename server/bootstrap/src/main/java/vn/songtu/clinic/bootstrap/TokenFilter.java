package vn.songtu.clinic.bootstrap;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.songtu.clinic.application.identity.in.AuthenticateUseCase;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.web.ActorArguments;

/** Đọc “Authorization: Bearer …”. Token hỏng thì coi như chưa đăng nhập; luật đường dẫn quyết định phần còn lại. */
class TokenFilter extends OncePerRequestFilter {

    private final AuthenticateUseCase authenticate;

    TokenFilter(AuthenticateUseCase authenticate) { this.authenticate = authenticate; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            try {
                Actor actor = authenticate.authenticate(header.substring(7), request.getRemoteAddr());
                request.setAttribute(ActorArguments.ATTRIBUTE, actor);
                SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(actor, null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + actor.role()))));
            } catch (BusinessException expired) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }
}
