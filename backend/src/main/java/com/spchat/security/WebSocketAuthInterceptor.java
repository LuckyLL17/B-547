package com.spchat.security;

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
 * WebSocket 握手拦截器
 * 在 SockJS 握手阶段验证 JWT 令牌，防止未认证的连接建立
 */
@Component
public class WebSocketAuthInterceptor implements HandshakeInterceptor {

    private static final Logger logger = LoggerFactory.getLogger(WebSocketAuthInterceptor.class);

    private static final String ATTR_USERNAME = "username";
    private static final String PARAM_TOKEN = "token";

    private final JwtTokenProvider jwtTokenProvider;

    public WebSocketAuthInterceptor(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /**
     * 握手前拦截
     * 从请求参数中提取 JWT 令牌并验证，验证通过则将用户名存入会话属性
     *
     * @param request    当前请求
     * @param response   当前响应
     * @param wsHandler  WebSocket 处理器
     * @param attributes 会话属性（传递到 WebSocket 会话中）
     * @return true 允许握手，false 拒绝握手
     */
    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        if (request instanceof ServletServerHttpRequest) {
            HttpServletRequest servletRequest = ((ServletServerHttpRequest) request).getServletRequest();

            // 从请求参数中获取令牌（SockJS 不支持自定义 Header，因此使用 URL 参数传递）
            String token = servletRequest.getParameter(PARAM_TOKEN);

            if (token == null || token.trim().isEmpty()) {
                logger.warn("WebSocket 握手被拒绝 - 缺少令牌, IP: {}", servletRequest.getRemoteAddr());
                return false;
            }

            // 验证 JWT 令牌
            if (!jwtTokenProvider.validateToken(token)) {
                logger.warn("WebSocket 握手被拒绝 - 令牌无效, IP: {}", servletRequest.getRemoteAddr());
                return false;
            }

            // 从令牌中提取用户名并存入 WebSocket 会话属性
            String username = jwtTokenProvider.getUsernameFromToken(token);
            attributes.put(ATTR_USERNAME, username);

            logger.info("WebSocket 握手认证成功 - 用户: {}, IP: {}", username, servletRequest.getRemoteAddr());
            return true;
        }

        logger.warn("WebSocket 握手被拒绝 - 非 HTTP 请求");
        return false;
    }

    /**
     * 握手完成后回调
     */
    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // 无需处理
    }
}
