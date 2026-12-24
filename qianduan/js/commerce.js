(function () {
    'use strict';

    function baseUrl() {
        if (typeof window.getApiBaseUrl === 'function') return window.getApiBaseUrl();
        var host = window.location.hostname || 'localhost';
        if (window.location.protocol === 'https:') return 'https://' + host + ':3000';
        return 'http://' + host + ':80';
    }

    function esc(value) {
        return String(value == null ? '' : value)
            .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    }

    function money(cents) {
        var value = Number(cents);
        return '¥' + (Number.isFinite(value) ? value / 100 : 0).toFixed(2);
    }

    function coins(value) {
        var number = Number(value);
        return String(Number.isFinite(number) ? Math.trunc(number) : 0);
    }

    function date(value) {
        if (!value) return '-';
        return String(value).replace('T', ' ').replace(/\.\d+$/, '').slice(0, 19);
    }

    function asList(value) {
        if (Array.isArray(value)) return value;
        if (!value || typeof value !== 'object') return [];
        return value.records || value.list || value.items || value.rows || [];
    }

    async function api(path, options) {
        var opts = Object.assign({}, options || {});
        opts.credentials = 'include';
        opts.headers = Object.assign({}, opts.headers || {});
        if (opts.json !== undefined) {
            opts.headers['Content-Type'] = 'application/json';
            opts.body = JSON.stringify(opts.json);
            delete opts.json;
        }
        var response = await fetch(baseUrl() + path, opts);
        var result = await response.json().catch(function () { return {}; });
        if (!response.ok || result.success === false) {
            var error = new Error(result.message || (response.status === 401 ? '请先登录后再操作' : '请求失败（' + response.status + '）'));
            error.status = response.status;
            error.needLogin = response.status === 401 || response.status === 403 && /登录/.test(error.message);
            throw error;
        }
        return result;
    }

    function requestId() {
        if (window.crypto && typeof window.crypto.randomUUID === 'function') return window.crypto.randomUUID();
        return 'web-' + Date.now() + '-' + Math.random().toString(36).slice(2) + '-' + Math.random().toString(36).slice(2);
    }

    function toast(message, type) {
        var node = document.getElementById('commerceToast');
        if (!node) {
            node = document.createElement('div');
            node.id = 'commerceToast';
            node.className = 'commerce-toast';
            document.body.appendChild(node);
        }
        node.textContent = message;
        node.dataset.type = type || 'info';
        node.classList.add('show');
        clearTimeout(node._timer);
        node._timer = setTimeout(function () { node.classList.remove('show'); }, 2800);
    }

    async function busy(button, task) {
        if (!button || button.disabled) return;
        var old = button.innerHTML;
        button.disabled = true;
        button.setAttribute('aria-busy', 'true');
        try { return await task(); }
        finally {
            if (button.isConnected) {
                button.disabled = false;
                button.innerHTML = old;
                button.removeAttribute('aria-busy');
            }
        }
    }

    function statusText(status) {
        return ({ PENDING: '待支付', PAID: '已支付', FULFILLED: '已履约', SUCCESS: '支付成功', FAILED: '支付失败', CLOSED: '已关闭', REFUNDED: '已退款', ACTIVE: '生效中', AVAILABLE: '可使用', USED: '已使用', EXPIRED: '已过期', LOCKED: '订单锁定', OPEN: '拼团中', COMPLETED: '已成团', CANCELLED: '已取消', APPLIED: '审核中', ISSUED: '已开具', REJECTED: '已驳回' })[status] || status || '-';
    }

    function itemLabel(type) {
        return ({ MEMBERSHIP: '会员套餐', PROBLEM: '会员题目', PATH: '学习题单', COIN_RECHARGE: '金币充值' })[type] || type || '商品';
    }

    function injectStyle() {
        if (document.getElementById('commerceSharedStyle')) return;
        var style = document.createElement('style');
        style.id = 'commerceSharedStyle';
        style.textContent = `
            .commerce-btn{display:inline-flex;align-items:center;justify-content:center;gap:6px;padding:9px 16px;border:1px solid var(--border,#3c3c3c);border-radius:9px;background:var(--bg-card,#252526);color:var(--text-primary,#d4d4d4);font:inherit;font-size:13px;cursor:pointer;text-decoration:none;transition:.18s ease}
            .commerce-btn:hover{border-color:var(--primary,#667eea);transform:translateY(-1px)}
            .commerce-btn.primary{border-color:transparent;color:#fff;background:linear-gradient(135deg,var(--primary,#667eea),var(--secondary,#764ba2))}
            .commerce-btn.coin{border-color:transparent;color:#fff;background:linear-gradient(135deg,#f59e0b,#f97316)}
            .commerce-btn:disabled{opacity:.55;cursor:not-allowed;transform:none}
            .commerce-lock{margin-top:14px;padding:18px;border:1px solid var(--primary,#667eea);border-radius:12px;background:linear-gradient(135deg,rgba(102,126,234,.12),rgba(118,75,162,.06));color:var(--text-primary,#d4d4d4)}
            .commerce-lock h3{margin:0 0 8px;font-size:16px}.commerce-lock p{margin:5px 0;color:var(--text-secondary,#a0a0a0);line-height:1.7}.commerce-lock-actions{display:flex;gap:8px;flex-wrap:wrap;margin-top:12px}
            .commerce-modal{position:fixed;inset:0;z-index:12000;display:flex;align-items:center;justify-content:center;padding:20px;background:rgba(5,8,20,.68);backdrop-filter:blur(4px)}
            .commerce-dialog{position:relative;width:min(520px,100%);max-height:90vh;overflow:auto;padding:22px;border:1px solid var(--border,#3c3c3c);border-radius:16px;background:var(--bg-card,#1e1e1e);color:var(--text-primary,#d4d4d4);box-shadow:0 22px 70px rgba(0,0,0,.35)}
            .commerce-dialog h3{margin:0 36px 16px 0;font-size:20px}.commerce-dialog-close{position:absolute;right:14px;top:12px;border:0;background:transparent;color:inherit;font-size:25px;cursor:pointer}
            .commerce-form-row{display:flex;flex-direction:column;gap:6px;margin:12px 0}.commerce-form-row label{font-size:13px;color:var(--text-secondary)}.commerce-input{width:100%;box-sizing:border-box;padding:9px 11px;border:1px solid var(--border,#3c3c3c);border-radius:8px;background:var(--bg,#252526);color:var(--text-primary,#d4d4d4);font:inherit}
            .commerce-quote{padding:12px;border:1px solid var(--border,#3c3c3c);border-radius:10px;line-height:1.9;font-size:13px}.commerce-quote-line{display:flex;justify-content:space-between;gap:12px}.commerce-quote-total{font-size:18px;font-weight:700;color:var(--primary,#8b9cff)}
            .commerce-dialog-actions{display:flex;gap:9px;flex-wrap:wrap;margin-top:16px}.commerce-message{min-height:20px;margin-top:10px;color:#f87171;font-size:13px;line-height:1.6}.commerce-message.success{color:#34d399}
            .commerce-qr{display:block;width:190px;height:190px;margin:14px auto;background:#fff;border-radius:8px}
            .commerce-group{margin-top:12px;padding:12px;border:1px dashed var(--primary,#667eea);border-radius:9px;font-size:13px;line-height:1.7}.commerce-progress{height:7px;margin:8px 0;border-radius:9px;background:var(--border,#3c3c3c);overflow:hidden}.commerce-progress>span{display:block;height:100%;background:linear-gradient(90deg,var(--primary,#667eea),var(--secondary,#764ba2))}
            .commerce-toast{position:fixed;left:50%;bottom:36px;z-index:13000;max-width:min(90vw,560px);padding:11px 20px;border-radius:10px;background:#1f2937;color:#fff;box-shadow:0 8px 28px rgba(0,0,0,.25);opacity:0;pointer-events:none;transform:translate(-50%,12px);transition:.2s ease}.commerce-toast.show{opacity:1;transform:translate(-50%,0)}.commerce-toast[data-type="error"]{background:#b91c1c}.commerce-toast[data-type="success"]{background:#047857}
            @media(max-width:600px){.commerce-dialog{padding:18px}.commerce-lock-actions,.commerce-dialog-actions{flex-direction:column}.commerce-btn{width:100%;box-sizing:border-box}}
        `;
        document.head.appendChild(style);
    }

    function groupHtml(group, members) {
        if (!group) return '';
        var required = Number(group.required_size != null ? group.required_size : group.requiredSize) || 0;
        var list = members || group.members || [];
        var joinedValue = group.member_count != null ? group.member_count : group.memberCount;
        var paidValue = group.paid_count != null ? group.paid_count : group.paidCount;
        var joined = joinedValue != null ? Number(joinedValue) || 0 : list.length;
        var paid = paidValue != null ? Number(paidValue) || 0 : 0;
        var percent = required ? Math.min(100, Math.round(paid * 100 / required)) : 0;
        var id = group.id || group.groupId;
        var share = window.location.origin + window.location.pathname.replace(/[^/]*$/, 'products.html') + '?groupId=' + encodeURIComponent(id || '');
        return '<div class="commerce-group"><strong>支付进度：' + paid + ' / ' + (required || '-') + ' 人已支付</strong>'
            + '<div class="commerce-progress"><span style="width:' + percent + '%"></span></div>'
            + '<div>已加入 ' + joined + ' 人　状态：' + esc(statusText(group.status)) + '　截止：' + esc(date(group.expires_at || group.expiresAt)) + '</div>'
            + (list.length ? '<div>成员：' + list.map(function (m) { return esc(m.username || m.nickname || ('用户 ' + (m.user_id || m.userId || ''))); }).join('、') + '</div>' : '')
            + '<div style="margin-top:7px;">邀请链接：<a href="' + esc(share) + '" target="_blank" rel="noopener" style="color:var(--primary,#8b9cff);word-break:break-all;">' + esc(share) + '</a></div></div>';
    }

    var activePurchase = null;

    function closePurchase() {
        if (activePurchase && activePurchase.timer) clearInterval(activePurchase.timer);
        activePurchase = null;
        var modal = document.getElementById('commercePurchaseModal');
        if (modal) modal.remove();
    }

    function openPurchase(config) {
        if (window.AccessControl && !window.AccessControl.requireLogin('购买或解锁内容')) return;
        injectStyle();
        closePurchase();
        var state = {
            config: Object.assign({}, config),
            quote: null,
            coupons: [],
            timer: null,
            order: null
        };
        activePurchase = state;
        var modal = document.createElement('div');
        modal.id = 'commercePurchaseModal';
        modal.className = 'commerce-modal';
        modal.innerHTML = '<div class="commerce-dialog" role="dialog" aria-modal="true" aria-labelledby="commercePurchaseTitle">'
            + '<button type="button" class="commerce-dialog-close" data-close aria-label="关闭">×</button>'
            + '<h3 id="commercePurchaseTitle">购买' + esc(config.title || itemLabel(config.itemType)) + '</h3>'
            + '<div class="commerce-quote" data-quote>正在获取实时报价...</div>'
            + '<div class="commerce-form-row" data-coupon-row style="display:none;"><label for="commerceCouponSelect">选择优惠券</label><select class="commerce-input" id="commerceCouponSelect"><option value="">不使用优惠券</option></select></div>'
            + '<div class="commerce-dialog-actions" data-buy-actions>'
            + '<button type="button" class="commerce-btn primary" data-cash disabled>创建微信支付订单</button>'
            + '<button type="button" class="commerce-btn coin" data-coin disabled>金币购买</button>'
            + '<a class="commerce-btn" href="products.html">查看会员套餐</a></div>'
            + '<div class="commerce-message" data-message role="status"></div><div data-payment></div></div>';
        document.body.appendChild(modal);
        modal.addEventListener('click', function (event) {
            if (event.target === modal || event.target.closest('[data-close]')) closePurchase();
        });
        var quoteNode = modal.querySelector('[data-quote]');
        var message = modal.querySelector('[data-message]');
        var cashBtn = modal.querySelector('[data-cash]');
        var coinBtn = modal.querySelector('[data-coin]');
        var couponRow = modal.querySelector('[data-coupon-row]');
        var couponSelect = modal.querySelector('#commerceCouponSelect');

        function payload() {
            var body = { itemType: state.config.itemType, itemId: String(state.config.itemId) };
            if (couponSelect.value) body.userCouponId = Number(couponSelect.value);
            if (state.config.groupPromotionId) body.groupPromotionId = Number(state.config.groupPromotionId);
            return body;
        }

        async function loadQuote() {
            cashBtn.disabled = true;
            coinBtn.disabled = true;
            quoteNode.textContent = '正在获取实时报价...';
            message.textContent = '';
            try {
                var quote = await api('/api/commerce/orders/quote', { method: 'POST', json: payload() });
                state.quote = quote;
                quoteNode.innerHTML = '<div class="commerce-quote-line"><span>' + esc(itemLabel(quote.itemType)) + '</span><strong>' + esc(quote.itemName || config.title) + '</strong></div>'
                    + '<div class="commerce-quote-line"><span>原价</span><span>' + money(quote.originalAmount) + '</span></div>'
                    + '<div class="commerce-quote-line"><span>活动优惠</span><span>-' + money(quote.promotionAmount) + '</span></div>'
                    + '<div class="commerce-quote-line"><span>优惠券</span><span>-' + money(quote.couponAmount) + '</span></div>'
                    + '<div class="commerce-quote-line commerce-quote-total"><span>应付</span><span>' + money(quote.payAmount) + '</span></div>'
                    + (quote.promotion ? '<div>已应用活动：' + esc(quote.promotion.name || quote.promotion.title || '限时优惠') + '</div>' : '')
                    + (quote.group ? '<div>拼团价 ' + money(quote.payAmount) + '，' + esc(quote.group.group_size || quote.group.groupSize || '-') + ' 人成团</div>' : '');
                cashBtn.disabled = Number(quote.payAmount) <= 0;
                cashBtn.textContent = '微信支付 ' + money(quote.payAmount);
                coinBtn.disabled = Number(quote.coinAmount) <= 0;
                coinBtn.textContent = Number(quote.coinAmount) > 0 ? coins(quote.coinAmount) + ' 金币购买' : '不支持金币购买';
            } catch (error) {
                quoteNode.textContent = '报价加载失败';
                message.textContent = error.message;
                if (error.needLogin || /登录/.test(error.message)) {
                    message.innerHTML = esc(error.message) + ' <a href="login.html" style="color:var(--primary,#8b9cff);">前往登录</a>';
                }
            }
        }

        api('/api/commerce/coupons').then(function (result) {
            if (state.config.itemType === 'COIN_RECHARGE') return;
            state.coupons = asList(result);
            var available = state.coupons.filter(function (c) { return (c.status || 'AVAILABLE') === 'AVAILABLE'; });
            if (!available.length) return;
            couponRow.style.display = 'flex';
            available.forEach(function (coupon) {
                var option = document.createElement('option');
                option.value = coupon.userCouponId || coupon.user_coupon_id || coupon.id;
                option.textContent = (coupon.name || coupon.couponName || '优惠券') + '（满 ' + money(coupon.minAmount || coupon.min_amount) + ' 可用）';
                couponSelect.appendChild(option);
            });
        }).catch(function () { /* 报价区域展示登录或加载错误 */ });

        couponSelect.addEventListener('change', loadQuote);
        cashBtn.addEventListener('click', function () {
            busy(cashBtn, async function () {
                message.textContent = '';
                try {
                    var body = payload();
                    if (state.config.groupId) body.groupId = Number(state.config.groupId);
                    var result = await api('/api/commerce/orders', { method: 'POST', json: body });
                    state.order = result.order || {};
                    showPayment(result);
                } catch (error) { message.textContent = error.message; }
            });
        });
        coinBtn.addEventListener('click', function () {
            busy(coinBtn, async function () {
                message.textContent = '';
                try {
                    var result = await api('/api/commerce/orders/coin', { method: 'POST', json: { itemType: state.config.itemType, itemId: String(state.config.itemId) } });
                    message.className = 'commerce-message success';
                    message.textContent = '购买成功，权益已生效。金币余额：' + coins(result.coins);
                    modal.querySelector('[data-buy-actions]').style.display = 'none';
                    toast('金币购买成功', 'success');
                    if (typeof config.onSuccess === 'function') config.onSuccess(result);
                } catch (error) { message.textContent = error.message; }
            });
        });

        function showPayment(result) {
            var order = result.order || {};
            var payment = modal.querySelector('[data-payment]');
            modal.querySelector('[data-buy-actions]').style.display = 'none';
            couponRow.style.display = 'none';
            payment.innerHTML = '<div style="text-align:center;margin-top:14px;"><strong>请使用微信扫码支付</strong><canvas class="commerce-qr" data-qr></canvas>'
                + (result.mockPaymentEnabled ? '<button type="button" class="commerce-btn" data-mock-pay style="margin-top:12px;">开发环境模拟支付</button>' : '')
                + '<div data-pay-status style="margin-top:10px;">订单 ' + esc(order.orderId) + '，等待支付...</div></div>'
                + '<div data-group>' + groupHtml(result.group, result.group && result.group.members) + '</div>';
            var mockButton = payment.querySelector('[data-mock-pay]');
            if (mockButton) mockButton.addEventListener('click', function () {
                busy(mockButton, async function () {
                    try {
                        await api('/api/payment/order/' + encodeURIComponent(order.orderId) + '/mock-pay', { method: 'POST' });
                        mockButton.remove();
                        payment.querySelector('[data-pay-status]').textContent = state.config.itemType === 'COIN_RECHARGE'
                            ? '模拟支付已确认，正在充值金币...' : '模拟支付已确认，正在发放权益...';
                    } catch (error) {
                        payment.querySelector('[data-pay-status]').textContent = error.message;
                    }
                });
            });
            if (window.QRCode && typeof window.QRCode.toCanvas === 'function' && result.qrCodeText) {
                window.QRCode.toCanvas(payment.querySelector('[data-qr]'), result.qrCodeText, { width: 190, margin: 1 }, function (error) {
                    if (error) payment.querySelector('[data-qr]').style.display = 'none';
                });
            } else {
                payment.querySelector('[data-qr]').style.display = 'none';
            }
            pollPayment(order.orderId, payment, modal, state, config);
        }

        loadQuote();
    }

    function pollPayment(orderId, payment, modal, state, config) {
        if (!orderId) return;
        var stopped = false;
        async function check() {
            if (stopped || activePurchase !== state) return;
            try {
                var result = await api('/api/payment/order/' + encodeURIComponent(orderId));
                if (result.success && result.status === 'SUCCESS') {
                    var commerceOrder = await api('/api/commerce/orders/' + encodeURIComponent(orderId));
                    state.order = Object.assign({}, state.order, commerceOrder);
                    var status = payment.querySelector('[data-pay-status]');
                    if (commerceOrder.status === 'FULFILLED') {
                        stopped = true;
                        clearInterval(state.timer);
                        status.textContent = config.itemType === 'COIN_RECHARGE' ? '支付成功，金币已到账。' : '支付成功，权益已发放。';
                        status.style.color = '#34d399';
                        toast(config.itemType === 'COIN_RECHARGE' ? '金币充值成功' : '支付成功，权益已生效', 'success');
                        if (typeof config.onSuccess === 'function') config.onSuccess(result);
                        return;
                    }
                    if (commerceOrder.status === 'REFUNDED' || commerceOrder.status === 'CLOSED') {
                        stopped = true;
                        clearInterval(state.timer);
                        status.textContent = commerceOrder.status === 'REFUNDED' ? '订单已退款，相关权益已收回。' : '订单已关闭。';
                        status.style.color = '#dc2626';
                        return;
                    }
                    var currentGroupId = state.order.groupId || state.order.group_id;
                    if (currentGroupId && (commerceOrder.status === 'GROUPING' || commerceOrder.status === 'PAID')) {
                        status.textContent = '你已支付成功，等待其他成员完成支付，成团后自动发放权益。';
                        status.style.color = '#f59e0b';
                    } else {
                        status.textContent = '支付成功，正在发放权益...';
                        status.style.color = '#f59e0b';
                    }
                }
            } catch (error) {
                var node = payment.querySelector('[data-pay-status]');
                if (node) node.textContent = '支付状态暂未更新，将持续重试：' + error.message;
            }
            var groupId = state.order && (state.order.groupId || state.order.group_id);
            if (groupId) {
                try {
                    var groupResult = await api('/api/public/commerce/groups/' + encodeURIComponent(groupId));
                    var groupNode = payment.querySelector('[data-group]');
                    if (groupNode) groupNode.innerHTML = groupHtml(groupResult.group, groupResult.members);
                } catch (e) { /* 保留当前拼团状态 */ }
            }
        }
        state.timer = setInterval(check, 2000);
    }

    function lockHtml(config) {
        var cash = Number(config.priceCash || config.price_cash || 0);
        var coin = Number(config.priceCoin || config.price_coin || 0);
        var isPath = config.itemType === 'PATH';
        var contentName = isPath ? '学习题单' : '会员题目';
        var loggedIn = window.AccessControl
            ? window.AccessControl.isLoggedIn()
            : localStorage.getItem('isLoggedIn') === 'true';
        if (!loggedIn) {
            return '<section class="commerce-lock" aria-label="登录后解锁">'
                + '<h3>请先登录后查看' + contentName + '</h3>'
                + '<p>登录后即可开通会员或单独解锁该内容，当前页面不会自动跳转。</p>'
                + '<div class="commerce-lock-actions">'
                + '<a class="commerce-btn primary" href="login.html">前往登录</a>'
                + '<a class="commerce-btn" href="products.html#membershipTitle">查看会员套餐</a></div></section>';
        }
        return '<section class="commerce-lock" aria-label="会员内容解锁">'
            + '<h3>此' + contentName + '需要开通会员或单独解锁</h3>'
            + '<p>当前账号尚未开通会员，充值会员后即可学习会员内容；也可以只解锁当前' + (isPath ? '题单' : '题目') + '。</p>'
            + '<p>' + (cash > 0 ? '单独解锁 ' + money(cash) : '暂未设置人民币价格') + (coin > 0 ? '，或 ' + coins(coin) + ' 金币' : '') + '</p>'
            + '<div class="commerce-lock-actions">'
            + '<a class="commerce-btn primary" href="products.html#membershipTitle">立即充值会员</a>'
            + '<button type="button" class="commerce-btn" data-commerce-unlock data-item-type="' + esc(config.itemType) + '" data-item-id="' + esc(config.itemId) + '" data-title="' + esc(config.title) + '">单独解锁</button></div></section>';
    }

    document.addEventListener('click', function (event) {
        var button = event.target.closest('[data-commerce-unlock]');
        if (!button) return;
        event.preventDefault();
        openPurchase({
            itemType: button.dataset.itemType,
            itemId: button.dataset.itemId,
            title: button.dataset.title,
            onSuccess: function () { setTimeout(function () { window.location.reload(); }, 900); }
        });
    });
    document.addEventListener('keydown', function (event) {
        if (event.key === 'Escape' && activePurchase) closePurchase();
    });
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', injectStyle);
    else injectStyle();

    window.Commerce = {
        api: api, esc: esc, money: money, coins: coins, date: date, asList: asList,
        requestId: requestId, toast: toast, busy: busy, statusText: statusText,
        itemLabel: itemLabel, groupHtml: groupHtml, openPurchase: openPurchase,
        closePurchase: closePurchase, lockHtml: lockHtml, baseUrl: baseUrl
    };
})();
