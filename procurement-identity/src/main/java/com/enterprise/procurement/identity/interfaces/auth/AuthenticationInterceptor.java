package com.enterprise.procurement.identity.interfaces.auth;

import com.enterprise.procurement.common.api.ApiResponse;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.UserQueryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import tools.jackson.databind.json.JsonMapper;

/** 拦截业务接口，从 Session 取出登录用户 ID 并建立当前请求的用户身份上下文。 */
@Component
@RequiredArgsConstructor
public class AuthenticationInterceptor implements HandlerInterceptor {
    /** 当前请求中保存 CurrentUser 的属性名。 */
    public static final String CURRENT_USER_ATTRIBUTE = "procurement.identity.currentUser";
    private static final String UNAUTHENTICATED_MESSAGE = "未登录或登录已失效";

    private final UserQueryService userQueryService;
    private final JsonMapper jsonMapper;

    /** 校验 Session 并加载当前用户，通过后写入 request 属性。 */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
        throws IOException {
        HttpSession session = request.getSession(false);
        if (session == null) {
            writeUnauthorized(response);
            return false;
        }
        Object userIdValue = session.getAttribute(SessionAttributes.USER_ID);
        if (!(userIdValue instanceof Long userId)) {
            writeUnauthorized(response);
            return false;
        }
        Optional<CurrentUser> found = userQueryService.findById(userId);
        if (found.isEmpty()) {
            session.invalidate();
            writeUnauthorized(response);
            return false;
        }
        request.setAttribute(CURRENT_USER_ATTRIBUTE, found.get());
        return true;
    }

    /** 向未登录或登录失效的请求写入 401 的统一 JSON 响应。 */
    private void writeUnauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(jsonMapper.writeValueAsString(
            ApiResponse.error("UNAUTHENTICATED", UNAUTHENTICATED_MESSAGE)));
    }
}
