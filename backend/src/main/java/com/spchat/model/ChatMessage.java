package com.spchat.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;

/**
 * 聊天消息实体类
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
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

    /**
     * 创建聊天消息
     */
    public static ChatMessage createChatMessage(String sender, String content) {
        return ChatMessage.builder()
                .type(MessageType.CHAT)
                .sender(sender)
                .content(content)
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * 创建加入消息
     */
    public static ChatMessage createJoinMessage(String sender, Integer onlineCount) {
        return ChatMessage.builder()
                .type(MessageType.JOIN)
                .sender(sender)
                .content(sender + " 加入了聊天室")
                .timestamp(LocalDateTime.now())
                .onlineCount(onlineCount)
                .build();
    }

    /**
     * 创建离开消息
     */
    public static ChatMessage createLeaveMessage(String sender, Integer onlineCount) {
        return ChatMessage.builder()
                .type(MessageType.LEAVE)
                .sender(sender)
                .content(sender + " 离开了聊天室")
                .timestamp(LocalDateTime.now())
                .onlineCount(onlineCount)
                .build();
    }
}
