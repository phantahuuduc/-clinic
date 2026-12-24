package vn.songtu.clinic.web;

import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import jakarta.servlet.http.HttpServletRequest;
import vn.songtu.clinic.application.shared.Actor;

/** Đưa {@link Actor} (do bộ lọc token đặt) và {@link ClientIp} vào tham số controller. */
public class ActorArguments implements HandlerMethodArgumentResolver {

    public static final String ATTRIBUTE = Actor.class.getName();

    @Override
    public boolean supportsParameter(MethodParameter p) {
        return p.getParameterType() == Actor.class || p.getParameterType() == ClientIp.class;
    }

    @Override
    public Object resolveArgument(MethodParameter p, ModelAndViewContainer mav, NativeWebRequest request, WebDataBinderFactory binder) {
        if (p.getParameterType() == Actor.class) return request.getAttribute(ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        return new ClientIp(request.getNativeRequest(HttpServletRequest.class).getRemoteAddr());
    }
}
