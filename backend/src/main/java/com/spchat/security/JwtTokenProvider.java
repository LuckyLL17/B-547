package com.spchat.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.security.Key;
import java.util.Date;

/**
 * JWT 令牌提供者
 * 负责令牌的生成、解析和验证
 */
@Component
public class JwtTokenProvider {

    private static final Logger logger = LoggerFactory.getLogger(JwtTokenProvider.class);

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.jwt.expiration}")
    private long jwtExpiration;

    /**
     * 签名密钥
     */
    private Key signingKey;

    /**
     * 初始化签名密钥
     */
    @PostConstruct
    public void init() {
        this.signingKey = Keys.hmacShaKeyFor(jwtSecret.getBytes());
        logger.info("JWT 签名密钥初始化完成");
    }

    /**
     * 生成 JWT 令牌
     *
     * @param username 用户名
     * @return JWT 令牌字符串
     */
    public String generateToken(String username) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + jwtExpiration);

        String token = Jwts.builder()
                .setSubject(username)
                .setIssuedAt(now)
                .setExpiration(expiryDate)
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();

        logger.debug("生成 JWT 令牌 - 用户: {}, 过期时间: {}", username, expiryDate);
        return token;
    }

    /**
     * 从 JWT 令牌中获取用户名
     *
     * @param token JWT 令牌
     * @return 用户名
     */
    public String getUsernameFromToken(String token) {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(signingKey)
                .build()
                .parseClaimsJws(token)
                .getBody();

        return claims.getSubject();
    }

    /**
     * 验证 JWT 令牌的有效性
     *
     * @param token JWT 令牌
     * @return 是否有效
     */
    public boolean validateToken(String token) {
        try {
            Jwts.parserBuilder()
                .setSigningKey(signingKey)
                .build()
                .parseClaimsJws(token);
            return true;
        } catch (MalformedJwtException ex) {
            logger.warn("JWT 令牌格式无效");
        } catch (ExpiredJwtException ex) {
            logger.warn("JWT 令牌已过期");
        } catch (UnsupportedJwtException ex) {
            logger.warn("不支持的 JWT 令牌");
        } catch (IllegalArgumentException ex) {
            logger.warn("JWT 令牌为空");
        } catch (Exception ex) {
            logger.warn("JWT 令牌验证失败: {}", ex.getMessage());
        }
        return false;
    }
}
