/**
 * SPChat 前端 JavaScript
 * 处理 JWT 认证、WebSocket 连接、消息发送和接收
 * 
 * 安全改进：
 * 1. 用户需先登录获取 JWT Token 才能建立 WebSocket 连接
 * 2. WebSocket 握手和 STOMP 连接时均需携带 Token
 * 3. 服务端强制使用认证的用户名，防止身份伪造
 */

'use strict';

// ========================================
// 全局变量
// ========================================

let stompClient = null;
let username = null;
let authToken = null;  // JWT Token
let isConnected = false;

// DOM 元素
const usernamePage = document.querySelector('#username-page');
const chatPage = document.querySelector('#chat-page');
const usernameForm = document.querySelector('#username-form');
const messageForm = document.querySelector('#message-form');
const usernameInput = document.querySelector('#username-input');
const passwordInput = document.querySelector('#password-input');
const messageInput = document.querySelector('#message-input');
const messageList = document.querySelector('#message-list');
const connectingElement = document.querySelector('#connecting');
const currentUserElement = document.querySelector('#current-user');
const userCountElement = document.querySelector('#user-count');
const leaveBtnElement = document.querySelector('#leave-btn');
const charCurrentElement = document.querySelector('#char-current');

// 配置
const CONFIG = {
    LOGIN_API: '/api/auth/login',
    WS_ENDPOINT: '/ws',
    MESSAGE_TOPIC: '/topic/public',
    SEND_MESSAGE_DEST: '/app/chat.sendMessage',
    ADD_USER_DEST: '/app/chat.addUser',
    MAX_MESSAGE_LENGTH: 1000,
    MAX_USERNAME_LENGTH: 50,
    MIN_PASSWORD_LENGTH: 6,
    RECONNECT_DELAY: 3000,
    TOAST_DURATION: 3000,
    STORAGE_KEY: 'spchat_username',
    TOKEN_STORAGE_KEY: 'spchat_token'  // Token 存储键名
};

// ========================================
// 初始化
// ========================================

document.addEventListener('DOMContentLoaded', function() {
    usernameForm.addEventListener('submit', handleLoginSubmit);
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
    
    // 尝试自动恢复上次的会话（使用保存的 Token）
    tryAutoReconnect();
    
    console.log('SPChat 客户端初始化完成');
});

// ========================================
// JWT 认证相关
// ========================================

/**
 * 处理登录表单提交
 * 先调用登录 API 获取 JWT Token，再建立 WebSocket 连接
 */
function handleLoginSubmit(event) {
    event.preventDefault();
    
    const inputUsername = usernameInput.value.trim();
    const inputPassword = passwordInput.value.trim();
    
    // 验证用户名
    if (!inputUsername) {
        showToast('请输入用户名', 'error');
        return;
    }
    
    if (inputUsername.length > CONFIG.MAX_USERNAME_LENGTH) {
        showToast(`用户名不能超过 ${CONFIG.MAX_USERNAME_LENGTH} 个字符`, 'error');
        return;
    }
    
    // 验证密码
    if (!inputPassword) {
        showToast('请输入密码', 'error');
        return;
    }
    
    if (inputPassword.length < CONFIG.MIN_PASSWORD_LENGTH) {
        showToast(`密码长度不能少于 ${CONFIG.MIN_PASSWORD_LENGTH} 个字符`, 'error');
        return;
    }
    
    // 调用登录 API 获取 Token
    login(inputUsername, inputPassword);
}

/**
 * 调用登录 API 获取 JWT Token
 * @param {string} username 用户名
 * @param {string} password 密码
 */
function login(username, password) {
    console.log('正在登录获取 Token...');
    showConnecting(true);
    
    fetch(CONFIG.LOGIN_API, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json'
        },
        body: JSON.stringify({
            username: username,
            password: password
        })
    })
    .then(response => response.json())
    .then(data => {
        if (data.success && data.token) {
            // 登录成功，保存 Token 和用户名
            authToken = data.token;
            window.username = data.username || username;
            
            // 保存到 localStorage（用于刷新后自动重连）
            saveAuthInfo(window.username, authToken);
            
            console.log('登录成功，获取到 Token');
            
            // 更新 UI
            currentUserElement.textContent = window.username;
            usernamePage.classList.add('hidden');
            chatPage.classList.remove('hidden');
            
            // 建立 WebSocket 连接
            connect();
        } else {
            showToast(data.error || '登录失败，请重试', 'error');
            showConnecting(false);
        }
    })
    .catch(error => {
        console.error('登录请求失败:', error);
        showToast('登录失败，请检查网络连接', 'error');
        showConnecting(false);
    });
}

/**
 * 保存认证信息到 localStorage
 */
function saveAuthInfo(username, token) {
    try {
        localStorage.setItem(CONFIG.STORAGE_KEY, username);
        localStorage.setItem(TOKEN_STORAGE_KEY, token);
    } catch (e) {
        console.warn('无法保存认证信息到 localStorage:', e);
    }
}

/**
 * 从 localStorage 清除认证信息
 */
function clearAuthInfo() {
    try {
        localStorage.removeItem(CONFIG.STORAGE_KEY);
        localStorage.removeItem(TOKEN_STORAGE_KEY);
    } catch (e) {
        console.warn('无法清除认证信息:', e);
    }
}

/**
 * 从 localStorage 加载认证信息
 */
function loadAuthInfo() {
    try {
        const savedUsername = localStorage.getItem(CONFIG.STORAGE_KEY);
        const savedToken = localStorage.getItem(TOKEN_STORAGE_KEY);
        
        if (savedUsername && savedToken) {
            return {
                username: savedUsername,
                token: savedToken
            };
        }
    } catch (e) {
        console.warn('无法加载认证信息:', e);
    }
    return null;
}

// ========================================
// WebSocket 连接
// ========================================

/**
 * 建立 WebSocket 连接
 * 连接时携带 JWT Token 进行身份认证
 */
function connect() {
    if (isConnected) {
        console.warn('WebSocket 已连接');
        return;
    }
    
    if (!authToken) {
        console.error('未获取到认证 Token，无法建立连接');
        showToast('未登录，请重新登录', 'error');
        handleLeave();
        return;
    }
    
    console.log('正在连接到 WebSocket 服务器...');
    showConnecting(true);
    
    try {
        // 在 WebSocket URL 中添加 Token 参数（用于握手拦截器验证）
        // 这是 SockJS 传递认证信息的标准方式之一
        const wsUrl = `${CONFIG.WS_ENDPOINT}?token=${encodeURIComponent(authToken)}`;
        
        const socket = new SockJS(wsUrl);
        stompClient = Stomp.over(socket);
        
        // 禁用调试日志（生产环境）
        stompClient.debug = function(str) {
            console.log('[STOMP] ' + str);
        };
        
        // STOMP 连接头，包含 Token
        const connectHeaders = {
            'Authorization': `Bearer ${authToken}`,
            'token': authToken
        };
        
        stompClient.connect(
            connectHeaders,
            onConnected,
            onError
        );
    } catch (error) {
        console.error('WebSocket 连接失败:', error);
        showToast('连接失败，请刷新页面重试', 'error');
        onError(error);
    }
}

/**
 * WebSocket 连接成功回调
 */
function onConnected() {
    console.log('WebSocket 连接成功');
    isConnected = true;
    showConnecting(false);
    
    // 订阅公共消息主题
    stompClient.subscribe(CONFIG.MESSAGE_TOPIC, onMessageReceived);
    
    // 发送加入消息
    // 注意：用户名由服务端从 Token 中提取，客户端发送的用户名会被忽略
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

/**
 * WebSocket 连接错误回调
 */
function onError(error) {
    console.error('WebSocket 错误:', error);
    isConnected = false;
    showConnecting(false);
    
    messageInput.disabled = true;
    messageForm.querySelector('.btn-send').disabled = true;
    
    // 检查是否是认证错误
    const errorStr = String(error);
    if (errorStr.includes('Unauthorized') || 
        errorStr.includes('认证') || 
        errorStr.includes('Token') ||
        errorStr.includes('token')) {
        showToast('认证失效，请重新登录', 'error');
        // Token 失效，清除保存的信息并返回登录页
        setTimeout(() => {
            handleLeave();
        }, 1500);
        return;
    }
    
    showToast('连接断开，尝试重新连接...', 'error');
    
    // 尝试重新连接
    setTimeout(() => {
        if (!isConnected && authToken) {
            console.log('尝试重新连接...');
            connect();
        }
    }, CONFIG.RECONNECT_DELAY);
}

/**
 * 断开 WebSocket 连接
 */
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

/**
 * 处理消息发送
 */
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
    // 注意：sender 由服务端强制使用认证的用户名，客户端发送的 sender 会被忽略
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

/**
 * 处理接收到的消息
 */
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

/**
 * 显示消息
 */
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

/**
 * 处理离开聊天室
 */
function handleLeave() {
    if (chatPage.classList.contains('hidden') || confirm('确定要离开聊天室吗？')) {
        disconnect();
        chatPage.classList.add('hidden');
        usernamePage.classList.remove('hidden');
        
        // 清空消息列表
        messageList.innerHTML = '';
        
        // 清除保存的认证信息
        clearAuthInfo();
        
        // 重置状态
        username = null;
        authToken = null;
        isConnected = false;
        messageInput.value = '';
        usernameInput.value = '';
        passwordInput.value = '';
        updateCharCount();
        
        showToast('已离开聊天室', 'info');
    }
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
 * 使用保存的 Token 自动恢复连接
 */
function tryAutoReconnect() {
    const authInfo = loadAuthInfo();
    
    if (authInfo && authInfo.username && authInfo.token) {
        console.log('检测到保存的认证信息，尝试自动恢复...');
        
        // 恢复认证信息
        username = authInfo.username;
        authToken = authInfo.token;
        usernameInput.value = authInfo.username;
        currentUserElement.textContent = authInfo.username;
        
        // 切换到聊天页面
        usernamePage.classList.add('hidden');
        chatPage.classList.remove('hidden');
        
        // 连接 WebSocket
        connect();
        
        showToast('欢迎回来！已自动恢复连接', 'success');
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
        if (authToken && !isConnected) {
            connect();
        }
    }
});

console.log('SPChat 客户端脚本加载完成');
