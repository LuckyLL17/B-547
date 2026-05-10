package com.spchat.controller;

import com.spchat.security.JwtTokenProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 认证控制器
 * 提供用户登录和 JWT 令牌签发接口
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final JwtTokenProvider jwtTokenProvider;

    @Value("${app.chat.max-username-length:50}")
    private int maxUsernameLength;

    public AuthController(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /**
     * 用户登录接口
     * 验证用户名并签发 JWT 令牌，客户端需携带令牌才能建立 WebSocket 连接
     *
     * @param requestBody 请求体，包含 username 字段
     * @return 包含 JWT 令牌的响应
     */
    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, String> requestBody) {
        String username = requestBody != null ? requestBody.get("username") : null;

        // 验证用户名
        if (username == null || username.trim().isEmpty()) {
            return buildErrorResponse(HttpStatus.BAD_REQUEST, "用户名不能为空");
        }

        username = username.trim();

        if (username.length() > maxUsernameLength) {
            return buildErrorResponse(HttpStatus.BAD_REQUEST,
                    "用户名长度不能超过 " + maxUsernameLength + " 个字符");
        }

        // 签发 JWT 令牌
        String token = jwtTokenProvider.generateToken(username);

        logger.info("用户登录成功 - 用户名: {}", username);

        Map<String, Object> response = new HashMap<>();
        response.put("token", token);
        response.put("username", username);
        response.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(response);
    }

    /**
     * 构建错误响应
     */
    private ResponseEntity<Map<String, Object>> buildErrorResponse(HttpStatus status, String message) {
        Map<String, Object> response = new HashMap<>();
        response.put("error", message);
        response.put("status", status.value());
        response.put("timestamp", LocalDateTime.now());
        return ResponseEntity.status(status).body(response);
    }
}
