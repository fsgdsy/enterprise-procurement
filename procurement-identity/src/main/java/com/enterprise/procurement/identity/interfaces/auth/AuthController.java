package com.enterprise.procurement.identity.interfaces.auth;

import com.enterprise.procurement.common.api.ApiResponse;
import com.enterprise.procurement.identity.application.AuthService;
import com.enterprise.procurement.identity.domain.model.UserAccount;
import com.enterprise.procurement.identity.interfaces.dto.request.LoginRequest;
import com.enterprise.procurement.identity.interfaces.dto.response.LoginResult;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 登录与退出接口控制器。 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private static final String SESSION_COOKIE_NAME = "JSESSIONID";

    private final AuthService authService;

    /** 校验登录账号和密码，成功后创建 Session 写入用户 ID 并返回用户基本信息。 */
    @PostMapping("/login")
    public ApiResponse<LoginResult> login(@RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        UserAccount user = authService.login(request.username(), request.password());
        HttpSession session = httpRequest.getSession(true);
        session.setAttribute(SessionAttributes.USER_ID, user.userId());
        LoginResult result = new LoginResult(user.userId(), user.username(), user.role().name());
        return ApiResponse.success(result);
    }

    /** 退出登录：销毁当前 Session 并让浏览器保存的 JSESSIONID 立即过期，未登录调用也返回成功。 */
    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        Cookie cookie = new Cookie(SESSION_COOKIE_NAME, "");
        String contextPath = request.getContextPath();
        cookie.setPath(contextPath == null || contextPath.isEmpty() ? "/" : contextPath);
        cookie.setMaxAge(0);
        cookie.setHttpOnly(true);
        response.addCookie(cookie);
        return ApiResponse.success(null);
    }
}
