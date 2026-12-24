(function () {
    'use strict';

    var redirecting = false;
    var lastNoticeKey = '';
    var lastNoticeTime = 0;
    var scriptSrc = document.currentScript && document.currentScript.src;

    function isLoggedIn() {
        return localStorage.getItem('isLoggedIn') === 'true';
    }

    function loginUrl() {
        if (scriptSrc) return new URL('../pages/login.html', scriptSrc).href;
        var path = window.location.pathname.replace(/\\/g, '/');
        if (path.indexOf('/pages/') >= 0) return 'login.html';
        return 'pages/login.html';
    }

    function showToast(message, showLoginLink) {
        if (!document.getElementById('accessControlToastStyle')) {
            var style = document.createElement('style');
            style.id = 'accessControlToastStyle';
            style.textContent = ''
                + '.access-control-toast{position:fixed;top:88px;left:50%;transform:translateX(-50%) translateY(-8px);z-index:100020;max-width:min(92vw,620px);padding:12px 18px;border:1px solid var(--border,#475569);border-radius:10px;background:var(--bg-card,#1e293b);color:var(--text-primary,#f8fafc);box-shadow:0 12px 32px rgba(0,0,0,.22);font-size:14px;line-height:1.6;text-align:center;opacity:0;pointer-events:none;transition:opacity .2s ease,transform .2s ease;}'
                + '.access-control-toast.show{opacity:1;transform:translateX(-50%) translateY(0);pointer-events:auto;}'
                + '.access-control-toast a{display:inline-block;margin-left:10px;color:var(--primary,#818cf8);font-weight:600;text-decoration:underline;white-space:nowrap;}';
            document.head.appendChild(style);
        }
        var node = document.getElementById('accessControlToast');
        if (!node) {
            node = document.createElement('div');
            node.id = 'accessControlToast';
            node.className = 'access-control-toast';
            node.setAttribute('role', 'status');
            node.setAttribute('aria-live', 'polite');
            document.body.appendChild(node);
        }
        node.innerHTML = '';
        var text = document.createElement('span');
        text.textContent = message;
        node.appendChild(text);
        if (showLoginLink) {
            var link = document.createElement('a');
            link.href = loginUrl();
            link.textContent = '去登录';
            node.appendChild(link);
        }
        clearTimeout(node._timer);
        requestAnimationFrame(function () { node.classList.add('show'); });
        node._timer = setTimeout(function () { node.classList.remove('show'); }, 4200);
    }

    function notify(contentName) {
        if (isLoggedIn()) return;
        var key = String(contentName || '内容');
        var now = Date.now();
        if (lastNoticeKey === key && now - lastNoticeTime < 1500) return;
        lastNoticeKey = key;
        lastNoticeTime = now;
        showToast('请先登录，当前仍可继续浏览' + key + '。', true);
    }

    function requireLogin(action) {
        if (isLoggedIn()) return true;
        if (!redirecting) {
            redirecting = true;
            showToast('请先登录后再' + (action || '使用该功能') + '，正在前往登录页…', false);
            setTimeout(function () { window.location.href = loginUrl(); }, 800);
        }
        return false;
    }

    window.AccessControl = {
        isLoggedIn: isLoggedIn,
        loginUrl: loginUrl,
        notify: notify,
        requireLogin: requireLogin
    };

    var currentScript = document.currentScript;
    var loginHint = currentScript ? currentScript.getAttribute('data-login-hint') : '';
    if (loginHint) {
        if (document.readyState === 'loading') {
            document.addEventListener('DOMContentLoaded', function () { notify(loginHint); });
        } else {
            notify(loginHint);
        }
    }
})();
