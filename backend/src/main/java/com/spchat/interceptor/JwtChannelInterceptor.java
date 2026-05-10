package com.spchat.interceptor;

import com.spchat.util.JwtUtil;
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
 * JWT 通道拦截器
 * 拦截 STOMP 消息，在 CONNECT 阶段验证 JWT Token
 * 确保只有持有有效 Token 的用户才能发送消息
 */
@Component
public class JwtChannelInterceptor implements ChannelInterceptor {

    private static final Logger logger = LoggerFactory.getLogger(JwtChannelInterceptor.class);

    private final JwtUtil jwtUtil;

    public JwtChannelInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    /**
     * 消息发送前的拦截处理
     * 对 CONNECT 命令进行 Token 验证
     *
     * @param message 消息
     * @param channel 消息通道
     * @return 处理后的消息
     */
    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null) {
            return message;
        }

        // 只在 CONNECT 阶段进行 Token 验证
        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String token = extractToken(accessor);

            if (token == null || token.isEmpty()) {
                logger.warn("STOMP CONNECT 失败 - 未提供 Token");
                throw new IllegalArgumentException("未提供有效的 Token");
            }

            try {
                if (jwtUtil.validateToken(token)) {
                    String username = jwtUtil.extractUsername(token);
                    logger.info("STOMP CONNECT 成功 - 用户名: {}", username);

                    // 将用户名存入消息头
                    accessor.setUser(() -> username);

                    // 将会话属性中的用户名也设置一下
                    if (accessor.getSessionAttributes() != null) {
                        accessor.getSessionAttributes().put("username", username);
                    }
                } else {
                    logger.warn("STOMP CONNECT 失败 - Token 无效或已过期");
                    throw new IllegalArgumentException("Token 无效或已过期");
                }
            } catch (Exception e) {
                logger.error("STOMP CONNECT 异常: {}", e.getMessage());
                throw new IllegalArgumentException("Token 验证失败: " + e.getMessage());
            }
        }

        return message;
    }

    /**
     * 从 STOMP 消息头中提取 Token
     *
     * @param accessor STOMP 消息头访问器
     * @return JWT Token
     */
    private String extractToken(StompHeaderAccessor accessor) {
        // 尝试从 Authorization 头获取 Token
        String authHeader = accessor.getFirstNativeHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }

        // 尝试从 token 头获取 Token
        String token = accessor.getFirstNativeHeader("token");
        if (token != null && !token.isEmpty()) {
            return token;
        }

        // 尝试从会话属性获取 Token
        if (accessor.getSessionAttributes() != null) {
            Object sessionToken = accessor.getSessionAttributes().get("token");
            if (sessionToken != null) {
                return sessionToken.toString();
            }
        }

        return null;
    }
}
