package com.spchat.controller;

import com.spchat.handler.WebSocketEventListener;
import com.spchat.model.ChatMessage;
import com.spchat.model.MessageType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;

import javax.validation.Valid;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 聊天消息控制器
 * 处理客户端发送的消息并广播给所有订阅者
 */
@Controller
@Validated
public class ChatController {

    private static final Logger logger = LoggerFactory.getLogger(ChatController.class);

    private final SimpMessagingTemplate messagingTemplate;
    private final WebSocketEventListener eventListener;

    @Value("${app.chat.max-message-length:1000}")
    private int maxMessageLength;

    @Value("${app.chat.max-username-length:50}")
    private int maxUsernameLength;

    public ChatController(SimpMessagingTemplate messagingTemplate, 
                         WebSocketEventListener eventListener) {
        this.messagingTemplate = messagingTemplate;
        this.eventListener = eventListener;
    }

    /**
     * 处理发送消息请求
     * 客户端发送消息到 /app/chat.sendMessage
     * 服务端广播消息到 /topic/public
     *
     * @param chatMessage 聊天消息
     * @param headerAccessor 消息头访问器（用于获取认证用户信息）
     * @return 处理后的消息
     */
    @MessageMapping("/chat.sendMessage")
    @SendTo("/topic/public")
    public ChatMessage sendMessage(@Valid @Payload ChatMessage chatMessage,
                                   SimpMessageHeaderAccessor headerAccessor) {
        // 1. 验证用户身份（确保用户已通过 JWT 认证）
        String authenticatedUsername = getAuthenticatedUsername(headerAccessor);
        
        if (authenticatedUsername == null) {
            throw new SecurityException("用户未认证，无法发送消息");
        }

        // 2. 参数验证
        validateMessage(chatMessage);

        // 3. 安全验证：强制使用认证的用户名（防止伪造发送者身份）
        // 这里强制覆盖消息中的 sender，确保与认证用户一致
        // 这是关键的安全措施，防止用户冒用他人身份发送消息
        chatMessage.setSender(authenticatedUsername);

        // 设置时间戳
        chatMessage.setTimestamp(LocalDateTime.now());
        chatMessage.setType(MessageType.CHAT);

        logger.info("收到聊天消息 - 发送者: {}, 内容: {}", 
                    chatMessage.getSender(), 
                    truncateContent(chatMessage.getContent()));

        return chatMessage;
    }

    /**
     * 处理用户加入请求
     * 客户端发送加入请求到 /app/chat.addUser
     * 服务端广播加入消息到 /topic/public
     *
     * 注意：用户必须先通过 JWT 认证才能调用此方法
     *
     * @param chatMessage 包含用户名的消息（可选，优先使用认证的用户名）
     * @param headerAccessor 消息头访问器
     * @return 加入消息
     */
    @MessageMapping("/chat.addUser")
    @SendTo("/topic/public")
    public ChatMessage addUser(@Valid @Payload ChatMessage chatMessage,
                               SimpMessageHeaderAccessor headerAccessor) {
        // 1. 获取并验证认证的用户名（关键安全措施）
        String authenticatedUsername = getAuthenticatedUsername(headerAccessor);
        
        if (authenticatedUsername == null || authenticatedUsername.trim().isEmpty()) {
            throw new SecurityException("用户未认证，无法加入聊天室");
        }

        // 2. 安全验证：强制使用认证的用户名
        // 忽略客户端发送的用户名，确保使用 JWT Token 中认证的用户名
        // 这可以防止用户冒用他人身份加入聊天室
        String username = authenticatedUsername;

        // 3. 在 WebSocket 会话中添加用户名
        Objects.requireNonNull(headerAccessor.getSessionAttributes())
               .put("username", username);

        // 4. 注册会话用户到监听器
        eventListener.registerSessionUser(headerAccessor.getSessionId(), username);

        // 5. 获取当前在线用户数
        int onlineCount = eventListener.getOnlineUserCount();

        // 6. 创建加入消息
        ChatMessage joinMessage = ChatMessage.createJoinMessage(username, onlineCount);

        logger.info("用户加入聊天室 - 用户名: {}, SessionId: {}, 在线人数: {}", 
                    username, 
                    headerAccessor.getSessionId(),
                    onlineCount);

        return joinMessage;
    }

    /**
     * 验证消息内容
     */
    private void validateMessage(ChatMessage message) {
        if (message == null) {
            throw new IllegalArgumentException("消息不能为空");
        }

        if (message.getSender() == null || message.getSender().trim().isEmpty()) {
            throw new IllegalArgumentException("发送者用户名不能为空");
        }

        if (message.getSender().length() > maxUsernameLength) {
            throw new IllegalArgumentException("用户名长度不能超过 " + maxUsernameLength + " 个字符");
        }

        if (message.getContent() == null || message.getContent().trim().isEmpty()) {
            throw new IllegalArgumentException("消息内容不能为空");
        }

        if (message.getContent().length() > maxMessageLength) {
            throw new IllegalArgumentException("消息内容长度不能超过 " + maxMessageLength + " 个字符");
        }
    }

    /**
     * 验证并获取用户名
     */
    private String validateAndGetUsername(ChatMessage message) {
        if (message == null || message.getSender() == null || message.getSender().trim().isEmpty()) {
            throw new IllegalArgumentException("用户名不能为空");
        }

        String username = message.getSender().trim();

        if (username.length() > maxUsernameLength) {
            throw new IllegalArgumentException("用户名长度不能超过 " + maxUsernameLength + " 个字符");
        }

        return username;
    }

    /**
     * 截断消息内容用于日志输出
     */
    private String truncateContent(String content) {
        if (content == null) {
            return "";
        }
        return content.length() > 50 ? content.substring(0, 50) + "..." : content;
    }

    /**
     * 从消息头获取认证的用户名
     * 优先从 Principal 获取，其次从会话属性获取
     * 这是安全认证的关键方法
     */
    private String getAuthenticatedUsername(SimpMessageHeaderAccessor headerAccessor) {
        // 1. 优先从 Principal 获取（JWT 通道拦截器设置的）
        if (headerAccessor.getUser() != null && headerAccessor.getUser().getName() != null) {
            return headerAccessor.getUser().getName();
        }

        // 2. 其次从会话属性获取（JWT 握手拦截器设置的）
        if (headerAccessor.getSessionAttributes() != null) {
            String username = (String) headerAccessor.getSessionAttributes().get("username");
            if (username != null && !username.trim().isEmpty()) {
                return username.trim();
            }
        }

        // 3. 都没有则返回 null，表示未认证
        logger.warn("无法获取认证用户名 - SessionId: {}", headerAccessor.getSessionId());
        return null;
    }
}
