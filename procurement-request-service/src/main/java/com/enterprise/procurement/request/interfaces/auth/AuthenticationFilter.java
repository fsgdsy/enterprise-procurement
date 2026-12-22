package com.enterprise.procurement.request.interfaces.auth;

import com.enterprise.procurement.request.application.identity.CredentialService;
import com.enterprise.procurement.request.application.identity.UnauthenticatedException;
import com.enterprise.procurement.request.application.identity.UserAccount;
import com.enterprise.procurement.request.application.identity.UserDirectory;
import com.enterprise.procurement.request.interfaces.response.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * 校验 Authorization 头中的登录凭证，按 userId 查询用户资料后组装 CurrentUser，
 * 挂到本次请求对象上。不进入 ThreadLocal，身份随请求对象一起回收。
 */
@Component
public class AuthenticationFilter extends OncePerRequestFilter {
    public static final String CURRENT_USER_ATTRIBUTE = AuthenticationFilter.class.getName() + ".CURRENT_USER";
    private static final String BEARER_PREFIX = "Bearer ";

    private final CredentialService credentials;
    private final UserDirectory users;
    private final JsonMapper json;

    public AuthenticationFilter(CredentialService credentials, UserDirectory users, JsonMapper json) {
        this.credentials = credentials;
        this.users = users;
        this.json = json;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        return "/api/auth/login".equals(path)
            || "/actuator/health".equals(path)
            || path.startsWith("/actuator/health/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null
            || !authorization.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            writeUnauthorized(response, "缺少登录凭证");
            return;
        }
        String token = authorization.substring(BEARER_PREFIX.length()).trim();
        try {
            Long userId = credentials.verify(token);
            UserAccount account = users.findById(userId)
                .orElseThrow(() -> new UnauthenticatedException("登录用户不存在"));
            request.setAttribute(CURRENT_USER_ATTRIBUTE, account.toCurrentUser());
        } catch (UnauthenticatedException exception) {
            writeUnauthorized(response, exception.getMessage());
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(json.writeValueAsString(ApiResponse.error("UNAUTHENTICATED", message)));
    }
}
