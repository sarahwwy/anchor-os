package com.anchoros.auth;

import com.anchoros.common.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * JWT 认证与多用户上下文过滤器：
 * - 若携带 Authorization: Bearer <token>，严格校验并绑定 UserContext；
 * - /api/admin/** 始终要求 ADMIN 角色（未登录 401，非管理员 403）；
 * - /api/auth/me 与 /api/auth/password 始终要求登录（401）；
 * - 当 anchoros.auth.required=true 时，除登录/注册/模式查询外的所有 /api/** 均要求有效 JWT；
 * - 当 anchoros.auth.required=false（默认单人开箱模式）且未传 token 时，自动归属默认用户 1，实现零配置体验。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtTokenService jwtService;
    private final AuthService authService;
    private final ObjectMapper objectMapper;
    private final boolean authRequired;

    public JwtAuthFilter(
            JwtTokenService jwtService,
            AuthService authService,
            ObjectMapper objectMapper,
            @Value("${anchoros.auth.required:false}") boolean authRequired
    ) {
        this.jwtService = jwtService;
        this.authService = authService;
        this.objectMapper = objectMapper;
        this.authRequired = authRequired;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        try {
            String path = request.getRequestURI();
            if (path == null || !path.startsWith("/api/")) {
                filterChain.doFilter(request, response);
                return;
            }
            if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
                filterChain.doFilter(request, response);
                return;
            }

            String token = extractToken(request);
            boolean isPublicAuth = "/api/auth/login".equals(path)
                    || "/api/auth/register".equals(path)
                    || "/api/auth/mode".equals(path);

            if (token != null) {
                JwtTokenService.TokenClaims claims = jwtService.verify(token);
                if (claims == null) {
                    if (!isPublicAuth) {
                        writeError(response, 401, "登录凭证已失效，请重新登录");
                        return;
                    }
                } else {
                    UserAccount active = authService.findActiveUserById(claims.userId());
                    if (active == null) {
                        if (!isPublicAuth) {
                            writeError(response, 401, "账号不存在或已被停用");
                            return;
                        }
                    } else {
                        UserContext.set(new AuthUser(active.getId(), active.getUsername(), active.getDisplayName(), active.getRole()));
                    }
                }
            }

            if (path.startsWith("/api/admin/")) {
                AuthUser user = UserContext.get();
                if (user == null) {
                    writeError(response, 401, "请先使用管理员账号登录");
                    return;
                }
                if (!user.isAdmin()) {
                    writeError(response, 403, "权限不足，仅管理员可访问此接口");
                    return;
                }
            } else if ("/api/auth/me".equals(path) || "/api/auth/password".equals(path)) {
                if (!UserContext.isAuthenticated()) {
                    writeError(response, 401, "请先登录账号");
                    return;
                }
            } else if (!isPublicAuth && authRequired && !UserContext.isAuthenticated()) {
                writeError(response, 401, "请先登录后再访问");
                return;
            }

            filterChain.doFilter(request, response);
        } finally {
            UserContext.clear();
        }
    }

    private static String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String t = header.substring(7).trim();
            if (!t.isEmpty()) return t;
        }
        String queryToken = request.getParameter("token");
        if (queryToken != null && !queryToken.isBlank()) {
            return queryToken.trim();
        }
        return null;
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.error(status, message)));
    }
}
