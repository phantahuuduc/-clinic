package vn.songtu.clinic.bootstrap;

import static org.junit.jupiter.api.Assertions.*;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import vn.songtu.clinic.application.shared.Role;

/** Quét mọi đường dẫn thật của API, nên đường dẫn mới quên khai báo quyền cũng bị bắt. */
class PermissionMatrixIT extends HttpIT {

    private static final Set<String> PUBLIC = Set.of("/clinic", "/specialties", "/services", "/doctors", "/doctors/{id}", "/doctors/{id}/reviews", "/availability", "/holidays", "/board", "/files/{id}");
    private static final Map<String, Set<Role>> AREAS = Map.of(
        "/account", Set.of(Role.values()),
        "/me/", Set.of(Role.PATIENT),
        "/desk/", Set.of(Role.RECEPTIONIST, Role.ADMIN),
        "/doctor/", Set.of(Role.DOCTOR),
        "/staff/", Set.of(Role.RECEPTIONIST, Role.DOCTOR, Role.ADMIN),
        "/admin/", Set.of(Role.ADMIN));

    @Autowired RequestMappingHandlerMapping requestMappingHandlerMapping;

    @Test
    @DisplayName("TK-04: mỗi vai trò chỉ vào được khu của mình trên mọi đường dẫn")
    void everyPathForEveryRole() {
        Map<Role, String> tokens = new EnumMap<>(Role.class);
        for (Role r : Role.values()) tokens.put(r, tokenFor(r));
        int checked = 0;
        for (var mapping : requestMappingHandlerMapping.getHandlerMethods().keySet()) {
            for (String full : mapping.getPatternValues()) {
                if (!full.startsWith("/api/v1/")) continue;
                String path = full.substring("/api/v1".length());
                for (RequestMethod m : mapping.getMethodsCondition().getMethods()) {
                    if (path.startsWith("/auth/") || path.equals("/assistant/chat")) continue; // mở cho mọi người, xem AssistantHttpIT
                    HttpMethod method = m.asHttpMethod();
                    String url = path.replaceAll("\\{day}", "2030-01-01").replaceAll("\\{[^}]+}", "KHONGCODAYNHE");
                    int anonymous = call(method, url, null, method == HttpMethod.GET ? null : Map.of()).getStatusCode().value();
                    if (PUBLIC.contains(path) && method == HttpMethod.GET) {
                        assertNotEquals(401, anonymous, method + " " + path);
                        continue;
                    }
                    assertEquals(401, anonymous, "chưa đăng nhập: " + method + " " + path);
                    Set<Role> allowed = AREAS.entrySet().stream().filter(e -> path.startsWith(e.getKey())).findFirst()
                        .orElseThrow(() -> new AssertionError("Đường dẫn chưa khai báo khu vực: " + path)).getValue();
                    for (Role r : Role.values()) {
                        if (allowed.contains(r)) continue;
                        assertEquals(403, call(method, url, tokens.get(r), method == HttpMethod.GET ? null : Map.of()).getStatusCode().value(), r + " gọi " + method + " " + path);
                        checked++;
                    }
                }
            }
        }
        assertTrue(checked > 50, "chỉ kiểm tra được " + checked);
    }
}
