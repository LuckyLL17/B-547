# SPChat - 实时聊天室系统

![License](https://img.shields.io/badge/license-MIT-blue.svg)
![Java](https://img.shields.io/badge/Java-11-orange.svg)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-2.6.15-brightgreen.svg)
![WebSocket](https://img.shields.io/badge/WebSocket-STOMP-yellow.svg)

基于 Spring Boot + WebSocket 的网页端实时聊天室系统，支持多用户实时通讯、在线状态管理、消息广播等核心功能。

## ✨ 特性

- 🚀 **实时通讯**：基于 WebSocket + STOMP 协议实现毫秒级消息推送
- 👥 **多用户支持**：支持多用户同时在线，实时显示在线人数
- 💬 **消息广播**：支持用户加入/离开/聊天消息的实时广播
- 🎨 **现代化 UI**：响应式设计，支持桌面端和移动端
- 🔒 **参数校验**：完善的参数验证和异常处理机制
- 📊 **日志监控**：完整的日志输出，便于问题排查
- 🐳 **容器化部署**：支持 Docker Compose 一键启动
- 🔄 **自动重连**：WebSocket 断线自动重连机制
- ⚡ **高性能**：内存消息代理，低延迟高并发

## 🏗️ 系统架构

```
┌─────────────────────────────────────────────────────────────┐
│                         Browser                              │
│  (HTML5 + CSS3 + JavaScript + SockJS + STOMP.js)           │
└────────────────────┬────────────────────────────────────────┘
                     │
                     │ WebSocket (STOMP)
                     │
┌────────────────────▼────────────────────────────────────────┐
│                      Nginx (Frontend)                        │
│              (Static Resources + Proxy)                      │
└────────────────────┬────────────────────────────────────────┘
                     │
                     │ HTTP/WebSocket Proxy
                     │
┌────────────────────▼────────────────────────────────────────┐
│                 Spring Boot Backend                          │
│  ┌──────────────────────────────────────────────────────┐   │
│  │  WebSocket Configuration (STOMP)                     │   │
│  ├──────────────────────────────────────────────────────┤   │
│  │  Chat Controller (Message Mapping)                   │   │
│  ├──────────────────────────────────────────────────────┤   │
│  │  Event Listener (Connect/Disconnect)                 │   │
│  ├──────────────────────────────────────────────────────┤   │
│  │  Message Broker (In-Memory)                          │   │
│  ├──────────────────────────────────────────────────────┤   │
│  │  Global Exception Handler                            │   │
│  └──────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────┘
```

## 📋 技术栈

### 后端
- **Java**: JDK 11
- **框架**: Spring Boot 2.6.15
- **通讯协议**: WebSocket + STOMP
- **依赖管理**: Maven
- **日志**: SLF4J + Logback
- **数据校验**: Spring Validation

### 前端
- **基础技术**: HTML5 + CSS3 + JavaScript (ES6+)
- **WebSocket 客户端**: SockJS 1.6.1 + STOMP.js 2.3.3
- **Web 服务器**: Nginx 1.21

### 部署
- **容器化**: Docker + Docker Compose
- **基础镜像**: OpenJDK 11 + Nginx Alpine

## 🚀 快速开始

### 前置要求

- Docker: 20.10+
- Docker Compose: 1.29+

### 一键启动

1. **克隆项目**

```bash
git clone <repository-url>
cd spchat
```

2. **启动服务**

```bash
docker compose up
```

等待构建和启动完成（首次启动约需 3-5 分钟）。

3. **访问应用**

打开浏览器访问：
```
http://localhost
```

4. **停止服务**

```bash
docker compose down
```

## 📁 项目结构

```
spchat/
├── docker-compose.yml          # Docker Compose 编排文件
├── backend/                    # 后端项目
│   ├── Dockerfile             # 后端 Dockerfile
│   ├── pom.xml                # Maven 配置
│   └── src/
│       └── main/
│           ├── java/com/spchat/
│           │   ├── SpChatApplication.java       # 主应用类
│           │   ├── config/
│           │   │   ├── WebSocketConfig.java    # WebSocket 配置
│           │   │   └── WebConfig.java          # Web 配置
│           │   ├── controller/
│           │   │   └── ChatController.java     # 消息处理控制器
│           │   ├── model/
│           │   │   ├── ChatMessage.java        # 消息实体
│           │   │   └── MessageType.java        # 消息类型枚举
│           │   ├── handler/
│           │   │   └── WebSocketEventListener.java  # 事件监听器
│           │   └── exception/
│           │       └── GlobalExceptionHandler.java  # 全局异常处理
│           └── resources/
│               └── application.yml              # 应用配置
└── frontend/                   # 前端项目
    ├── Dockerfile             # 前端 Dockerfile
    ├── nginx.conf             # Nginx 配置
    ├── index.html             # 主页面
    ├── css/
    │   └── style.css          # 样式文件
    └── js/
        └── chat.js            # 业务逻辑
```

## 🔧 配置说明

### 后端配置 (application.yml)

```yaml
server:
  port: 8080  # HTTP 端口

app:
  websocket:
    endpoint: /ws                              # WebSocket 端点
    broker:
      prefix: /topic                          # 消息代理前缀
      application-destination-prefix: /app    # 应用目的地前缀
  chat:
    max-message-length: 1000    # 最大消息长度
    max-username-length: 50     # 最大用户名长度
```

### 前端配置 (js/chat.js)

```javascript
const CONFIG = {
    WS_ENDPOINT: '/ws',                    // WebSocket 端点
    MESSAGE_TOPIC: '/topic/public',        // 消息订阅主题
    SEND_MESSAGE_DEST: '/app/chat.sendMessage',  // 发送消息目的地
    ADD_USER_DEST: '/app/chat.addUser',    // 添加用户目的地
    MAX_MESSAGE_LENGTH: 1000,              // 最大消息长度
    RECONNECT_DELAY: 3000                  // 重连延迟（毫秒）
};
```

## 📝 核心功能说明

### 1. 用户加入聊天室

```javascript
// 前端发送加入请求
stompClient.send('/app/chat.addUser', {}, JSON.stringify({
    sender: username,
    type: 'JOIN'
}));
```

```java
// 后端处理加入请求
@MessageMapping("/chat.addUser")
@SendTo("/topic/public")
public ChatMessage addUser(@Valid @Payload ChatMessage chatMessage,
                           SimpMessageHeaderAccessor headerAccessor) {
    // 在会话中保存用户名
    headerAccessor.getSessionAttributes().put("username", username);
    // 广播加入消息
    return ChatMessage.createJoinMessage(username, onlineCount);
}
```

### 2. 发送聊天消息

```javascript
// 前端发送消息
stompClient.send('/app/chat.sendMessage', {}, JSON.stringify({
    sender: username,
    content: messageContent,
    type: 'CHAT'
}));
```

```java
// 后端处理并广播消息
@MessageMapping("/chat.sendMessage")
@SendTo("/topic/public")
public ChatMessage sendMessage(@Valid @Payload ChatMessage chatMessage) {
    chatMessage.setTimestamp(LocalDateTime.now());
    return chatMessage;
}
```

### 3. 用户离线处理

```java
// 后端监听断开连接事件
@EventListener
public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
    String username = (String) headerAccessor.getSessionAttributes().get("username");
    if (username != null) {
        // 广播离开消息
        ChatMessage leaveMessage = ChatMessage.createLeaveMessage(username, onlineCount);
        messagingTemplate.convertAndSend("/topic/public", leaveMessage);
    }
}
```

## 🧪 测试指南

### 功能测试

1. **单用户测试**
   - 打开浏览器，输入用户名进入聊天室
   - 发送消息，验证消息显示正确

2. **多用户测试**
   - 打开多个浏览器标签页或不同浏览器
   - 使用不同用户名登录
   - 验证消息实时广播到所有用户
   - 验证用户加入/离开消息广播
   - 验证在线人数统计正确

3. **异常场景测试**
   - 测试空消息发送（应被拦截）
   - 测试超长消息（应提示错误）
   - 测试网络断开重连（应自动重连）
   - 测试刷新页面（应重新连接）

### 性能测试

```bash
# 使用 Apache Bench 测试并发连接
ab -n 1000 -c 100 http://localhost/

# 查看后端日志
docker logs -f spchat-backend
```

## 📊 监控和日志

### 查看实时日志

```bash
# 查看后端日志
docker logs -f spchat-backend

# 查看前端日志
docker logs -f spchat-frontend
```

### 健康检查

```bash
# 后端健康检查
curl http://localhost:8080/actuator/health

# 前端健康检查
curl http://localhost/health
```

## 🔍 故障排查

### 常见问题

1. **WebSocket 连接失败**
   - 检查后端是否正常启动：`docker ps`
   - 查看后端日志：`docker logs spchat-backend`
   - 确认端口未被占用：`netstat -an | grep 8080`

2. **页面无法访问**
   - 检查前端容器状态：`docker ps | grep spchat-frontend`
   - 查看 Nginx 日志：`docker logs spchat-frontend`
   - 确认端口 80 未被占用

3. **消息发送失败**
   - 查看浏览器控制台错误信息
   - 检查网络连接状态
   - 验证消息格式是否正确

### 重启服务

```bash
# 重启所有服务
docker compose restart

# 重启后端
docker compose restart backend

# 重启前端
docker compose restart frontend
```

## 🛠️ 开发指南

### 本地开发（不使用 Docker）

#### 后端开发

```bash
cd backend

# 编译
mvn clean package

# 运行
java -jar target/spchat-backend.jar
```

#### 前端开发

```bash
cd frontend

# 使用任意 HTTP 服务器，例如：
python3 -m http.server 8000
# 或
npx serve .
```

### 扩展功能建议

1. **持久化存储**
   - 集成 MySQL/PostgreSQL 存储聊天记录
   - 使用 Redis 管理在线用户列表

2. **高级功能**
   - 私聊功能（点对点消息）
   - 聊天室分组
   - 消息历史记录查询
   - 文件/图片发送
   - 用户认证和授权

3. **性能优化**
   - 使用 RabbitMQ/Kafka 作为外部消息代理
   - 实现消息分页加载
   - 添加消息缓存机制

## 📜 许可证

MIT License

## 👥 贡献

欢迎提交 Issue 和 Pull Request！

## 📮 联系方式

如有问题，请提交 Issue 或联系开发团队。

---

**享受实时聊天的乐趣！** 🎉
