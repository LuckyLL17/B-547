#!/bin/bash

# SPChat 快速启动脚本

set -e

echo "================================"
echo "  SPChat 实时聊天室启动脚本"
echo "================================"
echo ""

# 检查 Docker 是否安装
if ! command -v docker &> /dev/null; then
    echo "❌ 错误: 未检测到 Docker，请先安装 Docker"
    exit 1
fi

# 检查 Docker Compose 是否安装
if ! command -v docker compose &> /dev/null; then
    echo "❌ 错误: 未检测到 Docker Compose，请先安装 Docker Compose"
    exit 1
fi

echo "✅ Docker 环境检查通过"
echo ""

# 停止并删除已存在的容器
echo "🧹 清理旧容器..."
docker compose down 2>/dev/null || true
echo ""

# 构建并启动服务
echo "🚀 开始构建和启动服务..."
echo ""
docker compose up --build -d

echo ""
echo "⏳ 等待服务启动..."
sleep 10

# 检查服务状态
echo ""
echo "📊 服务状态："
docker compose ps

echo ""
echo "================================"
echo "  ✅ 启动完成！"
echo "================================"
echo ""
echo "📱 访问地址："
echo "   前端页面: http://localhost"
echo "   后端健康检查: http://localhost:8080/actuator/health"
echo ""
echo "📋 常用命令："
echo "   查看日志: docker compose logs -f"
echo "   停止服务: docker compose down"
echo "   重启服务: docker compose restart"
echo ""
echo "🎉 享受聊天的乐趣！"
echo ""
