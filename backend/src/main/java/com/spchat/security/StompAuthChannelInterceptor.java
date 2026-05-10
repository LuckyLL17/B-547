package com.spchat.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * STOMP 通道拦截器
 * 在 STOMP CONNECT 阶段验证 JWT 令牌，防止通过 WebSocket 发送伪造的 CONNECT 帧
 */
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final Logger logger = LoggerFactory.getLogger(StompAuthChannelInterceptor.class);

    private static final String HEADER_AUTH = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ATTR_USERNAME = "username";

    private final JwtTokenProvider jwtTokenProvider;

    public StompAuthChannelInterceptor(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /**
     * 拦截入站消息
     * 在 STOMP CONNECT 命令时验证 JWT 令牌，并将认证用户信息存入会话
     *
     * @param message 消息
     * @param channel 通道
     * @return 处理后的消息，若认证失败则返回 null 拒绝连接
     */
    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            // 从 STOMP 头部获取 Authorization 字段
            String authHeader = accessor.getFirstNativeHeader(HEADER_AUTH);

            if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
                logger.warn("STOMP CONNECT 被拒绝 - 缺少有效的 Authorization 头部");
                return null;
            }

            String token = authHeader.substring(BEARER_PREFIX.length());

            // 验证 JWT 令牌
            if (!jwtTokenProvider.validateToken(token)) {
                logger.warn("STOMP CONNECT 被拒绝 - 令牌无效");
                return null;
            }

            // 从令牌中提取用户名并存入 STOMP 会话属性
            String username = jwtTokenProvider.getUsernameFromToken(token);

            if (accessor.getSessionAttributes() != null) {
                accessor.getSessionAttributes().put(ATTR_USERNAME, username);
            }

            logger.info("STOMP CONNECT 认证成功 - 用户: {}", username);
        }

        return message;
    }
}
