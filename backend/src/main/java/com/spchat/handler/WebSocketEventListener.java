package com.spchat.handler;

import com.spchat.model.ChatMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * WebSocket 事件监听器
 * 监听 WebSocket 连接、断开等事件
 */
@Component
public class WebSocketEventListener {

    private static final Logger logger = LoggerFactory.getLogger(WebSocketEventListener.class);

    private final SimpMessagingTemplate messagingTemplate;

    /**
     * 在线用户计数器
     */
    private final AtomicInteger onlineUsers = new AtomicInteger(0);

    /**
     * 会话ID到用户名的映射
     */
    private final Map<String, String> sessionUserMap = new ConcurrentHashMap<>();

    public WebSocketEventListener(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * WebSocket 连接建立事件
     * 当客户端成功建立 WebSocket 连接时触发
     *
     * @param event 连接事件
     */
    @EventListener
    public void handleWebSocketConnectListener(SessionConnectedEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        
        int currentOnlineCount = onlineUsers.incrementAndGet();
        
        logger.info("WebSocket 连接建立 - SessionId: {}, 当前在线用户数: {}", 
                    sessionId, currentOnlineCount);
    }

    /**
     * WebSocket 连接断开事件
     * 当客户端断开 WebSocket 连接时触发
     * 广播用户离开消息给所有在线用户
     *
     * @param event 断开连接事件
     */
    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();

        // 从会话属性中获取用户名
        String username = null;
        if (headerAccessor.getSessionAttributes() != null) {
            username = (String) headerAccessor.getSessionAttributes().get("username");
        }

        // 如果从会话属性中获取不到，尝试从映射中获取
        if (username == null && sessionId != null) {
            username = sessionUserMap.remove(sessionId);
        }

        if (username != null) {
            int currentOnlineCount = onlineUsers.decrementAndGet();
            
            logger.info("用户离开聊天室 - 用户名: {}, SessionId: {}, 当前在线用户数: {}", 
                        username, sessionId, currentOnlineCount);

            // 创建离开消息并广播
            ChatMessage leaveMessage = ChatMessage.createLeaveMessage(username, currentOnlineCount);
            messagingTemplate.convertAndSend("/topic/public", leaveMessage);
        } else {
            // 未注册用户名的连接断开
            int currentOnlineCount = onlineUsers.decrementAndGet();
            logger.info("未注册用户断开连接 - SessionId: {}, 当前在线用户数: {}", 
                        sessionId, currentOnlineCount);
        }
    }

    /**
     * 获取当前在线用户数
     *
     * @return 在线用户数
     */
    public int getOnlineUserCount() {
        return onlineUsers.get();
    }

    /**
     * 注册会话用户
     *
     * @param sessionId 会话ID
     * @param username 用户名
     */
    public void registerSessionUser(String sessionId, String username) {
        if (sessionId != null && username != null) {
            sessionUserMap.put(sessionId, username);
            logger.debug("注册会话用户 - SessionId: {}, 用户名: {}", sessionId, username);
        }
    }

    /**
     * 移除会话用户
     *
     * @param sessionId 会话ID
     */
    public void removeSessionUser(String sessionId) {
        if (sessionId != null) {
            String username = sessionUserMap.remove(sessionId);
            if (username != null) {
                logger.debug("移除会话用户 - SessionId: {}, 用户名: {}", sessionId, username);
            }
        }
    }
}
