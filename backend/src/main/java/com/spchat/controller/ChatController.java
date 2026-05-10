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
     * 从 WebSocket 会话属性中获取已认证的用户名
     * JWT 认证通过后，用户名由拦截器写入会话属性，客户端不可伪造
     *
     * @param headerAccessor 消息头访问器
     * @return 已认证的用户名
     * @throws IllegalArgumentException 如果会话中不存在认证用户信息
     */
    private String getAuthenticatedUsername(SimpMessageHeaderAccessor headerAccessor) {
        if (headerAccessor.getSessionAttributes() != null) {
            String authenticatedUser = (String) headerAccessor.getSessionAttributes().get("username");
            if (authenticatedUser != null && !authenticatedUser.trim().isEmpty()) {
                return authenticatedUser;
            }
        }
        throw new IllegalArgumentException("未认证的用户，请先登录获取有效令牌");
    }

    /**
     * 处理发送消息请求
     * 客户端发送消息到 /app/chat.sendMessage
     * 服务端广播消息到 /topic/public
     * 从 WebSocket 会话属性中获取已认证用户名，防止客户端伪造发送者
     *
     * @param chatMessage 聊天消息
     * @param headerAccessor 消息头访问器
     * @return 处理后的消息
     */
    @MessageMapping("/chat.sendMessage")
    @SendTo("/topic/public")
    public ChatMessage sendMessage(@Valid @Payload ChatMessage chatMessage,
                                   SimpMessageHeaderAccessor headerAccessor) {
        // 从会话属性获取已认证的用户名，覆盖客户端传入的 sender（防止伪造）
        String authenticatedSender = getAuthenticatedUsername(headerAccessor);

        // 验证消息内容
        validateMessageContent(chatMessage);

        // 使用已认证的用户名作为发送者
        chatMessage.setSender(authenticatedSender);
        chatMessage.setTimestamp(LocalDateTime.now());
        chatMessage.setType(MessageType.CHAT);

        logger.info("收到聊天消息 - 发送者: {}, 内容: {}", 
                    authenticatedSender, 
                    truncateContent(chatMessage.getContent()));

        return chatMessage;
    }

    /**
     * 处理用户加入请求
     * 客户端发送加入请求到 /app/chat.addUser
     * 服务端广播加入消息到 /topic/public
     * 从 WebSocket 会话属性中获取已认证用户名，防止冒充他人加入
     *
     * @param chatMessage 包含用户名的消息
     * @param headerAccessor 消息头访问器
     * @return 加入消息
     */
    @MessageMapping("/chat.addUser")
    @SendTo("/topic/public")
    public ChatMessage addUser(@Valid @Payload ChatMessage chatMessage,
                               SimpMessageHeaderAccessor headerAccessor) {
        // 从会话属性获取已认证的用户名，覆盖客户端传入的 sender（防止冒充）
        String authenticatedUsername = getAuthenticatedUsername(headerAccessor);

        // 在 WebSocket 会话中添加用户名
        Objects.requireNonNull(headerAccessor.getSessionAttributes())
               .put("username", authenticatedUsername);

        // 获取当前在线用户数
        int onlineCount = eventListener.getOnlineUserCount();

        // 创建加入消息
        ChatMessage joinMessage = ChatMessage.createJoinMessage(authenticatedUsername, onlineCount);

        logger.info("用户加入聊天室 - 用户名: {}, SessionId: {}, 在线人数: {}", 
                    authenticatedUsername, 
                    headerAccessor.getSessionId(),
                    onlineCount);

        return joinMessage;
    }

    /**
     * 验证消息内容（发送者由服务端从会话属性获取，客户端不可伪造）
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
     * 截断消息内容用于日志输出
     */
    private String truncateContent(String content) {
        if (content == null) {
            return "";
        }
        return content.length() > 50 ? content.substring(0, 50) + "..." : content;
    }
}
