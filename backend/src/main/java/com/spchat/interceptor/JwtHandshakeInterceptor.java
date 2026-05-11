package com.spchat.interceptor;

import com.spchat.util.JwtUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * JWT 握手拦截器
 * 在 WebSocket 握手阶段验证 JWT Token
 * 确保只有持有有效 Token 的用户才能建立连接
 */
@Component
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    private static final Logger logger = LoggerFactory.getLogger(JwtHandshakeInterceptor.class);

    private final JwtUtil jwtUtil;

    public JwtHandshakeInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    /**
     * WebSocket 握手前拦截
     * 验证 JWT Token，将用户名存入会话属性
     *
     * @param request  HTTP 请求
     * @param response HTTP 响应
     * @param wsHandler WebSocket 处理器
     * @param attributes 会话属性
     * @return true 允许握手，false 拒绝握手
     */
    @Override
    public boolean beforeHandshake(ServerHttpRequest request, 
                                   ServerHttpResponse response, 
                                   WebSocketHandler wsHandler, 
                                   Map<String, Object> attributes) {
        try {
            // 1. 从请求中提取 Token
            String token = extractToken(request);

            if (token == null || token.isEmpty()) {
                logger.warn("WebSocket 握手失败：未提供 Token");
                return false;
            }

            // 2. 验证 Token 有效性
            if (!jwtUtil.validateToken(token)) {
                logger.warn("WebSocket 握手失败：Token 无效或已过期");
                return false;
            }

            // 3. 从 Token 中获取用户名
            String username = jwtUtil.getUsernameFromToken(token);

            if (username == null || username.isEmpty()) {
                logger.warn("WebSocket 握手失败：无法从 Token 中获取用户名");
                return false;
            }

            // 4. 将用户名存入会话属性（后续可以从 SimpMessageHeaderAccessor 获取）
            attributes.put("username", username);
            attributes.put("token", token);

            logger.info("WebSocket 握手成功 - 用户名: {}", username);
            return true;

        } catch (Exception e) {
            logger.error("WebSocket 握手异常", e);
            return false;
        }
    }

    /**
     * WebSocket 握手后处理
     *
     * @param request   HTTP 请求
     * @param response  HTTP 响应
     * @param wsHandler WebSocket 处理器
     * @param exception 异常（如果有）
     */
    @Override
    public void afterHandshake(ServerHttpRequest request, 
                               ServerHttpResponse response, 
                               WebSocketHandler wsHandler, 
                               Exception exception) {
        if (exception != null) {
            logger.error("WebSocket 握手后异常", exception);
        }
    }

    /**
     * 从请求中提取 Token
     * 支持以下几种方式：
     * 1. URL 参数：token=xxx
     * 2. Authorization 请求头：Bearer xxx
     * 3. Cookie 中获取
     */
    private String extractToken(ServerHttpRequest request) {
        // 1. 尝试从 URL 参数获取 Token（SockJS 常用方式）
        String query = request.getURI().getQuery();
        if (query != null) {
            String[] params = query.split("&");
            for (String param : params) {
                if (param.startsWith("token=")) {
                    String token = param.substring(6);
                    logger.debug("从 URL 参数获取到 Token");
                    return token;
                }
            }
        }

        // 2. 尝试从 Authorization 请求头获取
        if (request instanceof ServletServerHttpRequest) {
            HttpServletRequest servletRequest = ((ServletServerHttpRequest) request).getServletRequest();
            
            String authHeader = servletRequest.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                String token = authHeader.substring(7);
                logger.debug("从 Authorization 请求头获取到 Token");
                return token;
            }
        }

        // 3. 尝试从请求头直接获取 token
        String tokenHeader = request.getHeaders().getFirst("token");
        if (tokenHeader != null && !tokenHeader.isEmpty()) {
            logger.debug("从 token 请求头获取到 Token");
            return tokenHeader;
        }

        logger.warn("未在请求中找到 Token");
        return null;
    }
}
