/**
 * SPChat 前端 JavaScript
 * 处理 WebSocket 连接、消息发送和接收
 * 集成 JWT 令牌认证，保护通信安全
 */

'use strict';

// ========================================
// 全局变量
// ========================================

let stompClient = null;
let username = null;
let authToken = null;
let isConnected = false;

// DOM 元素
const usernamePage = document.querySelector('#username-page');
const chatPage = document.querySelector('#chat-page');
const usernameForm = document.querySelector('#username-form');
const messageForm = document.querySelector('#message-form');
const usernameInput = document.querySelector('#username-input');
const messageInput = document.querySelector('#message-input');
const messageList = document.querySelector('#message-list');
const connectingElement = document.querySelector('#connecting');
const currentUserElement = document.querySelector('#current-user');
const userCountElement = document.querySelector('#user-count');
const leaveBtnElement = document.querySelector('#leave-btn');
const charCurrentElement = document.querySelector('#char-current');

// 配置
const CONFIG = {
    WS_ENDPOINT: '/ws',
    AUTH_LOGIN_URL: '/api/auth/login',
    MESSAGE_TOPIC: '/topic/public',
    SEND_MESSAGE_DEST: '/app/chat.sendMessage',
    ADD_USER_DEST: '/app/chat.addUser',
    MAX_MESSAGE_LENGTH: 1000,
    MAX_USERNAME_LENGTH: 50,
    RECONNECT_DELAY: 3000,
    TOAST_DURATION: 3000,
    STORAGE_KEY_TOKEN: 'spchat_token',
    STORAGE_KEY_USERNAME: 'spchat_username'
};

// ========================================
// 初始化
// ========================================

document.addEventListener('DOMContentLoaded', function() {
    usernameForm.addEventListener('submit', handleUsernameSubmit);
    messageForm.addEventListener('submit', handleMessageSubmit);
    leaveBtnElement.addEventListener('click', handleLeave);
    messageInput.addEventListener('input', handleMessageInputChange);
    
    // 检测回车发送消息
    messageInput.addEventListener('keypress', function(e) {
        if (e.key === 'Enter' && !e.shiftKey) {
            e.preventDefault();
            if (messageInput.value.trim() && isConnected) {
                messageForm.dispatchEvent(new Event('submit'));
            }
        }
    });
    
    // 尝试自动恢复上次的令牌和用户名
    tryAutoReconnect();
    
    console.log('SPChat 客户端初始化完成');
});

// ========================================
// JWT 认证
// ========================================

/**
 * 调用登录接口获取 JWT 令牌
 *
 * @param inputUsername 用户名
 * @returns {Promise<string>} JWT 令牌
 */
async function authenticate(inputUsername) {
    const response = await fetch(CONFIG.AUTH_LOGIN_URL, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username: inputUsername })
    });

    if (!response.ok) {
        const errorData = await response.json().catch(() => ({}));
        throw new Error(errorData.error || '认证失败');
    }

    const data = await response.json();
    return data.token;
}

// ========================================
// 用户名处理
// ========================================

async function handleUsernameSubmit(event) {
    event.preventDefault();
    
    const inputUsername = usernameInput.value.trim();
    
    // 验证用户名
    if (!inputUsername) {
        showToast('请输入用户名', 'error');
        return;
    }
    
    if (inputUsername.length > CONFIG.MAX_USERNAME_LENGTH) {
        showToast(`用户名不能超过 ${CONFIG.MAX_USERNAME_LENGTH} 个字符`, 'error');
        return;
    }
    
    // 调用认证接口获取 JWT 令牌
    try {
        showConnecting(true);
        authToken = await authenticate(inputUsername);
        username = inputUsername;
        currentUserElement.textContent = username;
        
        // 保存令牌和用户名到 localStorage
        try {
            localStorage.setItem(CONFIG.STORAGE_KEY_TOKEN, authToken);
            localStorage.setItem(CONFIG.STORAGE_KEY_USERNAME, username);
        } catch (e) {
            console.warn('无法保存认证信息到 localStorage:', e);
        }
        
        // 隐藏用户名页面，显示聊天页面
        usernamePage.classList.add('hidden');
        chatPage.classList.remove('hidden');
        
        // 连接 WebSocket（携带 JWT 令牌）
        connect();
    } catch (error) {
        showConnecting(false);
        console.error('认证失败:', error);
        showToast('登录失败: ' + error.message, 'error');
    }
}

// ========================================
// WebSocket 连接
// ========================================

function connect() {
    if (isConnected) {
        console.warn('WebSocket 已连接');
        return;
    }
    
    if (!authToken) {
        console.error('缺少 JWT 令牌，无法连接');
        showToast('认证信息缺失，请重新登录', 'error');
        resetToLoginPage();
        return;
    }
    
    console.log('正在连接到 WebSocket 服务器...');
    showConnecting(true);
    
    try {
        // 在 SockJS URL 中附加 JWT 令牌参数（握手阶段验证）
        const socket = new SockJS(CONFIG.WS_ENDPOINT + '?token=' + encodeURIComponent(authToken));
        stompClient = Stomp.over(socket);
        
        // 禁用调试日志（生产环境）
        stompClient.debug = function(str) {
            console.log('[STOMP] ' + str);
        };
        
        // 在 STOMP CONNECT 帧中携带 Authorization 头部（STOMP 阶段验证）
        const headers = {
            'Authorization': 'Bearer ' + authToken
        };
        
        stompClient.connect(
            headers,
            onConnected,
            onError
        );
    } catch (error) {
        console.error('WebSocket 连接失败:', error);
        showToast('连接失败，请刷新页面重试', 'error');
        onError(error);
    }
}

function onConnected() {
    console.log('WebSocket 连接成功');
    isConnected = true;
    showConnecting(false);
    
    // 订阅公共消息主题
    stompClient.subscribe(CONFIG.MESSAGE_TOPIC, onMessageReceived);
    
    // 发送加入消息
    const joinMessage = {
        sender: username,
        type: 'JOIN'
    };
    
    stompClient.send(CONFIG.ADD_USER_DEST, {}, JSON.stringify(joinMessage));
    
    // 启用消息输入
    messageInput.disabled = false;
    messageForm.querySelector('.btn-send').disabled = false;
    messageInput.focus();
    
    showToast('已成功加入聊天室', 'success');
}

function onError(error) {
    console.error('WebSocket 错误:', error);
    isConnected = false;
    showConnecting(false);
    
    messageInput.disabled = true;
    messageForm.querySelector('.btn-send').disabled = true;
    
    // 如果是认证相关错误，清除令牌并返回登录页
    if (error && (error.toString().includes('401') || error.toString().includes('Unauthorized'))) {
        showToast('认证已过期，请重新登录', 'error');
        clearAuthData();
        resetToLoginPage();
        return;
    }
    
    showToast('连接断开，尝试重新连接...', 'error');
    
    // 尝试重新连接
    setTimeout(() => {
        if (!isConnected) {
            console.log('尝试重新连接...');
            connect();
        }
    }, CONFIG.RECONNECT_DELAY);
}

function disconnect() {
    if (stompClient !== null && isConnected) {
        stompClient.disconnect(() => {
            console.log('WebSocket 连接已断开');
        });
        isConnected = false;
    }
}

// ========================================
// 消息处理
// ========================================

function handleMessageSubmit(event) {
    event.preventDefault();
    
    const messageContent = messageInput.value.trim();
    
    // 验证消息
    if (!messageContent) {
        return;
    }
    
    if (!isConnected) {
        showToast('连接已断开，请等待重新连接', 'error');
        return;
    }
    
    if (messageContent.length > CONFIG.MAX_MESSAGE_LENGTH) {
        showToast(`消息不能超过 ${CONFIG.MAX_MESSAGE_LENGTH} 个字符`, 'error');
        return;
    }
    
    // 构造消息对象
    const chatMessage = {
        sender: username,
        content: messageContent,
        type: 'CHAT'
    };
    
    try {
        // 发送消息
        stompClient.send(CONFIG.SEND_MESSAGE_DEST, {}, JSON.stringify(chatMessage));
        
        // 清空输入框
        messageInput.value = '';
        updateCharCount();
        messageInput.focus();
    } catch (error) {
        console.error('发送消息失败:', error);
        showToast('发送失败，请重试', 'error');
    }
}

function onMessageReceived(payload) {
    try {
        const message = JSON.parse(payload.body);
        console.log('收到消息:', message);
        
        // 更新在线人数
        if (message.onlineCount !== undefined && message.onlineCount !== null) {
            updateOnlineCount(message.onlineCount);
        }
        
        // 显示消息
        displayMessage(message);
        
        // 滚动到底部
        scrollToBottom();
    } catch (error) {
        console.error('处理消息失败:', error);
    }
}

function displayMessage(message) {
    const messageElement = document.createElement('li');
    messageElement.classList.add('message-item');
    
    switch (message.type) {
        case 'JOIN':
            messageElement.classList.add('system');
            messageElement.innerHTML = `
                <div class="message-content">
                    👋 ${escapeHtml(message.content || message.sender + ' 加入了聊天室')}
                </div>
            `;
            break;
            
        case 'LEAVE':
            messageElement.classList.add('system');
            messageElement.innerHTML = `
                <div class="message-content">
                    👋 ${escapeHtml(message.content || message.sender + ' 离开了聊天室')}
                </div>
            `;
            break;
            
        case 'CHAT':
            messageElement.classList.add('chat');
            
            // 判断是否是自己发送的消息
            if (message.sender === username) {
                messageElement.classList.add('own');
            }
            
            messageElement.innerHTML = `
                <div class="message-header">
                    <span class="message-sender">${escapeHtml(message.sender)}</span>
                    <span class="message-time">${formatTime(message.timestamp)}</span>
                </div>
                <div class="message-content">
                    ${escapeHtml(message.content)}
                </div>
            `;
            break;
            
        default:
            console.warn('未知的消息类型:', message.type);
            return;
    }
    
    messageList.appendChild(messageElement);
}

// ========================================
// UI 辅助函数
// ========================================

function showConnecting(show) {
    if (show) {
        connectingElement.classList.remove('hidden');
    } else {
        connectingElement.classList.add('hidden');
    }
}

function updateOnlineCount(count) {
    userCountElement.textContent = count;
}

function handleMessageInputChange() {
    updateCharCount();
}

function updateCharCount() {
    const length = messageInput.value.length;
    charCurrentElement.textContent = length;
    
    if (length > CONFIG.MAX_MESSAGE_LENGTH * 0.9) {
        charCurrentElement.style.color = 'var(--danger-color)';
    } else {
        charCurrentElement.style.color = 'var(--text-light)';
    }
}

function scrollToBottom() {
    const messageArea = document.querySelector('.message-area');
    messageArea.scrollTop = messageArea.scrollHeight;
}

function handleLeave() {
    if (confirm('确定要离开聊天室吗？')) {
        disconnect();
        clearAuthData();
        resetToLoginPage();
        
        // 清空消息列表
        messageList.innerHTML = '';
        
        // 重置状态
        messageInput.value = '';
        updateCharCount();
        
        showToast('已离开聊天室', 'info');
    }
}

/**
 * 清除认证数据
 */
function clearAuthData() {
    authToken = null;
    username = null;
    isConnected = false;
    
    try {
        localStorage.removeItem(CONFIG.STORAGE_KEY_TOKEN);
        localStorage.removeItem(CONFIG.STORAGE_KEY_USERNAME);
    } catch (e) {
        console.warn('无法清除认证信息:', e);
    }
}

/**
 * 重置到登录页面
 */
function resetToLoginPage() {
    chatPage.classList.add('hidden');
    usernamePage.classList.remove('hidden');
    usernameInput.value = '';
}

function showToast(message, type = 'info') {
    const toast = document.querySelector('#toast');
    toast.textContent = message;
    toast.className = `toast ${type}`;
    
    // 触发重排以重新启动动画
    void toast.offsetWidth;
    
    toast.classList.add('show');
    
    setTimeout(() => {
        toast.classList.remove('show');
    }, CONFIG.TOAST_DURATION);
}

// ========================================
// 自动重连功能
// ========================================

/**
 * 尝试自动重新连接（用于页面刷新后恢复会话）
 * 使用保存的 JWT 令牌验证身份
 */
async function tryAutoReconnect() {
    try {
        const savedToken = localStorage.getItem(CONFIG.STORAGE_KEY_TOKEN);
        const savedUsername = localStorage.getItem(CONFIG.STORAGE_KEY_USERNAME);
        
        if (savedToken && savedUsername && savedUsername.trim()) {
            console.log('检测到保存的认证信息，验证令牌...');
            
            // 先调用登录接口验证令牌是否仍然有效（重新签发）
            try {
                authToken = await authenticate(savedUsername);
                username = savedUsername;
                
                // 更新保存的令牌
                localStorage.setItem(CONFIG.STORAGE_KEY_TOKEN, authToken);
                
                usernameInput.value = savedUsername;
                currentUserElement.textContent = savedUsername;
                
                // 切换到聊天页面
                usernamePage.classList.add('hidden');
                chatPage.classList.remove('hidden');
                
                // 连接 WebSocket
                connect();
                
                showToast('欢迎回来！已自动重新连接', 'success');
            } catch (authError) {
                // 令牌过期或无效，清除旧数据并留在登录页
                console.warn('保存的令牌已失效，需要重新登录:', authError.message);
                clearAuthData();
                showToast('登录已过期，请重新登录', 'info');
            }
        }
    } catch (e) {
        console.warn('自动重连失败:', e);
        clearAuthData();
    }
}

// ========================================
// 工具函数
// ========================================

function escapeHtml(text) {
    if (!text) return '';
    
    const map = {
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#039;'
    };
    
    return text.replace(/[&<>"']/g, function(m) { return map[m]; });
}

function formatTime(timestamp) {
    if (!timestamp) {
        return new Date().toLocaleTimeString('zh-CN', {
            hour: '2-digit',
            minute: '2-digit'
        });
    }
    
    try {
        const date = new Date(timestamp);
        return date.toLocaleTimeString('zh-CN', {
            hour: '2-digit',
            minute: '2-digit'
        });
    } catch (error) {
        console.error('时间格式化失败:', error);
        return '';
    }
}

// ========================================
// 页面生命周期
// ========================================

// 页面卸载时断开连接
window.addEventListener('beforeunload', function() {
    if (isConnected) {
        disconnect();
    }
});

// 处理可见性变化
document.addEventListener('visibilitychange', function() {
    if (document.hidden) {
        console.log('页面隐藏');
    } else {
        console.log('页面可见');
        // 如果页面重新可见且未连接，尝试重连
        if (username && authToken && !isConnected) {
            connect();
        }
    }
});

console.log('SPChat 客户端脚本加载完成');
