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
 * 确保只有持有有效 Token 的用户才能建立 WebSocket 连接
 */
@Component
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    private static final Logger logger = LoggerFactory.getLogger(JwtHandshakeInterceptor.class);

    private final JwtUtil jwtUtil;

    public JwtHandshakeInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    /**
     * WebSocket 握手前的处理
     * 验证 JWT Token，并将用户名存入会话属性
     *
     * @param request    HTTP 请求
     * @param response   HTTP 响应
     * @param wsHandler  WebSocket 处理器
     * @param attributes 会话属性
     * @return 是否允许握手
     */
    @Override
    public boolean beforeHandshake(ServerHttpRequest request,
                                   ServerHttpResponse response,
                                   WebSocketHandler wsHandler,
                                   Map<String, Object> attributes) {

        // 从请求中提取 Token
        String token = extractToken(request);

        if (token == null || token.isEmpty()) {
            logger.warn("WebSocket 握手失败 - 未提供 Token");
            return false;
        }

        try {
            // 验证 Token
            if (jwtUtil.validateToken(token)) {
                // 从 Token 中提取用户名
                String username = jwtUtil.extractUsername(token);

                // 将用户名存入会话属性
                attributes.put("username", username);
                attributes.put("token", token);

                logger.info("WebSocket 握手成功 - 用户名: {}", username);
                return true;
            } else {
                logger.warn("WebSocket 握手失败 - Token 无效或已过期");
                return false;
            }
        } catch (Exception e) {
            logger.error("WebSocket 握手异常: {}", e.getMessage());
            return false;
        }
    }

    /**
     * WebSocket 握手后的处理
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
            logger.error("WebSocket 握手后异常: {}", exception.getMessage());
        }
    }

    /**
     * 从请求中提取 Token
     * 优先从查询参数获取，其次从 Authorization header 获取
     *
     * @param request HTTP 请求
     * @return JWT Token
     */
    private String extractToken(ServerHttpRequest request) {
        // 尝试从查询参数获取 Token
        String query = request.getURI().getQuery();
        if (query != null) {
            for (String param : query.split("&")) {
                String[] pair = param.split("=");
                if (pair.length == 2 && "token".equals(pair[0])) {
                    return pair[1];
                }
            }
        }

        // 尝试从 Authorization header 获取 Token
        if (request instanceof ServletServerHttpRequest) {
            HttpServletRequest servletRequest = ((ServletServerHttpRequest) request).getServletRequest();
            String authHeader = servletRequest.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                return authHeader.substring(7);
            }
        }

        return null;
    }
}
