package com.anchoros.auth;

import com.anchoros.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final AuthService authService;

    public AdminUserController(AuthService authService) {
        this.authService = authService;
    }

    public record CreateUserRequest(String username, String password, String displayName, String role) {}
    public record UpdateUserRequest(String displayName, String role, Boolean enabled, String resetPassword) {}

    @GetMapping
    public ApiResponse<List<AuthService.UserProfile>> listUsers() {
        return ApiResponse.ok(authService.listAllUsers());
    }

    @PostMapping
    public ApiResponse<AuthService.UserProfile> createUser(@RequestBody CreateUserRequest req) {
        if (req == null) throw new IllegalArgumentException("请求体不能为空");
        return ApiResponse.ok(authService.createUserByAdmin(req.username(), req.password(), req.displayName(), req.role()));
    }

    @PatchMapping("/{id}")
    public ApiResponse<AuthService.UserProfile> updateUser(@PathVariable Long id, @RequestBody UpdateUserRequest req) {
        if (req == null) throw new IllegalArgumentException("请求体不能为空");
        return ApiResponse.ok(authService.updateUserByAdmin(id, req.displayName(), req.role(), req.enabled(), req.resetPassword()));
    }
}
