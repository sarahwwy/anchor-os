package com.anchoros.auth;

import com.anchoros.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public record RegisterRequest(String username, String password, String displayName) {}
    public record LoginRequest(String username, String password) {}
    public record ChangePasswordRequest(String oldPassword, String newPassword) {}

    @GetMapping("/mode")
    public ApiResponse<AuthService.AuthModeResponse> getMode() {
        return ApiResponse.ok(authService.getAuthMode());
    }

    @PostMapping("/register")
    public ApiResponse<AuthService.AuthResponse> register(@RequestBody RegisterRequest req) {
        if (req == null) throw new IllegalArgumentException("请求体不能为空");
        return ApiResponse.ok(authService.register(req.username(), req.password(), req.displayName()));
    }

    @PostMapping("/login")
    public ApiResponse<AuthService.AuthResponse> login(@RequestBody LoginRequest req) {
        if (req == null) throw new IllegalArgumentException("请求体不能为空");
        return ApiResponse.ok(authService.login(req.username(), req.password()));
    }

    @GetMapping("/me")
    public ApiResponse<AuthService.UserProfile> me() {
        return ApiResponse.ok(authService.getProfile(UserContext.currentUserId()));
    }

    @PutMapping("/password")
    public ApiResponse<Void> changePassword(@RequestBody ChangePasswordRequest req) {
        if (req == null) throw new IllegalArgumentException("请求体不能为空");
        authService.changePassword(UserContext.currentUserId(), req.oldPassword(), req.newPassword());
        return ApiResponse.ok(null);
    }
}
