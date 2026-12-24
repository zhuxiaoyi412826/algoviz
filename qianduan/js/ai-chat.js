/**
 * AI 助手交互逻辑 (支持多会话)
 */

document.addEventListener('DOMContentLoaded', () => {
    const chatInput = document.getElementById('chatInput');
    const sendBtn = document.getElementById('sendBtn');
    const stopBtn = document.getElementById('stopBtn');
    const chatHistory = document.getElementById('chatHistory');
    const currentChatTitle = document.getElementById('currentChatTitle');
    const newChatBtn = document.getElementById('newChatBtn');
    const sessionListEl = document.getElementById('sessionList');

    // 状态管理
    let isGenerating = false;
    let abortController = null;
    
    // 多会话管理
    let sessions = []; // [{ id: string, title: string, messages: [] }]
    let currentSessionId = null;

    // 初始化 Marked
    marked.setOptions({
        highlight: function(code, lang) {
            const language = hljs.getLanguage(lang) ? lang : 'plaintext';
            return hljs.highlight(code, { language }).value;
        },
        langPrefix: 'hljs language-'
    });

    // 加载所有会话
    loadSessions();

    // 自动调整输入框高度
    chatInput.addEventListener('input', function() {
        this.style.height = '44px';
        this.style.height = (this.scrollHeight) + 'px';
        
        if (this.value.trim() === '') {
            sendBtn.disabled = true;
        } else {
            sendBtn.disabled = false;
        }
    });

    // 回车发送
    chatInput.addEventListener('keydown', function(e) {
        if (e.key === 'Enter' && !e.shiftKey) {
            e.preventDefault();
            if (!isGenerating && this.value.trim() !== '') {
                sendMessage();
            }
        }
    });

    // 发送按钮点击
    sendBtn.addEventListener('click', () => {
        if (!isGenerating && chatInput.value.trim() !== '') {
            sendMessage();
        }
    });

    // 停止生成
    stopBtn.addEventListener('click', () => {
        if (isGenerating && abortController) {
            abortController.abort();
            finishGeneration();
        }
    });

    // 新对话
    newChatBtn.addEventListener('click', () => {
        createNewSession();
    });

    function createNewSession() {
        const sessionId = Date.now().toString();
        const newSession = {
            id: sessionId,
            title: '新对话',
            messages: []
        };
        sessions.unshift(newSession);
        switchSession(sessionId);
        saveSessions();
        renderSessionList();
    }

    function switchSession(sessionId) {
        currentSessionId = sessionId;
        const session = sessions.find(s => s.id === sessionId);
        
        // 渲染聊天历史
        chatHistory.innerHTML = '';
        if (session && session.messages.length > 0) {
            currentChatTitle.textContent = session.title;
            session.messages.forEach(msg => {
                if (msg.role === 'user') {
                    addUserMessageHistory(msg.content);
                } else if (msg.role === 'assistant') {
                    addAIMessage(msg.content, false);
                }
            });
        } else {
            currentChatTitle.textContent = '新对话';
            addWelcomeMessage();
        }
        
        renderSessionList();
        scrollToBottom();
    }

    function deleteSession(sessionId, event) {
        event.stopPropagation();
        sessions = sessions.filter(s => s.id !== sessionId);
        saveSessions();
        
        if (sessions.length === 0) {
            createNewSession();
        } else if (currentSessionId === sessionId) {
            switchSession(sessions[0].id);
        } else {
            renderSessionList();
        }
    }

    function renderSessionList() {
        sessionListEl.innerHTML = '';
        sessions.forEach(session => {
            const item = document.createElement('div');
            item.className = `history-item ${session.id === currentSessionId ? 'active' : ''}`;
            item.innerHTML = `
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"></path></svg>
                <div class="history-item-text">${escapeHTML(session.title)}</div>
                <button class="history-item-delete" title="删除对话">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="6" x2="6" y2="18"></line><line x1="6" y1="6" x2="18" y2="18"></line></svg>
                </button>
            `;
            item.addEventListener('click', () => switchSession(session.id));
            item.querySelector('.history-item-delete').addEventListener('click', (e) => deleteSession(session.id, e));
            sessionListEl.appendChild(item);
        });
    }

    function saveSessions() {
        localStorage.setItem('algoviz-chat-sessions', JSON.stringify(sessions));
    }

    function loadSessions() {
        const historyStr = localStorage.getItem('algoviz-chat-sessions');
        if (historyStr) {
            try {
                sessions = JSON.parse(historyStr);
                if (sessions.length > 0) {
                    switchSession(sessions[0].id);
                    return;
                }
            } catch (e) {
                console.error("Failed to load chat history", e);
            }
        }
        createNewSession();
    }

    function getCurrentSession() {
        return sessions.find(s => s.id === currentSessionId);
    }

    function addWelcomeMessage() {
        const msgDiv = document.createElement('div');
        msgDiv.className = 'message-ai chat-message fade-in';
        msgDiv.innerHTML = `
            <div class="message-avatar">✨</div>
            <div class="message-content">
                <p>你好！我是 AlgoViz 的 AI 助手。我可以解答关于数据结构、算法、代码实现等方面的问题。</p>
                <p>请问有什么我可以帮你的吗？</p>
            </div>
        `;
        chatHistory.appendChild(msgDiv);
    }

    function sendMessage() {
        if (!window.AccessControl.requireLogin('使用 AI 助手')) return;
        const text = chatInput.value.trim();
        if (!text) return;

        const session = getCurrentSession();
        
        // 自动更新标题 (如果是第一条消息)
        if (session.messages.length === 0) {
            session.title = text.length > 15 ? text.substring(0, 15) + '...' : text;
            currentChatTitle.textContent = session.title;
            renderSessionList();
        }

        // 添加用户消息
        addUserMessage(text);
        
        // 保存到历史
        session.messages.push({ role: 'user', content: text });
        saveSessions();

        // 清空输入框
        chatInput.value = '';
        chatInput.style.height = '44px';
        sendBtn.disabled = true;

        // 触发 AI 回复
        generateAIResponse(text, session);
    }

    function addUserMessage(text) {
        const msgDiv = document.createElement('div');
        msgDiv.className = 'message-user chat-message fade-in';
        msgDiv.innerHTML = `
            <div class="message-avatar">
                ${localStorage.getItem('userAvatar') || '👤'}
            </div>
            <div class="message-content">
                <button class="copy-btn" title="复制内容" onclick="copyText(this)">复制</button>
                <div class="markdown-body">${escapeHTML(text)}</div>
            </div>
        `;
        chatHistory.appendChild(msgDiv);
        scrollToBottom();
    }

    function addAIMessage(text, isHTML = false) {
        const msgDiv = document.createElement('div');
        msgDiv.className = 'message-ai chat-message fade-in';
        
        const contentHtml = isHTML ? text : marked.parse(text);
        
        msgDiv.innerHTML = `
            <div class="message-avatar">✨</div>
            <div class="message-content">
                <button class="copy-btn" title="复制内容" onclick="copyText(this)">复制</button>
                <div class="markdown-body">${contentHtml}</div>
            </div>
        `;
        chatHistory.appendChild(msgDiv);
        addCodeCopyButtons(msgDiv);
        scrollToBottom();
        return msgDiv;
    }

    function showLoading() {
        const msgDiv = document.createElement('div');
        msgDiv.className = 'message-ai chat-message fade-in loading-msg';
        msgDiv.innerHTML = `
            <div class="message-avatar">✨</div>
            <div class="message-content">
                <div class="typing-indicator">
                    <span>AI 思考中</span>
                    <div class="typing-dot"></div>
                    <div class="typing-dot"></div>
                    <div class="typing-dot"></div>
                </div>
            </div>
        `;
        chatHistory.appendChild(msgDiv);
        scrollToBottom();
        return msgDiv;
    }

    async function generateAIResponse(userText, session) {
        isGenerating = true;
        sendBtn.style.display = 'none';
        stopBtn.classList.add('visible');

        abortController = new AbortController();
        const signal = abortController.signal;

        const loadingMsg = showLoading();

        // 埋点：每次发起对话 +1（进入 AI 页已在页面加载时上报一次）
        if (typeof window.__algovizReportVisit === 'function') {
            try { window.__algovizReportVisit('ai'); } catch (e) {}
        }

        let msgDiv = null;
        let contentDiv = null;
        let aiResponse = '';
        let pendingDelta = '';   // 尚未渲染的增量文本
        let renderTimer = null;  // 节流渲染定时器

        // 把 pendingDelta 合并到 aiResponse 并重新渲染 Markdown
        const flushRender = () => {
            renderTimer = null;
            if (pendingDelta.length > 0) {
                aiResponse += pendingDelta;
                pendingDelta = '';
            }
            if (contentDiv) {
                if (typeof marked !== 'undefined') {
                    contentDiv.innerHTML = marked.parse(aiResponse);
                } else {
                    contentDiv.innerText = aiResponse;
                }
                // 流式增量渲染：仅在用户处于底部附近时才跟随滚动
                scrollToBottomIfNearBottom();
            }
        };
        const scheduleRender = () => {
            if (!renderTimer) {
                renderTimer = setTimeout(flushRender, 50);
            }
        };

        try {
            // 调用后端流式接口
            const API_URL = `${window.location.protocol}//${window.location.hostname}/api/ai/chat/stream`;
            console.log('[AI Debug] 流式请求URL:', API_URL);

            // 准备对话历史上下文
            const messages = [
                { role: 'system', content: '你是 AlgoViz 平台的 AI 助手，专门解答数据结构、算法、代码实现相关的问题。请使用 Markdown 格式回答，并在代码块中指明编程语言。如果可能，将用户的注意力引导到网站的"算法演示"或"数据结构"页面上进行学习。' }
            ];
            const recentHistory = session.messages.slice(-10);
            messages.push(...recentHistory);

            const response = await fetch(API_URL, {
                method: 'POST',
                credentials: 'include',
                headers: {
                    'Content-Type': 'application/json',
                    'Accept': 'text/event-stream'
                },
                body: JSON.stringify({ messages }),
                signal: signal
            });

            console.log('[AI Debug] 响应状态:', response.status);
            if (!response.ok) {
                let message = `HTTP ${response.status}`;
                try {
                    const errorResult = await response.json();
                    message = errorResult.message || errorResult.error || message;
                } catch (e) {}
                throw new Error(message);
            }

            // 先移除“思考中”占位，再创建 AI 消息容器用于流式渲染
            loadingMsg.remove();
            msgDiv = document.createElement('div');
            msgDiv.className = 'message-ai chat-message fade-in';
            msgDiv.innerHTML = `
                <div class="message-avatar">✨</div>
                <div class="message-content">
                    <button class="copy-btn" title="复制内容" onclick="copyText(this)">复制</button>
                    <div class="markdown-body"></div>
                </div>
            `;
            chatHistory.appendChild(msgDiv);
            contentDiv = msgDiv.querySelector('.markdown-body');

            if (!response.body) {
                throw new Error('浏览器不支持流式响应读取');
            }

            const reader = response.body.getReader();
            const decoder = new TextDecoder('utf-8');
            let buffer = '';
            let streamDone = false;

            while (!streamDone) {
                const { done, value } = await reader.read();
                if (done) break;
                buffer += decoder.decode(value, { stream: true });

                // 按行切分 SSE：data: {...}
                let nlIndex;
                while ((nlIndex = buffer.indexOf('\n')) >= 0) {
                    let line = buffer.slice(0, nlIndex);
                    buffer = buffer.slice(nlIndex + 1);
                    line = line.replace(/\r$/, '');
                    if (line.startsWith('data:')) {
                        const data = line.slice(5).trim();
                        if (!data) continue;
                        let evt;
                        try { evt = JSON.parse(data); } catch (e) { continue; }
                        if (evt.error) {
                            throw new Error(evt.error);
                        }
                        if (evt.done) {
                            streamDone = true;
                            break;
                        }
                        if (typeof evt.d === 'string') {
                            pendingDelta += evt.d;
                            scheduleRender();
                        }
                    }
                }
            }

            // 最后一帧：立即渲染剩余增量并收尾
            if (renderTimer) { clearTimeout(renderTimer); renderTimer = null; }
            flushRender();

            if (!aiResponse) {
                aiResponse = '抱歉，未能获取到响应。';
                if (contentDiv) contentDiv.innerHTML = aiResponse;
            }

            addCodeCopyButtons(msgDiv);
            scrollToBottomIfNearBottom();
            session.messages.push({ role: 'assistant', content: aiResponse });
            saveSessions();

        } catch (error) {
            // 用户主动停止：保留已渲染的部分内容，不弹错误
            if (error.name === 'AbortError' || error.message === 'aborted') {
                console.log('[AI Debug] 用户停止生成');
                // 若首 token 到达前就停止，loading 占位还在，需清理
                if (loadingMsg && loadingMsg.parentNode) loadingMsg.remove();
                if (renderTimer) { clearTimeout(renderTimer); renderTimer = null; }
                flushRender();
                if (aiResponse && msgDiv) {
                    addCodeCopyButtons(msgDiv);
                    session.messages.push({ role: 'assistant', content: aiResponse });
                    saveSessions();
                }
            } else {
                console.error('[AI Debug] API Error:', error);
                if (loadingMsg && loadingMsg.parentNode) loadingMsg.remove();
                addAIMessage(`抱歉，请求出错：${error.message}。请检查：
1. 后端是否已在80端口启动
2. 网络连接是否正常
3. API Key是否正确配置`);
            }
        } finally {
            if (renderTimer) { clearTimeout(renderTimer); renderTimer = null; }
            finishGeneration();
        }
    }

    function finishGeneration() {
        isGenerating = false;
        sendBtn.style.display = 'flex';
        stopBtn.classList.remove('visible');
        abortController = null;
        chatInput.focus();
    }

    function scrollToBottom() {
        chatHistory.scrollTop = chatHistory.scrollHeight;
    }

    // 判断用户当前是否停留在底部附近（阈值内）
    function isNearBottom(threshold) {
        threshold = typeof threshold === 'number' ? threshold : 120;
        return chatHistory.scrollHeight - chatHistory.scrollTop - chatHistory.clientHeight < threshold;
    }

    // 仅在用户处于底部附近时才自动滚动到底部
    // 这样用户在流式输出过程中向上滚动查看历史，不会被强行拉回底部
    function scrollToBottomIfNearBottom() {
        if (isNearBottom()) {
            scrollToBottom();
        }
    }

    function addUserMessageHistory(text) {
        const msgDiv = document.createElement('div');
        msgDiv.className = 'message-user chat-message';
        msgDiv.innerHTML = `
            <div class="message-avatar">
                ${localStorage.getItem('userAvatar') || '👤'}
            </div>
            <div class="message-content">
                <button class="copy-btn" title="复制内容" onclick="copyText(this)">复制</button>
                <div class="markdown-body">${escapeHTML(text)}</div>
            </div>
        `;
        chatHistory.appendChild(msgDiv);
    }

    function addCodeCopyButtons(msgDiv) {
        const preElements = msgDiv.querySelectorAll('pre');
        preElements.forEach(pre => {
            if (pre.querySelector('.code-header')) return; 

            const langClass = pre.querySelector('code').className;
            const langMatch = langClass.match(/language-(\w+)/);
            const lang = langMatch ? langMatch[1] : 'code';

            const header = document.createElement('div');
            header.className = 'code-header';
            header.innerHTML = `
                <span>${lang}</span>
                <button class="code-copy-btn" onclick="copyCode(this)">复制</button>
            `;
            pre.insertBefore(header, pre.firstChild);
        });
    }

    function escapeHTML(str) {
        return str.replace(/[&<>'"]/g, 
            tag => ({
                '&': '&amp;',
                '<': '&lt;',
                '>': '&gt;',
                "'": '&#39;',
                '"': '&quot;'
            }[tag] || tag)
        );
    }
});

// 快捷填充 Prompt 函数
window.fillPrompt = function(el) {
    const input = document.getElementById('chatInput');
    const sendBtn = document.getElementById('sendBtn');
    
    // 移除 emoji 图标只取文字
    let text = el.innerText.trim();
    if (/^[\uD800-\uDBFF][\uDC00-\uDFFF]/.test(text) || text.length > 0 && text.charCodeAt(0) > 255) {
        text = text.substring(text.indexOf(' ') + 1).trim();
    }
    
    input.value = text;
    input.focus();
    
    // 触发 input 事件以调整高度和按钮状态
    input.dispatchEvent(new Event('input'));
};

// 全局复制函数
window.copyText = function(btn) {
    const content = btn.nextElementSibling.innerText;
    navigator.clipboard.writeText(content).then(() => {
        const originalText = btn.innerText;
        btn.innerText = '已复制';
        setTimeout(() => {
            btn.innerText = originalText;
        }, 2000);
    });
};

window.copyCode = function(btn) {
    const codeElement = btn.parentElement.nextElementSibling;
    const content = codeElement.innerText;
    navigator.clipboard.writeText(content).then(() => {
        const originalText = btn.innerText;
        btn.innerText = '成功';
        setTimeout(() => {
            btn.innerText = originalText;
        }, 2000);
    });
};
