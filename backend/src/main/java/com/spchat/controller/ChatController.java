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
     * @param chatMessage    聊天消息
     * @param headerAccessor 消息头访问器
     * @return 处理后的消息
     */
    @MessageMapping("/chat.sendMessage")
    @SendTo("/topic/public")
    public ChatMessage sendMessage(@Valid @Payload ChatMessage chatMessage,
                                   SimpMessageHeaderAccessor headerAccessor) {
        // 从会话属性中获取用户名（由 JWT 拦截器设置）
        String username = getAuthenticatedUsername(headerAccessor);

        // 参数验证
        validateMessageContent(chatMessage);

        // 强制使用已认证的用户名，防止伪造
        chatMessage.setSender(username);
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
     * @param chatMessage    包含用户名的消息
     * @param headerAccessor 消息头访问器
     * @return 加入消息
     */
    @MessageMapping("/chat.addUser")
    @SendTo("/topic/public")
    public ChatMessage addUser(@Valid @Payload ChatMessage chatMessage,
                               SimpMessageHeaderAccessor headerAccessor) {
        // 从会话属性中获取用户名（由 JWT 拦截器设置）
        String username = getAuthenticatedUsername(headerAccessor);

        // 在 WebSocket 会话中添加用户名
        Objects.requireNonNull(headerAccessor.getSessionAttributes())
               .put("username", username);

        // 注册会话用户
        eventListener.registerSessionUser(headerAccessor.getSessionId(), username);

        // 获取当前在线用户数
        int onlineCount = eventListener.getOnlineUserCount();

        // 创建加入消息
        ChatMessage joinMessage = ChatMessage.createJoinMessage(username, onlineCount);

        logger.info("用户加入聊天室 - 用户名: {}, SessionId: {}, 在线人数: {}",
                    username,
                    headerAccessor.getSessionId(),
                    onlineCount);

        return joinMessage;
    }

    /**
     * 从消息头中获取已认证的用户名
     *
     * @param headerAccessor 消息头访问器
     * @return 已认证的用户名
     */
    private String getAuthenticatedUsername(SimpMessageHeaderAccessor headerAccessor) {
        String username = null;

        // 尝试从会话属性中获取用户名
        if (headerAccessor.getSessionAttributes() != null) {
            username = (String) headerAccessor.getSessionAttributes().get("username");
        }

        // 如果会话属性中没有，尝试从 User 对象中获取
        if (username == null && headerAccessor.getUser() != null) {
            username = headerAccessor.getUser().getName();
        }

        if (username == null) {
            logger.warn("无法获取已认证的用户名 - SessionId: {}", headerAccessor.getSessionId());
            throw new IllegalArgumentException("用户未认证");
        }

        return username;
    }

    /**
     * 验证消息内容（不验证发送者，因为发送者由服务端设置）
     */
    private void validateMessageContent(ChatMessage message) {
        if (message == null) {
            throw new IllegalArgumentException("消息不能为空");
        }

        if (message.getContent() == null || message.getContent().trim().isEmpty()) {
            throw new IllegalArgumentException("消息内容不能为空");
        }

        if (message.getContent().length() > maxMessageLength) {
            throw new IllegalArgumentException("消息内容长度不能超过 " + maxMessageLength + " 个字符");
        }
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
}
