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
 * 拦截 STOMP 消息，在消息发送前验证用户身份
 * 防止未授权用户发送消息或订阅主题
 */
@Component
public class JwtChannelInterceptor implements ChannelInterceptor {

    private static final Logger logger = LoggerFactory.getLogger(JwtChannelInterceptor.class);

    private final JwtUtil jwtUtil;

    public JwtChannelInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    /**
     * 消息发送前拦截
     * 验证 CONNECT 命令的 Token，确保用户身份合法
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

        StompCommand command = accessor.getCommand();

        // 只验证 CONNECT 命令（连接时）
        if (StompCommand.CONNECT.equals(command)) {
            return handleConnect(accessor, message);
        }

        // 验证 SEND 命令（发送消息时）
        if (StompCommand.SEND.equals(command)) {
            return handleSend(accessor, message);
        }

        // 验证 SUBSCRIBE 命令（订阅时）
        if (StompCommand.SUBSCRIBE.equals(command)) {
            return handleSubscribe(accessor, message);
        }

        return message;
    }

    /**
     * 处理 CONNECT 命令
     * 验证 Token 并将用户名存入消息头
     */
    private Message<?> handleConnect(StompHeaderAccessor accessor, Message<?> message) {
        try {
            // 1. 从 STOMP 头中获取 Token
            String token = accessor.getFirstNativeHeader("Authorization");
            
            if (token == null || token.isEmpty()) {
                // 尝试从 token 头获取
                token = accessor.getFirstNativeHeader("token");
            }

            // 处理 Bearer 前缀
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
            }

            if (token == null || token.isEmpty()) {
                // 如果 STOMP 头中没有 Token，尝试从会话属性获取（握手时存入的）
                Object sessionToken = accessor.getSessionAttributes() != null 
                    ? accessor.getSessionAttributes().get("token") 
                    : null;
                
                if (sessionToken != null) {
                    token = sessionToken.toString();
                }
            }

            if (token == null || token.isEmpty()) {
                logger.warn("STOMP CONNECT 失败：未提供 Token");
                throw new SecurityException("未提供认证 Token");
            }

            // 2. 验证 Token
            if (!jwtUtil.validateToken(token)) {
                logger.warn("STOMP CONNECT 失败：Token 无效或已过期");
                throw new SecurityException("Token 无效或已过期");
            }

            // 3. 获取用户名
            String username = jwtUtil.getUsernameFromToken(token);
            
            if (username == null || username.isEmpty()) {
                logger.warn("STOMP CONNECT 失败：无法从 Token 获取用户名");
                throw new SecurityException("无效的 Token");
            }

            // 4. 将用户名存入消息头和会话属性，供后续使用
            accessor.setUser(() -> username);
            
            if (accessor.getSessionAttributes() != null) {
                accessor.getSessionAttributes().put("username", username);
                accessor.getSessionAttributes().put("authenticated", true);
            }

            logger.info("STOMP CONNECT 成功 - 用户名: {}, SessionId: {}", 
                       username, accessor.getSessionId());

            return message;

        } catch (SecurityException e) {
            logger.error("STOMP CONNECT 安全异常", e);
            throw e;
        } catch (Exception e) {
            logger.error("STOMP CONNECT 处理异常", e);
            throw new SecurityException("认证失败");
        }
    }

    /**
     * 处理 SEND 命令
     * 验证用户是否已认证
     */
    private Message<?> handleSend(StompHeaderAccessor accessor, Message<?> message) {
        // 检查用户是否已认证
        boolean isAuthenticated = checkAuthentication(accessor);
        
        if (!isAuthenticated) {
            logger.warn("STOMP SEND 拒绝：用户未认证 - SessionId: {}", accessor.getSessionId());
            throw new SecurityException("用户未认证，无法发送消息");
        }

        // 获取认证的用户名
        String authenticatedUsername = getAuthenticatedUsername(accessor);
        
        logger.debug("STOMP SEND 允许 - 用户名: {}, SessionId: {}", 
                    authenticatedUsername, accessor.getSessionId());

        return message;
    }

    /**
     * 处理 SUBSCRIBE 命令
     * 验证用户是否已认证
     */
    private Message<?> handleSubscribe(StompHeaderAccessor accessor, Message<?> message) {
        // 检查用户是否已认证
        boolean isAuthenticated = checkAuthentication(accessor);
        
        if (!isAuthenticated) {
            logger.warn("STOMP SUBSCRIBE 拒绝：用户未认证 - SessionId: {}", accessor.getSessionId());
            throw new SecurityException("用户未认证，无法订阅主题");
        }

        // 获取认证的用户名
        String authenticatedUsername = getAuthenticatedUsername(accessor);
        
        logger.debug("STOMP SUBSCRIBE 允许 - 用户名: {}, SessionId: {}, Destination: {}", 
                    authenticatedUsername, 
                    accessor.getSessionId(),
                    accessor.getDestination());

        return message;
    }

    /**
     * 检查用户是否已认证
     */
    private boolean checkAuthentication(StompHeaderAccessor accessor) {
        // 1. 检查 Principal
        if (accessor.getUser() != null && accessor.getUser().getName() != null) {
            return true;
        }

        // 2. 检查会话属性中的认证标记
        if (accessor.getSessionAttributes() != null) {
            Boolean authenticated = (Boolean) accessor.getSessionAttributes().get("authenticated");
            if (authenticated != null && authenticated) {
                return true;
            }
        }

        return false;
    }

    /**
     * 获取已认证的用户名
     */
    private String getAuthenticatedUsername(StompHeaderAccessor accessor) {
        // 1. 从 Principal 获取
        if (accessor.getUser() != null && accessor.getUser().getName() != null) {
            return accessor.getUser().getName();
        }

        // 2. 从会话属性获取
        if (accessor.getSessionAttributes() != null) {
            String username = (String) accessor.getSessionAttributes().get("username");
            if (username != null) {
                return username;
            }
        }

        return "unknown";
    }
}
