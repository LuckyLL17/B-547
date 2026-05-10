# SPChat 快速启动指南

## 🎯 5 分钟启动指南

### 第一步：确认环境

确保已安装：
- Docker 20.10+
- Docker Compose 1.29+

验证安装：
```bash
docker --version
docker compose version
```

### 第二步：启动项目

#### 方式一：使用启动脚本（推荐）

```bash
cd /Users/alex.ni/ai/spchat
./start.sh
```

#### 方式二：手动启动

```bash
cd /Users/alex.ni/ai/spchat
docker compose up --build
```

### 第三步：访问应用

打开浏览器访问：**http://localhost**

### 第四步：开始聊天

1. 输入用户名（例如：张三）
2. 点击"进入聊天室"
3. 发送消息
4. 打开多个浏览器标签测试多用户聊天

## 📸 使用截图说明

### 1. 用户登录页面
- 输入 1-50 个字符的用户名
- 点击"进入聊天室"按钮

### 2. 聊天室主界面
- **顶部**：显示在线用户数和当前用户名
- **中间**：消息列表区域
  - 系统消息（用户加入/离开）显示为灰色居中
  - 其他用户消息显示在左侧，白色背景
  - 自己的消息显示在右侧，蓝色背景
- **底部**：消息输入框
  - 支持最多 1000 个字符
  - 实时显示字符计数
  - 按 Enter 或点击发送按钮发送消息

## 🧪 测试场景

### 场景一：单用户测试
```
1. 打开浏览器
2. 访问 http://localhost
3. 输入用户名：测试用户1
4. 进入聊天室
5. 发送消息："Hello World"
6. 验证消息正确显示
```

### 场景二：多用户实时通讯
```
1. 打开浏览器标签1，用户名：Alice
2. 打开浏览器标签2，用户名：Bob
3. 打开浏览器标签3，用户名：Charlie
4. 观察：每个标签都能看到其他用户的加入消息
5. Alice 发送消息："大家好"
6. 验证：Bob 和 Charlie 立即收到消息
7. Bob 关闭标签
8. 验证：Alice 和 Charlie 看到 Bob 离开的消息
```

### 场景三：断线重连测试
```
1. 进入聊天室
2. 打开浏览器开发者工具 (F12)
3. Network 标签 -> 选择 "Offline" 模拟断网
4. 观察：出现 "连接断开" 提示
5. 取消 "Offline"，恢复网络
6. 验证：自动重新连接成功
```

## 🔍 常用命令

### 查看服务状态
```bash
docker compose ps
```

### 查看实时日志
```bash
# 所有服务
docker compose logs -f

# 仅后端
docker compose logs -f backend

# 仅前端
docker compose logs -f frontend
```

### 重启服务
```bash
# 重启所有服务
docker compose restart

# 仅重启后端
docker compose restart backend
```

### 停止服务
```bash
docker compose down
```

### 完全清理（包括镜像和数据）
```bash
docker compose down -v --rmi all
```

## 🐛 故障排查

### 问题 1: 端口被占用

**错误信息**：`bind: address already in use`

**解决方案**：
```bash
# 查看占用 80 端口的进程
lsof -i :80

# 查看占用 8080 端口的进程
lsof -i :8080

# 停止占用端口的进程或修改 docker-compose.yml 中的端口映射
```

### 问题 2: Docker 镜像构建失败

**解决方案**：
```bash
# 清理 Docker 缓存
docker builder prune -a

# 重新构建
docker compose build --no-cache
docker compose up
```

### 问题 3: WebSocket 连接失败

**排查步骤**：
```bash
# 1. 检查后端是否启动
curl http://localhost:8080/actuator/health

# 2. 查看后端日志
docker compose logs backend | grep -i error

# 3. 检查浏览器控制台错误
# 打开 F12 -> Console 标签查看错误信息
```

### 问题 4: 页面无法访问

**排查步骤**：
```bash
# 1. 检查容器状态
docker compose ps

# 2. 检查 Nginx 配置
docker compose exec frontend cat /etc/nginx/conf.d/nginx.conf

# 3. 重启前端服务
docker compose restart frontend
```

## 📊 性能监控

### 后端健康检查
```bash
curl http://localhost:8080/actuator/health
```

预期输出：
```json
{
  "status": "UP"
}
```

### 查看容器资源使用
```bash
docker stats
```

## 🎓 进阶使用

### 修改配置

1. **修改端口**：编辑 `docker-compose.yml`
2. **修改最大消息长度**：编辑 `backend/src/main/resources/application.yml`
3. **修改 UI 样式**：编辑 `frontend/css/style.css`

### 本地开发模式

#### 后端开发
```bash
cd backend
mvn spring-boot:run
```

#### 前端开发
```bash
cd frontend
python3 -m http.server 8000
# 访问 http://localhost:8000
```

## 🤝 获取帮助

- 查看完整文档：`README.md`
- 查看项目结构：`tree` 或 `ls -R`
- 提交问题：创建 GitHub Issue

## ✅ 验收检查清单

- [ ] Docker 和 Docker Compose 已安装
- [ ] 执行 `docker compose up` 成功启动
- [ ] 访问 http://localhost 能看到登录页面
- [ ] 输入用户名能成功进入聊天室
- [ ] 能够发送和接收消息
- [ ] 打开多个标签页，消息能实时同步
- [ ] 关闭标签页，其他用户能看到离开消息
- [ ] 在线人数统计正确
- [ ] 查看 `docker compose logs` 无严重错误

---

**🎉 恭喜！您已成功启动 SPChat 实时聊天室系统！**
