package com.enterprise.procurement.request.interfaces.auth;

import com.enterprise.procurement.request.application.identity.AuthService;
import com.enterprise.procurement.request.interfaces.dto.request.LoginRequest;
import com.enterprise.procurement.request.interfaces.dto.response.LoginResult;
import com.enterprise.procurement.request.interfaces.response.ApiResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResponse<LoginResult> login(@RequestBody LoginRequest request) {
        return ApiResponse.success(new LoginResult(authService.login(request.username(), request.password())));
    }
}
