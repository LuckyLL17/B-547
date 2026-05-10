package com.spchat.controller;

import com.spchat.model.LoginRequest;
import com.spchat.model.LoginResponse;
import com.spchat.util.JwtUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * 认证控制器
 * 处理用户登录、Token 生成等认证相关请求
 */
@RestController
@RequestMapping("/api/auth")
@Validated
@CrossOrigin(origins = "*")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final JwtUtil jwtUtil;

    @Value("${app.chat.max-username-length:50}")
    private int maxUsernameLength;

    public AuthController(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    /**
     * 用户登录接口
     * 验证用户名并生成 JWT Token
     *
     * @param loginRequest 登录请求，包含用户名
     * @return 登录响应，包含 Token 和用户名
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest loginRequest) {
        String username = loginRequest.getUsername().trim();

        // 验证用户名
        if (username.isEmpty()) {
            logger.warn("登录失败 - 用户名为空");
            return ResponseEntity.badRequest()
                    .body(LoginResponse.failure("用户名不能为空"));
        }

        if (username.length() > maxUsernameLength) {
            logger.warn("登录失败 - 用户名过长: {}", username.length());
            return ResponseEntity.badRequest()
                    .body(LoginResponse.failure("用户名长度不能超过 " + maxUsernameLength + " 个字符"));
        }

        // 生成 JWT Token
        String token = jwtUtil.generateToken(username);

        logger.info("用户登录成功 - 用户名: {}, Token长度: {}", username, token.length());

        return ResponseEntity.ok(LoginResponse.success(token, username));
    }

    /**
     * 验证 Token 接口
     * 用于前端验证 Token 是否有效
     *
     * @param token JWT Token（从 Authorization header 获取）
     * @return 验证结果
     */
    @GetMapping("/validate")
    public ResponseEntity<LoginResponse> validateToken(
            @RequestHeader(value = "Authorization", required = false) String token) {

        if (token == null || token.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(LoginResponse.failure("Token 不能为空"));
        }

        // 移除 Bearer 前缀（如果有）
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        try {
            if (jwtUtil.validateToken(token)) {
                String username = jwtUtil.extractUsername(token);
                logger.info("Token 验证成功 - 用户名: {}", username);
                return ResponseEntity.ok(LoginResponse.success(token, username));
            } else {
                logger.warn("Token 验证失败 - Token 无效或已过期");
                return ResponseEntity.status(401)
                        .body(LoginResponse.failure("Token 无效或已过期"));
            }
        } catch (Exception e) {
            logger.warn("Token 验证异常: {}", e.getMessage());
            return ResponseEntity.status(401)
                    .body(LoginResponse.failure("Token 验证失败"));
        }
    }
}
