package edu.hebut.equipment.service;

import edu.hebut.equipment.config.ApiException;
import edu.hebut.equipment.model.Constants;
import edu.hebut.equipment.model.Dtos.LoginRequest;
import edu.hebut.equipment.model.Dtos.LoginResponse;
import edu.hebut.equipment.model.Dtos.RegisterRequest;
import edu.hebut.equipment.model.Dtos.UserDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class AuthService {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_.-]{3,32}$");

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final int tokenTtlHours;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(
            JdbcTemplate jdbc,
            PasswordEncoder passwordEncoder,
            Clock clock,
            @Value("${app.auth.token-ttl-hours:24}") int tokenTtlHours
    ) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.tokenTtlHours = tokenTtlHours;
    }

    @Transactional
    public LoginResponse login(LoginRequest req) {
        String username = req.username().trim();
        String sql = """
                SELECT u.id, u.username, u.password_hash, u.name, u.role, u.unit_id, un.name AS unit_name, u.enabled
                FROM users u
                LEFT JOIN units un ON un.id = u.unit_id
                WHERE u.username = ?
                """;
        List<UserRow> rows = jdbc.query(sql, (rs, i) -> new UserRow(
                new UserDto(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("name"),
                        rs.getString("role"),
                        rs.getObject("unit_id") == null ? null : rs.getLong("unit_id"),
                        rs.getString("unit_name"),
                        rs.getBoolean("enabled")
                ),
                rs.getString("password_hash")
        ), username);

        if (rows.isEmpty()) {
            throw ApiException.unauthorized("用户名或密码错误");
        }
        UserRow row = rows.get(0);
        if (!passwordEncoder.matches(req.password(), row.passwordHash())) {
            throw ApiException.unauthorized("用户名或密码错误");
        }
        if (!row.user().enabled()) {
            throw ApiException.forbidden("该账号已被禁用，请联系管理员");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        // Clean up expired tokens lazily for this user
        jdbc.update("DELETE FROM auth_tokens WHERE user_id = ? AND expires_at <= ?",
                row.user().id(), Timestamp.valueOf(now));

        String token = generateToken();
        LocalDateTime expiresAt = now.plusHours(tokenTtlHours);
        jdbc.update(
                "INSERT INTO auth_tokens (token, user_id, expires_at, created_at) VALUES (?, ?, ?, ?)",
                token, row.user().id(), Timestamp.valueOf(expiresAt), Timestamp.valueOf(now)
        );
        return new LoginResponse(token, row.user());
    }

    @Transactional
    public UserDto register(RegisterRequest req) {
        String username = req.username().trim();
        String name = req.name().trim();
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw ApiException.badRequest("用户名仅支持3至32位字母、数字、下划线、点或短横线");
        }
        if (name.isEmpty()) {
            throw ApiException.badRequest("请输入姓名");
        }
        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE username = ?",
                Integer.class,
                username
        );
        if (exists != null && exists > 0) {
            throw ApiException.conflict("该用户名已被注册");
        }

        String hash = passwordEncoder.encode(req.password());
        LocalDateTime now = LocalDateTime.now(clock);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO users (username, password_hash, name, role, unit_id, enabled, created_at) VALUES (?, ?, ?, ?, NULL, 1, ?)",
                    new String[]{"id"}
            );
            ps.setString(1, username);
            ps.setString(2, hash);
            ps.setString(3, name);
            ps.setString(4, Constants.ROLE_USER);
            ps.setTimestamp(5, Timestamp.valueOf(now));
            return ps;
        }, keyHolder);

        Long id = keyHolder.getKey() == null ? null : keyHolder.getKey().longValue();
        return new UserDto(id, username, name, Constants.ROLE_USER, null, null, true);
    }

    public UserDto resolveToken(String token) {
        LocalDateTime now = LocalDateTime.now(clock);
        String sql = """
                SELECT u.id, u.username, u.name, u.role, u.unit_id, un.name AS unit_name, u.enabled, t.expires_at
                FROM auth_tokens t
                JOIN users u ON u.id = t.user_id
                LEFT JOIN units un ON un.id = u.unit_id
                WHERE t.token = ?
                """;
        List<TokenRow> rows = jdbc.query(sql, (rs, i) -> new TokenRow(
                new UserDto(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("name"),
                        rs.getString("role"),
                        rs.getObject("unit_id") == null ? null : rs.getLong("unit_id"),
                        rs.getString("unit_name"),
                        rs.getBoolean("enabled")
                ),
                rs.getTimestamp("expires_at").toLocalDateTime()
        ), token);

        if (rows.isEmpty()) {
            return null;
        }
        TokenRow row = rows.get(0);
        if (!row.expiresAt().isAfter(now) || !row.user().enabled()) {
            return null;
        }
        return row.user();
    }

    @Transactional
    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            jdbc.update("DELETE FROM auth_tokens WHERE token = ?", token);
        }
    }

    public UserDto getUserById(Long userId) {
        String sql = """
                SELECT u.id, u.username, u.name, u.role, u.unit_id, un.name AS unit_name, u.enabled
                FROM users u
                LEFT JOIN units un ON un.id = u.unit_id
                WHERE u.id = ?
                """;
        List<UserDto> list = jdbc.query(sql, (rs, i) -> new UserDto(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("name"),
                rs.getString("role"),
                rs.getObject("unit_id") == null ? null : rs.getLong("unit_id"),
                rs.getString("unit_name"),
                rs.getBoolean("enabled")
        ), userId);
        if (list.isEmpty()) {
            throw ApiException.notFound("用户不存在");
        }
        return list.get(0);
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private record UserRow(UserDto user, String passwordHash) {
    }

    private record TokenRow(UserDto user, LocalDateTime expiresAt) {
    }
}
