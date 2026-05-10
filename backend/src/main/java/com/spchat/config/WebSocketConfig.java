package com.spchat.config;

import com.spchat.security.StompAuthChannelInterceptor;
import com.spchat.security.WebSocketAuthInterceptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

/**
 * WebSocket 配置类
 * 配置 STOMP 协议端点、消息代理、传输参数等
 * 集成 JWT 认证拦截器，保护 WebSocket 连接安全
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private static final Logger logger = LoggerFactory.getLogger(WebSocketConfig.class);

    @Value("${app.websocket.endpoint:/ws}")
    private String websocketEndpoint;

    @Value("${app.websocket.broker.prefix:/topic}")
    private String brokerPrefix;

    @Value("${app.websocket.broker.application-destination-prefix:/app}")
    private String applicationDestinationPrefix;

    @Value("${app.websocket.allowed-origins:*}")
    private String allowedOrigins;

    private final WebSocketAuthInterceptor webSocketAuthInterceptor;
    private final StompAuthChannelInterceptor stompAuthChannelInterceptor;

    public WebSocketConfig(WebSocketAuthInterceptor webSocketAuthInterceptor,
                           StompAuthChannelInterceptor stompAuthChannelInterceptor) {
        this.webSocketAuthInterceptor = webSocketAuthInterceptor;
        this.stompAuthChannelInterceptor = stompAuthChannelInterceptor;
    }

    /**
     * 配置消息代理
     * - 启用简单消息代理，用于将消息广播给订阅的客户端
     * - 设置应用程序目的地前缀，用于过滤目标为应用程序带注解方法的消息
     */
    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // 启用简单内存消息代理，用于向客户端发送消息
        registry.enableSimpleBroker(brokerPrefix);
        
        // 设置应用程序目的地前缀
        registry.setApplicationDestinationPrefixes(applicationDestinationPrefix);
        
        // 设置用户目的地前缀（用于点对点消息）
        registry.setUserDestinationPrefix("/user");
        
        logger.info("消息代理配置完成 - Broker前缀: {}, App前缀: {}", 
                    brokerPrefix, applicationDestinationPrefix);
    }

    /**
     * 注册 STOMP 端点
     * - 配置 WebSocket 握手端点
     * - 启用 SockJS 支持（用于不支持 WebSocket 的浏览器）
     * - 添加握手拦截器，在握手阶段验证 JWT 令牌
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint(websocketEndpoint)
                .setAllowedOriginPatterns(allowedOrigins)
                .addInterceptors(webSocketAuthInterceptor)
                .withSockJS()
                .setStreamBytesLimit(512 * 1024)  // 512KB
                .setHttpMessageCacheSize(1000)
                .setDisconnectDelay(30 * 1000);  // 30 秒
        
        logger.info("STOMP 端点注册完成 - 端点: {}, 允许的来源: {}, 已启用 JWT 握手认证", 
                    websocketEndpoint, allowedOrigins);
    }

    /**
     * 配置客户端入站通道拦截器
     * 在 STOMP CONNECT 阶段验证 JWT 令牌，防止未认证的客户端订阅和发送消息
     */
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(stompAuthChannelInterceptor);
        logger.info("已注册 STOMP 通道认证拦截器");
    }

    /**
     * 配置 WebSocket 传输参数
     */
    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registry) {
        registry.setMessageSizeLimit(64 * 1024)  // 64KB
                .setSendBufferSizeLimit(512 * 1024)  // 512KB
                .setSendTimeLimit(20 * 1000);  // 20 秒
        
        logger.info("WebSocket 传输参数配置完成");
    }
}
