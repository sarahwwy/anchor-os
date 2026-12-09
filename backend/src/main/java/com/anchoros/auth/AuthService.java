package com.anchoros.auth;

import com.anchoros.common.ConflictException;
import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class AuthService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{3,32}$");

    private final UserAccountMapper userMapper;
    private final JwtTokenService jwtService;
    private final boolean authRequired;
    private final boolean allowRegister;

    public AuthService(
            UserAccountMapper userMapper,
            JwtTokenService jwtService,
            @Value("${anchoros.auth.required:false}") boolean authRequired,
            @Value("${anchoros.auth.allow-register:true}") boolean allowRegister
    ) {
        this.userMapper = userMapper;
        this.jwtService = jwtService;
        this.authRequired = authRequired;
        this.allowRegister = allowRegister;
    }

    public record UserProfile(
            Long id,
            String username,
            String displayName,
            String role,
            boolean enabled,
            Instant createdAt
    ) {
        public static UserProfile from(UserAccount u) {
            return new UserProfile(u.getId(), u.getUsername(), u.getDisplayName(), u.getRole(), u.isEnabled(), u.getCreatedAt());
        }
    }

    public record AuthResponse(String token, UserProfile user) {}

    public record AuthModeResponse(boolean authRequired, boolean allowRegister, boolean authenticated, UserProfile currentUser) {}

    @PostConstruct
    public void initDefaultAdmin() {
        ensureDefaultAdmin();
    }

    @Transactional
    public void ensureDefaultAdmin() {
        if (userMapper.selectCount(null) > 0) return;
        Instant now = Instant.now();
        UserAccount admin = new UserAccount();
        admin.setUsername("admin");
        admin.setPasswordHash(PasswordHasher.hash("anchor123"));
        admin.setDisplayName("主理人");
        admin.setRole("ADMIN");
        admin.setEnabled(true);
        admin.setCreatedAt(now);
        admin.setUpdatedAt(now);
        userMapper.insert(admin);
    }

    public AuthModeResponse getAuthMode() {
        ensureDefaultAdmin();
        AuthUser ctx = UserContext.get();
        UserProfile current = null;
        if (ctx != null) {
            UserAccount u = userMapper.selectById(ctx.id());
            if (u != null) current = UserProfile.from(u);
        }
        return new AuthModeResponse(authRequired, allowRegister, current != null, current);
    }

    @Transactional
    public AuthResponse register(String usernameRaw, String password, String displayNameRaw) {
        ensureDefaultAdmin();
        if (!allowRegister) {
            throw new IllegalArgumentException("当前系统已关闭自助注册，请联系管理员创建账号");
        }
        String username = normalizeUsername(usernameRaw);
        validatePassword(password);
        if (findByUsername(username) != null) {
            throw new ConflictException("用户名已被占用: " + username);
        }

        Instant now = Instant.now();
        UserAccount u = new UserAccount();
        u.setUsername(username);
        u.setPasswordHash(PasswordHasher.hash(password));
        u.setDisplayName(displayNameRaw != null && !displayNameRaw.isBlank() ? displayNameRaw.trim() : username);
        u.setRole("USER");
        u.setEnabled(true);
        u.setCreatedAt(now);
        u.setUpdatedAt(now);
        userMapper.insert(u);

        return new AuthResponse(jwtService.issueToken(u), UserProfile.from(u));
    }

    public AuthResponse login(String usernameRaw, String password) {
        ensureDefaultAdmin();
        if (usernameRaw == null || usernameRaw.isBlank() || password == null || password.isEmpty()) {
            throw new IllegalArgumentException("用户名和密码不能为空");
        }
        String username = usernameRaw.trim().toLowerCase(Locale.ROOT);
        UserAccount u = findByUsername(username);
        if (u == null || !PasswordHasher.verify(password, u.getPasswordHash())) {
            throw new IllegalArgumentException("用户名或密码错误");
        }
        if (!u.isEnabled()) {
            throw new IllegalArgumentException("该账号已被管理员停用");
        }
        return new AuthResponse(jwtService.issueToken(u), UserProfile.from(u));
    }

    public UserProfile getProfile(Long userId) {
        UserAccount u = userMapper.selectById(userId);
        if (u == null) throw new ResourceNotFoundException("未找到用户: " + userId);
        return UserProfile.from(u);
    }

    @Transactional
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        UserAccount u = userMapper.selectById(userId);
        if (u == null) throw new ResourceNotFoundException("未找到用户: " + userId);
        if (oldPassword == null || !PasswordHasher.verify(oldPassword, u.getPasswordHash())) {
            throw new IllegalArgumentException("原密码不正确");
        }
        validatePassword(newPassword);
        u.setPasswordHash(PasswordHasher.hash(newPassword));
        u.setUpdatedAt(Instant.now());
        userMapper.updateById(u);
    }

    // ==================== Admin Operations ====================

    public List<UserProfile> listAllUsers() {
        ensureDefaultAdmin();
        return userMapper.selectList(
                new LambdaQueryWrapper<UserAccount>().orderByAsc(UserAccount::getId)
        ).stream().map(UserProfile::from).toList();
    }

    @Transactional
    public UserProfile createUserByAdmin(String usernameRaw, String password, String displayNameRaw, String roleRaw) {
        ensureDefaultAdmin();
        String username = normalizeUsername(usernameRaw);
        validatePassword(password);
        if (findByUsername(username) != null) {
            throw new ConflictException("用户名已被占用: " + username);
        }
        Instant now = Instant.now();
        UserAccount u = new UserAccount();
        u.setUsername(username);
        u.setPasswordHash(PasswordHasher.hash(password));
        u.setDisplayName(displayNameRaw != null && !displayNameRaw.isBlank() ? displayNameRaw.trim() : username);
        u.setRole(normalizeRole(roleRaw));
        u.setEnabled(true);
        u.setCreatedAt(now);
        u.setUpdatedAt(now);
        userMapper.insert(u);
        return UserProfile.from(u);
    }

    @Transactional
    public UserProfile updateUserByAdmin(Long id, String displayName, String roleRaw, Boolean enabled, String resetPassword) {
        UserAccount u = userMapper.selectById(id);
        if (u == null) throw new ResourceNotFoundException("未找到用户: " + id);

        boolean willBeDisabled = enabled != null && !enabled;
        boolean willLoseAdmin = roleRaw != null && !"ADMIN".equalsIgnoreCase(roleRaw.trim()) && "ADMIN".equalsIgnoreCase(u.getRole());
        if ((willBeDisabled || willLoseAdmin) && "ADMIN".equalsIgnoreCase(u.getRole()) && u.isEnabled()) {
            long activeAdmins = userMapper.selectCount(
                    new LambdaQueryWrapper<UserAccount>()
                            .eq(UserAccount::getRole, "ADMIN")
                            .eq(UserAccount::isEnabled, true)
            );
            if (activeAdmins <= 1) {
                throw new IllegalArgumentException("系统至少需要保留一名启用状态的管理员");
            }
        }

        if (displayName != null && !displayName.isBlank()) {
            u.setDisplayName(displayName.trim());
        }
        if (roleRaw != null && !roleRaw.isBlank()) {
            u.setRole(normalizeRole(roleRaw));
        }
        if (enabled != null) {
            u.setEnabled(enabled);
        }
        if (resetPassword != null && !resetPassword.isBlank()) {
            validatePassword(resetPassword);
            u.setPasswordHash(PasswordHasher.hash(resetPassword));
        }
        u.setUpdatedAt(Instant.now());
        userMapper.updateById(u);
        return UserProfile.from(u);
    }

    public UserAccount findActiveUserById(Long id) {
        if (id == null) return null;
        UserAccount u = userMapper.selectById(id);
        return (u != null && u.isEnabled()) ? u : null;
    }

    private UserAccount findByUsername(String username) {
        return userMapper.selectOne(
                new LambdaQueryWrapper<UserAccount>().eq(UserAccount::getUsername, username)
        );
    }

    private static String normalizeUsername(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("用户名不能为空");
        }
        String u = raw.trim().toLowerCase(Locale.ROOT);
        if (!USERNAME_PATTERN.matcher(u).matches()) {
            throw new IllegalArgumentException("用户名需为 3~32 位字母、数字、下划线或连字符");
        }
        return u;
    }

    private static void validatePassword(String password) {
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("密码长度至少需要 6 位");
        }
    }

    private static String normalizeRole(String raw) {
        return "ADMIN".equalsIgnoreCase(raw == null ? "" : raw.trim()) ? "ADMIN" : "USER";
    }
}
