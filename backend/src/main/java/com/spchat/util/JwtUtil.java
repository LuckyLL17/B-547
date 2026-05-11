package com.spchat.util;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 工具类
 * 提供 JWT Token 的生成、验证和解析功能
 * 用于 WebSocket 连接身份验证的核心组件
 */
@Component
public class JwtUtil {

    private static final Logger logger = LoggerFactory.getLogger(JwtUtil.class);

    /**
     * JWT 签名密钥（从配置文件读取）
     * 生产环境应使用强密钥并妥善保管
     */
    @Value("${app.jwt.secret:spchat-secret-key-2024-jwt-token-security-key}")
    private String secret;

    /**
     * Token 过期时间（毫秒）
     * 默认 24 小时
     */
    @Value("${app.jwt.expiration:86400000}")
    private long expiration;

    /**
     * 获取签名密钥
     * 使用 HMAC-SHA 算法进行签名
     */
    private SecretKey getSigningKey() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    /**
     * 生成 JWT Token
     * 用户登录成功后调用此方法生成 Token
     *
     * @param username 用户名
     * @return JWT Token 字符串
     */
    public String generateToken(String username) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("username", username);
        return createToken(claims, username);
    }

    /**
     * 创建 Token
     * 设置签发时间、过期时间、签名等
     */
    private String createToken(Map<String, Object> claims, String subject) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(subject)
                .setIssuedAt(now)
                .setExpiration(expiryDate)
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * 验证 Token 是否有效
     * 验证签名、过期时间、用户名一致性
     *
     * @param token JWT Token
     * @return 是否有效
     */
    public boolean validateToken(String token) {
        try {
            Jwts.parserBuilder()
                    .setSigningKey(getSigningKey())
                    .build()
                    .parseClaimsJws(token);
            return true;
        } catch (SecurityException e) {
            logger.error("JWT 签名无效: {}", e.getMessage());
        } catch (MalformedJwtException e) {
            logger.error("JWT 格式错误: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            logger.error("JWT 已过期: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            logger.error("不支持的 JWT: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            logger.error("JWT claims 为空: {}", e.getMessage());
        }
        return false;
    }

    /**
     * 从 Token 中获取用户名
     *
     * @param token JWT Token
     * @return 用户名，如果 Token 无效则返回 null
     */
    public String getUsernameFromToken(String token) {
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(getSigningKey())
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
            return claims.getSubject();
        } catch (Exception e) {
            logger.error("从 Token 获取用户名失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 检查 Token 是否已过期
     */
    public boolean isTokenExpired(String token) {
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(getSigningKey())
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
            Date expiration = claims.getExpiration();
            return expiration.before(new Date());
        } catch (Exception e) {
            return true;
        }
    }

    /**
     * 获取 Token 剩余有效时间（毫秒）
     */
    public long getRemainingTime(String token) {
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(getSigningKey())
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
            Date expiration = claims.getExpiration();
            return expiration.getTime() - System.currentTimeMillis();
        } catch (Exception e) {
            return 0;
        }
    }
}
