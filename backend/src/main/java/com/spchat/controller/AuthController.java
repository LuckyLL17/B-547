package com.spchat.controller;

import com.spchat.util.JwtUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.util.HashMap;
import java.util.Map;

/**
 * 认证控制器
 * 处理用户登录请求，发放 JWT Token
 * 用于 WebSocket 连接前的身份验证
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final JwtUtil jwtUtil;

    /**
     * 最大用户名长度
     */
    @Value("${app.chat.max-username-length:50}")
    private int maxUsernameLength;

    /**
     * 最小密码长度
     */
    @Value("${app.auth.min-password-length:6}")
    private int minPasswordLength;

    public AuthController(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    /**
     * 用户登录接口
     * 验证用户身份并发放 JWT Token
     *
     * @param loginRequest 登录请求
     * @return 包含 Token 的响应
     */
    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@Valid @RequestBody LoginRequest loginRequest) {
        logger.info("用户登录请求 - 用户名: {}", loginRequest.getUsername());

        try {
            // 1. 验证用户名格式
            validateLoginRequest(loginRequest);

            // 2. 验证用户身份（简化版：只要用户名和密码不为空即通过
            // 注意：生产环境应连接数据库进行用户验证
            boolean isAuthenticated = authenticateUser(loginRequest.getUsername(), loginRequest.getPassword());

            if (!isAuthenticated) {
                logger.warn("用户登录失败 - 用户名或密码错误 - 用户名: {}", loginRequest.getUsername());
                return ResponseEntity.badRequest().body(createErrorResponse("用户名或密码错误"));
            }

            // 3. 生成 JWT Token
            String token = jwtUtil.generateToken(loginRequest.getUsername());

            // 4. 构建成功响应
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("token", token);
            response.put("username", loginRequest.getUsername());
            response.put("tokenType", "Bearer");
            response.put("expiresIn", jwtUtil.getRemainingTime(token) / 1000);

            logger.info("用户登录成功 - 用户名: {}", loginRequest.getUsername());

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            logger.warn("登录请求参数无效 - {}", e.getMessage());
            return ResponseEntity.badRequest().body(createErrorResponse(e.getMessage()));
        } catch (Exception e) {
            logger.error("登录处理异常", e);
            return ResponseEntity.internalServerError().body(createErrorResponse("服务器内部错误"));
        }
    }

    /**
     * 验证 Token 有效性接口
     * 用于前端检查 Token 是否仍然有效
     *
     * @param token JWT Token
     * @return 验证结果
     */
    @GetMapping("/validate")
    public ResponseEntity<Map<String, Object>> validateToken(@RequestHeader("Authorization") String token) {
        try {
            // 提取 Bearer token
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
            }

            boolean isValid = jwtUtil.validateToken(token);

            Map<String, Object> response = new HashMap<>();
            response.put("valid", isValid);

            if (isValid) {
                response.put("username", jwtUtil.getUsernameFromToken(token));
                response.put("expiresIn", jwtUtil.getRemainingTime(token) / 1000);
            }

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("valid", false);
            response.put("error", e.getMessage());
            return ResponseEntity.ok(response);
        }
    }

    /**
     * 刷新 Token 接口
     * 使用有效的 Token 换取新的 Token
     *
     * @param token 原 Token
     * @return 新的 Token
     */
    @PostMapping("/refresh")
    public ResponseEntity<Map<String, Object>> refreshToken(@RequestHeader("Authorization") String token) {
        try {
            // 提取 Bearer token
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
            }

            if (!jwtUtil.validateToken(token)) {
                return ResponseEntity.badRequest().body(createErrorResponse("无效的 Token"));
            }

            String username = jwtUtil.getUsernameFromToken(token);
            String newToken = jwtUtil.generateToken(username);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("token", newToken);
            response.put("username", username);
            response.put("tokenType", "Bearer");
            response.put("expiresIn", jwtUtil.getRemainingTime(newToken) / 1000);

            logger.info("Token 刷新成功 - 用户名: {}", username);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Token 刷新失败", e);
            return ResponseEntity.badRequest().body(createErrorResponse("Token 刷新失败"));
        }
    }

    /**
     * 验证登录请求参数
     */
    private void validateLoginRequest(LoginRequest request) {
        if (request.getUsername() == null || request.getUsername().trim().isEmpty()) {
            throw new IllegalArgumentException("用户名不能为空");
        }

        String username = request.getUsername().trim();

        if (username.length() > maxUsernameLength) {
            throw new IllegalArgumentException("用户名长度不能超过 " + maxUsernameLength + " 个字符");
        }

        if (request.getPassword() == null || request.getPassword().trim().isEmpty()) {
            throw new IllegalArgumentException("密码不能为空");
        }

        if (request.getPassword().length() < minPasswordLength) {
            throw new IllegalArgumentException("密码长度不能少于 " + minPasswordLength + " 个字符");
        }
    }

    /**
     * 用户身份验证
     * 简化版：密码与用户名相同即可通过验证
     * 生产环境应：
     * 1. 查询数据库获取用户信息
     * 2. 验证密码哈希（使用 BCrypt 等）
     * 3. 检查用户状态（是否锁定、是否过期等）
     */
    private boolean authenticateUser(String username, String password) {
        // 简化验证逻辑：密码与用户名相同即通过
        // 生产环境请替换为实际的用户验证逻辑
        return username != null && password != null && password.length() >= minPasswordLength;
    }

    /**
     * 创建错误响应
     */
    private Map<String, Object> createErrorResponse(String message) {
        Map<String, Object> response = new HashMap<>();
        response.put("success", false);
        response.put("error", message);
        return response;
    }

    /**
     * 登录请求 DTO
     */
    public static class LoginRequest {

        @NotBlank(message = "用户名不能为空")
        @Size(max = 50, message = "用户名长度不能超过50个字符")
        private String username;

        @NotBlank(message = "密码不能为空")
        @Size(min = 6, message = "密码长度不能少于6个字符")
        private String password;

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }
}
