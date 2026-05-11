package com.spchat.model;

import com.fasterxml.jackson.annotation.JsonFormat;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;

/**
 * 聊天消息实体类
 * 注意：由于 Lombok 在高版本 Java 上的兼容性问题，手动实现 getter/setter
 */
public class ChatMessage {

    /**
     * 消息类型
     */
    @NotNull(message = "消息类型不能为空")
    private MessageType type;

    /**
     * 消息内容
     */
    @Size(max = 1000, message = "消息内容不能超过1000个字符")
    private String content;

    /**
     * 发送者用户名
     */
    @NotBlank(message = "用户名不能为空")
    @Size(min = 1, max = 50, message = "用户名长度必须在1-50个字符之间")
    private String sender;

    /**
     * 发送时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime timestamp;

    /**
     * 在线用户数
     */
    private Integer onlineCount;

    // 默认构造函数
    public ChatMessage() {
    }

    // 全参构造函数
    public ChatMessage(MessageType type, String content, String sender, 
                       LocalDateTime timestamp, Integer onlineCount) {
        this.type = type;
        this.content = content;
        this.sender = sender;
        this.timestamp = timestamp;
        this.onlineCount = onlineCount;
    }

    // Getter 和 Setter 方法
    public MessageType getType() {
        return type;
    }

    public void setType(MessageType type) {
        this.type = type;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getSender() {
        return sender;
    }

    public void setSender(String sender) {
        this.sender = sender;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public Integer getOnlineCount() {
        return onlineCount;
    }

    public void setOnlineCount(Integer onlineCount) {
        this.onlineCount = onlineCount;
    }

    /**
     * 创建聊天消息
     */
    public static ChatMessage createChatMessage(String sender, String content) {
        ChatMessage message = new ChatMessage();
        message.setType(MessageType.CHAT);
        message.setSender(sender);
        message.setContent(content);
        message.setTimestamp(LocalDateTime.now());
        return message;
    }

    /**
     * 创建加入消息
     */
    public static ChatMessage createJoinMessage(String sender, Integer onlineCount) {
        ChatMessage message = new ChatMessage();
        message.setType(MessageType.JOIN);
        message.setSender(sender);
        message.setContent(sender + " 加入了聊天室");
        message.setTimestamp(LocalDateTime.now());
        message.setOnlineCount(onlineCount);
        return message;
    }

    /**
     * 创建离开消息
     */
    public static ChatMessage createLeaveMessage(String sender, Integer onlineCount) {
        ChatMessage message = new ChatMessage();
        message.setType(MessageType.LEAVE);
        message.setSender(sender);
        message.setContent(sender + " 离开了聊天室");
        message.setTimestamp(LocalDateTime.now());
        message.setOnlineCount(onlineCount);
        return message;
    }
}
