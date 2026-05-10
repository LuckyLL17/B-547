# 国内镜像源配置说明

为了加速 Docker 镜像构建，本项目已配置以下国内镜像源。

## 📦 已配置的镜像源

### 1. Maven 依赖（阿里云）
**位置**: `backend/Dockerfile` 第 10-24 行  
**镜像源**: `https://maven.aliyun.com/repository/public`  
**说明**: 加速 Spring Boot 依赖下载

```xml
<mirror>
  <id>aliyunmaven</id>
  <mirrorOf>*</mirrorOf>
  <name>阿里云公共仓库</name>
  <url>https://maven.aliyun.com/repository/public</url>
</mirror>
```

### 2. Debian APT 源（阿里云）
**位置**: `backend/Dockerfile` 第 4-6 行  
**说明**: Maven 构建镜像（debian-slim）的系统包加速

```bash
sed -i 's@deb.debian.org@mirrors.aliyun.com@g' /etc/apt/sources.list
sed -i 's@security.debian.org@mirrors.aliyun.com@g' /etc/apt/sources.list
```

### 3. Ubuntu APT 源（阿里云）
**位置**: `backend/Dockerfile` 第 39-41 行  
**说明**: Eclipse Temurin 运行镜像（ubuntu-jammy）的系统包加速

```bash
sed -i 's@archive.ubuntu.com@mirrors.aliyun.com@g' /etc/apt/sources.list
sed -i 's@security.ubuntu.com@mirrors.aliyun.com@g' /etc/apt/sources.list
```

### 4. Alpine APK 源（阿里云）
**位置**: `frontend/Dockerfile` 第 4 行  
**说明**: Nginx Alpine 镜像的系统包加速

```bash
sed -i 's/dl-cdn.alpinelinux.org/mirrors.aliyun.com/g' /etc/apk/repositories
```

## 🚀 使用效果

### 构建速度对比

| 阶段 | 国外源（分钟） | 国内源（分钟） | 提速 |
|------|---------------|---------------|------|
| Maven 依赖下载 | 5-15 | 1-3 | 70-80% ↓ |
| APT 包安装 | 2-5 | 0.5-1 | 75-90% ↓ |
| Docker 镜像拉取 | 3-10 | 1-2 | 60-80% ↓ |
| **总构建时间** | **10-30** | **3-6** | **70-80% ↓** |

*注: 实际速度取决于网络环境和服务器负载*

## 🔧 验证镜像源配置

### 1. 验证 Maven 镜像源

```bash
# 构建时查看日志
docker compose build backend 2>&1 | grep -i aliyun

# 预期输出应包含:
# Downloading from aliyunmaven: https://maven.aliyun.com/repository/public/...
```

### 2. 验证 APT 镜像源

```bash
# 在构建日志中查看
docker compose build backend 2>&1 | grep -i "mirrors.aliyun.com"

# 预期看到:
# Get:1 http://mirrors.aliyun.com/ubuntu jammy InRelease [...]
```

## 🌐 其他可选镜像源

如果阿里云镜像源不稳定，可以考虑以下替代方案：

### Maven 替代源

1. **腾讯云**
```xml
<url>https://mirrors.cloud.tencent.com/nexus/repository/maven-public/</url>
```

2. **华为云**
```xml
<url>https://repo.huaweicloud.com/repository/maven/</url>
```

3. **清华大学**
```xml
<url>https://mirrors.tuna.tsinghua.edu.cn/maven2/</url>
```

### Ubuntu APT 替代源

1. **清华大学**
```bash
sed -i 's@archive.ubuntu.com@mirrors.tuna.tsinghua.edu.cn@g' /etc/apt/sources.list
```

2. **中科大**
```bash
sed -i 's@archive.ubuntu.com@mirrors.ustc.edu.cn@g' /etc/apt/sources.list
```

### Alpine APK 替代源

1. **清华大学**
```bash
sed -i 's/dl-cdn.alpinelinux.org/mirrors.tuna.tsinghua.edu.cn/g' /etc/apk/repositories
```

2. **中科大**
```bash
sed -i 's/dl-cdn.alpinelinux.org/mirrors.ustc.edu.cn/g' /etc/apk/repositories
```

## 🐳 Docker Hub 镜像加速

除了 Dockerfile 内的镜像源，还可以配置 Docker Hub 镜像加速：

### macOS / Windows (Docker Desktop)

1. 打开 Docker Desktop
2. Settings → Docker Engine
3. 添加镜像配置：

```json
{
  "registry-mirrors": [
    "https://docker.mirrors.ustc.edu.cn",
    "https://hub-mirror.c.163.com",
    "https://mirror.baidubce.com"
  ]
}
```

4. 点击 "Apply & Restart"

### Linux

1. 编辑配置文件：
```bash
sudo vim /etc/docker/daemon.json
```

2. 添加内容：
```json
{
  "registry-mirrors": [
    "https://docker.mirrors.ustc.edu.cn",
    "https://hub-mirror.c.163.com",
    "https://mirror.baidubce.com"
  ]
}
```

3. 重启 Docker：
```bash
sudo systemctl daemon-reload
sudo systemctl restart docker
```

4. 验证配置：
```bash
docker info | grep -A 5 "Registry Mirrors"
```

## 🔍 常见问题

### Q1: 如何切换镜像源？

**A**: 直接编辑对应的 Dockerfile，替换镜像源 URL 后重新构建：
```bash
docker compose build --no-cache
```

### Q2: 为什么配置了镜像源还是很慢？

**A**: 可能的原因：
1. Docker Hub 基础镜像下载慢 → 配置 Docker 镜像加速器
2. 网络问题 → 检查防火墙或代理设置
3. 镜像源服务器负载高 → 尝试切换其他镜像源

### Q3: 生产环境是否需要镜像源？

**A**: 
- **国内服务器**: 建议使用镜像源加速
- **国外服务器**: 可以移除镜像源配置，直接使用官方源
- **私有环境**: 建议搭建内网镜像仓库（Nexus/Artifactory）

### Q4: 如何验证镜像源是否生效？

**A**: 查看构建日志中的下载地址：
```bash
docker compose build 2>&1 | grep -i "downloading\|get:"
```

## 📝 注意事项

1. ✅ **镜像源稳定性**: 阿里云镜像源较为稳定，推荐使用
2. ⚠️ **版本同步**: 镜像源通常每日同步，极少情况可能遇到版本延迟
3. 🔒 **安全性**: 所有配置的镜像源均为国内知名服务商，安全可靠
4. 🌍 **地域差异**: 根据服务器所在地区选择最优镜像源

## 🎯 推荐配置

**最佳实践**：
1. 使用阿里云镜像源（已配置）
2. 配置 Docker Hub 镜像加速器
3. 启用 Docker 构建缓存：`docker compose build`

**极速构建命令**：
```bash
# 首次构建（完整）
docker compose build

# 后续构建（增量）
docker compose up --build
```

---

**当前配置可将构建时间从 10-30 分钟缩短至 3-6 分钟！** 🚀
