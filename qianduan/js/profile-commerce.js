(function () {
    'use strict';

    var state = { overview: null, orders: [], coupons: [], invoices: [], coinPage: 1, coinSize: 20, coinHasNext: false };
    var C = function () { return window.Commerce; };

    function pick(object) {
        if (!object) return null;
        for (var i = 1; i < arguments.length; i++) {
            if (object[arguments[i]] !== undefined && object[arguments[i]] !== null) return object[arguments[i]];
        }
        return null;
    }

    function empty(text) {
        return '<div class="profile-card" style="color:var(--text-secondary);">' + C().esc(text) + '</div>';
    }

    function errorBox(target, error) {
        var login = error.needLogin || /登录/.test(error.message);
        target.innerHTML = '<div class="profile-card" style="color:#dc2626;">' + C().esc(error.message)
            + (login ? ' <a href="login.html" style="color:var(--primary);">前往登录</a>' : '') + '</div>';
    }

    function invoiceMap() {
        var map = {};
        state.invoices.forEach(function (invoice) { map[String(invoice.orderId)] = invoice; });
        return map;
    }

    function canInvoice(order, invoices) {
        return order.status === 'FULFILLED' && order.paymentMethod === 'WECHAT'
            && Number(order.payAmount) > 0 && Number(order.refundAmount || 0) === 0
            && !invoices[String(order.orderId)];
    }

    function invoiceStatus(status) {
        return ({ PENDING: '审核中', APPLIED: '审核中', ISSUED: '已开具', REJECTED: '已驳回' })[status] || C().statusText(status);
    }

    function renderOrders() {
        var target = document.getElementById('commerceOrders');
        if (!state.orders.length) { target.innerHTML = empty('暂无商业订单记录'); return; }
        var invoices = invoiceMap();
        var rows = state.orders.map(function (order) {
            var coinOrder = order.paymentMethod === 'COIN' || Number(order.coinAmount) > 0;
            var amount = coinOrder ? C().coins(order.coinAmount) + ' 金币' : C().money(order.payAmount);
            var discount = Number(order.promotionAmount || 0) + Number(order.couponAmount || 0);
            var invoice = invoices[String(order.orderId)];
            return '<article class="profile-card" style="margin-bottom:12px;">'
                + '<div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;flex-wrap:wrap;">'
                + '<div><strong>' + C().esc(order.itemName) + '</strong><div style="font-size:.82rem;color:var(--text-secondary);margin-top:5px;">'
                + C().esc(C().itemLabel(order.itemType)) + ' · ' + C().esc(C().date(order.createdAt)) + '</div>'
                + '<div style="font-size:.78rem;color:var(--text-secondary);margin-top:4px;word-break:break-all;">订单号：' + C().esc(order.orderId) + '</div></div>'
                + '<div style="text-align:right;"><strong style="font-size:1.15rem;">' + C().esc(amount) + '</strong>'
                + '<div style="margin-top:5px;color:var(--text-secondary);">' + C().esc(C().statusText(order.status)) + '</div></div></div>'
                + '<div style="display:flex;gap:14px;align-items:center;flex-wrap:wrap;margin-top:10px;font-size:.82rem;color:var(--text-secondary);">'
                + (!coinOrder ? '<span>原价 ' + C().money(order.originalAmount) + '</span><span>优惠 ' + C().money(discount) + '</span>' : '')
                + (Number(order.refundAmount || 0) > 0 ? '<span>已退款 ' + C().money(order.refundAmount) + '</span>' : '')
                + (invoice ? '<span>发票：' + C().esc(invoiceStatus(invoice.status)) + '</span>' : '')
                + (canInvoice(order, invoices) ? '<button type="button" class="commerce-btn" data-invoice-order="' + C().esc(order.orderId) + '">申请发票</button>' : '')
                + '</div></article>';
        }).join('');
        target.innerHTML = rows;
    }

    function renderMembership() {
        var target = document.getElementById('commerceMembership');
        var overview = state.overview || {};
        var membership = overview.membership;
        if (overview.vip) {
            target.innerHTML = '<div class="profile-card" style="border-color:var(--primary);background:linear-gradient(135deg,rgba(102,126,234,.14),rgba(118,75,162,.08));">'
                + '<h3 style="color:var(--primary);">会员有效期内的学习通行证</h3>'
                + '<p>当前状态：会员已生效</p><p>到期时间：' + C().esc(C().date(pick(membership, 'endsAt', 'ends_at'))) + '</p>'
                + '<p style="color:var(--text-secondary);">会员题目、会员题单、学习看板、AI 面试复盘和去广告权益已开放。</p>'
                + '<a class="commerce-btn primary" href="products.html">续费会员</a></div>';
        } else {
            target.innerHTML = '<div class="profile-card"><h3>当前不是会员</h3><p style="color:var(--text-secondary);">开通月会员或年会员后，可直接学习会员题目与题单。</p><a class="commerce-btn primary" href="products.html">查看会员套餐</a></div>';
        }
        var records = C().asList(overview.membershipRecords);
        document.getElementById('commerceMembershipRecords').innerHTML = records.length ? records.map(function (record) {
            return '<div class="profile-card" style="margin-bottom:10px;"><strong>' + C().esc(pick(record, 'planName', 'plan_name', 'planCode', 'plan_code') || '会员套餐') + '</strong>'
                + '<div style="color:var(--text-secondary);font-size:.86rem;margin-top:6px;">' + C().esc(C().date(pick(record, 'startsAt', 'starts_at'))) + ' 至 ' + C().esc(C().date(pick(record, 'endsAt', 'ends_at')))
                + ' · ' + C().esc(C().statusText(record.status)) + '</div></div>';
        }).join('') : empty('暂无会员开通记录');
    }

    function renderEntitlements() {
        var target = document.getElementById('commerceEntitlements');
        var list = C().asList(state.overview && state.overview.entitlements);
        var active = list.filter(function (item) { return (item.status || 'ACTIVE') === 'ACTIVE'; });
        if (!active.length) { target.innerHTML = empty('暂无单独解锁的永久权益'); return; }
        target.innerHTML = active.map(function (item) {
            var type = pick(item, 'targetType', 'target_type');
            var id = pick(item, 'targetId', 'target_id');
            var href = type === 'PROBLEM' ? 'oj.html?id=' + encodeURIComponent(id) : type === 'PATH' ? 'learning.html' : 'products.html';
            return '<div class="profile-card" style="display:flex;align-items:center;justify-content:space-between;gap:12px;margin-bottom:10px;">'
                + '<div><strong>' + C().esc(type === 'PROBLEM' ? '会员题目' : type === 'PATH' ? '学习题单' : type) + ' #' + C().esc(id) + '</strong>'
                + '<div style="font-size:.82rem;color:var(--text-secondary);margin-top:4px;">解锁时间：' + C().esc(C().date(pick(item, 'unlockedAt', 'unlocked_at'))) + '</div></div>'
                + '<a class="commerce-btn" href="' + href + '">前往学习</a></div>';
        }).join('');
    }

    function renderCoupons() {
        var target = document.getElementById('commerceCoupons');
        if (!state.coupons.length) { target.innerHTML = empty('暂无优惠券，可前往商品中心领取'); return; }
        target.innerHTML = state.coupons.map(function (coupon) {
            var discount = Number(pick(coupon, 'discountAmount', 'discount_amount') || 0);
            var percent = Number(pick(coupon, 'discountPercent', 'discount_percent') || 0);
            var rule = discount > 0 ? '减 ' + C().money(discount) : percent > 0 ? (percent / 10) + ' 折' : '专属优惠';
            return '<div class="profile-card" style="display:flex;justify-content:space-between;gap:12px;align-items:center;margin-bottom:10px;">'
                + '<div><strong>' + C().esc(coupon.name || '学习优惠券') + '</strong><div style="font-size:.84rem;color:var(--text-secondary);margin-top:5px;">'
                + C().esc(rule) + ' · 满 ' + C().money(pick(coupon, 'minAmount', 'min_amount')) + ' 可用<br>有效期至 ' + C().esc(C().date(pick(coupon, 'endsAt', 'ends_at'))) + '</div></div>'
                + '<span class="commerce-btn" style="cursor:default;">' + C().esc(C().statusText(coupon.status)) + '</span></div>';
        }).join('');
    }

    function renderInvoices() {
        var target = document.getElementById('commerceInvoices');
        if (!state.invoices.length) { target.innerHTML = empty('暂无发票申请记录'); renderOrders(); return; }
        target.innerHTML = state.invoices.map(function (invoice) {
            var download = invoice.fileUrl && /^(https?:\/\/|\/(?!\/))/i.test(invoice.fileUrl)
                ? ' <a href="' + C().esc(invoice.fileUrl) + '" target="_blank" rel="noopener" style="color:var(--primary);">下载发票</a>' : '';
            return '<div class="profile-card" style="margin-bottom:10px;"><div style="display:flex;justify-content:space-between;gap:12px;flex-wrap:wrap;"><strong>' + C().esc(invoice.title) + '</strong><strong>' + C().money(invoice.amount) + '</strong></div>'
                + '<div style="font-size:.84rem;color:var(--text-secondary);margin-top:6px;">发票号：' + C().esc(invoice.invoiceNo) + '<br>订单号：' + C().esc(invoice.orderId)
                + '<br>状态：' + C().esc(invoiceStatus(invoice.status)) + ' · 申请时间：' + C().esc(C().date(invoice.appliedAt)) + download + '</div>'
                + (invoice.rejectReason ? '<div style="color:#dc2626;margin-top:6px;">驳回原因：' + C().esc(invoice.rejectReason) + '</div>' : '') + '</div>';
        }).join('');
        renderOrders();
    }

    function renderCoins(account) {
        var summary = account.summary || {};
        document.getElementById('userCoinBalance').textContent = C().coins(account.coins);
        document.getElementById('profileCoins').textContent = C().coins(account.coins);
        document.getElementById('userCoinEarned').textContent = C().coins(summary.earned) + ' 金币';
        document.getElementById('userCoinSpent').textContent = C().coins(summary.spent) + ' 金币';
        var rules = account.rules || [];
        document.getElementById('coinRechargePanel').hidden = account.coinRechargeMockEnabled !== true;
        document.getElementById('commerceCoinRules').innerHTML = rules.length ? rules.map(C().esc).join('<br>') : '金币可用于解锁内容与打赏优质题解。';
        var list = C().asList(account.transactions);
        state.coinHasNext = list.length >= state.coinSize;
        var target = document.getElementById('coinPurchaseList');
        target.innerHTML = list.length ? list.map(function (transaction) {
            var delta = Number(transaction.delta || 0);
            return '<div style="display:flex;justify-content:space-between;align-items:center;gap:12px;padding:12px;border:1px solid var(--border);border-radius:9px;">'
                + '<div><strong>' + C().esc(transaction.remark || pick(transaction, 'bizType', 'biz_type') || '金币变动') + '</strong>'
                + '<div style="font-size:.8rem;color:var(--text-secondary);margin-top:4px;">' + C().esc(C().date(pick(transaction, 'createdAt', 'created_at'))) + '</div></div>'
                + '<strong style="white-space:nowrap;color:' + (delta >= 0 ? '#059669' : '#dc2626') + ';">' + (delta >= 0 ? '+' : '') + C().coins(delta) + ' 金币</strong></div>';
        }).join('') : '<p style="color:var(--text-secondary);text-align:center;">暂无金币流水</p>';
        document.getElementById('coinLedgerPage').textContent = '第 ' + state.coinPage + ' 页';
        document.getElementById('coinLedgerPrev').disabled = state.coinPage <= 1;
        document.getElementById('coinLedgerNext').disabled = !state.coinHasNext;
    }

    async function loadOverview() {
        try {
            state.overview = await C().api('/api/commerce/overview');
            state.orders = C().asList(state.overview.orders);
            renderMembership();
            renderEntitlements();
            renderOrders();
        } catch (error) {
            ['commerceMembership', 'commerceEntitlements', 'commerceOrders'].forEach(function (id) { errorBox(document.getElementById(id), error); });
        }
    }

    async function loadCoupons() {
        try { state.coupons = C().asList(await C().api('/api/commerce/coupons')); renderCoupons(); }
        catch (error) { errorBox(document.getElementById('commerceCoupons'), error); }
    }

    async function loadInvoices() {
        try { state.invoices = C().asList(await C().api('/api/commerce/invoices')); renderInvoices(); }
        catch (error) { errorBox(document.getElementById('commerceInvoices'), error); }
    }

    async function loadCoins() {
        try { renderCoins(await C().api('/api/commerce/coins?page=' + state.coinPage + '&size=' + state.coinSize)); }
        catch (error) { errorBox(document.getElementById('coinPurchaseList'), error); }
    }

    function switchCoinTab(tab) {
        document.getElementById('coinBalancePanel').hidden = tab !== 'balance';
        document.getElementById('coinLogsPanel').hidden = tab !== 'logs';
        document.querySelectorAll('[data-coin-tab]').forEach(function (button) {
            var selected = button.dataset.coinTab === tab;
            button.classList.toggle('primary', selected);
            button.setAttribute('aria-selected', String(selected));
        });
    }

    function openCoinRecharge() {
        var input = document.getElementById('coinRechargeAmount');
        var amount = Number(input.value);
        if (!Number.isInteger(amount) || amount < 1 || amount > 100000) {
            C().toast('请输入 1～100000 之间的整数金币数量', 'error');
            input.focus();
            return;
        }
        C().openPurchase({
            itemType: 'COIN_RECHARGE',
            itemId: String(amount),
            title: amount + ' 金币',
            onSuccess: function () {
                state.coinPage = 1;
                loadCoins();
                loadOverview();
            }
        });
    }

    function openInvoiceForm(orderId) {
        var link = document.querySelector('.profile-menu-link[data-section="benefits"]');
        if (link) link.click();
        var form = document.getElementById('commerceInvoiceForm');
        form.style.display = 'block';
        document.getElementById('invoiceOrderId').value = orderId;
        document.getElementById('invoiceFormMessage').textContent = '';
        form.scrollIntoView({ behavior: 'smooth', block: 'center' });
        document.getElementById('invoiceTitle').focus();
    }

    async function submitInvoice(event) {
        event.preventDefault();
        var button = document.getElementById('invoiceSubmitBtn');
        await C().busy(button, async function () {
            var message = document.getElementById('invoiceFormMessage');
            message.textContent = '';
            try {
                await C().api('/api/commerce/invoices', { method: 'POST', json: {
                    orderId: document.getElementById('invoiceOrderId').value,
                    title: document.getElementById('invoiceTitle').value.trim(),
                    taxNo: document.getElementById('invoiceTaxNo').value.trim(),
                    type: document.getElementById('invoiceType').value,
                    email: document.getElementById('invoiceEmail').value.trim()
                } });
                C().toast('发票申请已提交', 'success');
                document.getElementById('commerceInvoiceForm').reset();
                document.getElementById('commerceInvoiceForm').style.display = 'none';
                await loadInvoices();
            } catch (error) { message.textContent = error.message; message.style.color = '#dc2626'; }
        });
    }

    function init() {
        if (new URLSearchParams(window.location.search).get('uid')) return;
        loadOverview();
        loadCoupons();
        loadInvoices();
        loadCoins();
        document.getElementById('commerceOrdersRefresh').addEventListener('click', function () { C().busy(this, loadOverview); });
        document.getElementById('commerceCoinsRefresh').addEventListener('click', function () { C().busy(this, loadCoins); });
        document.getElementById('coinRechargeBtn').addEventListener('click', openCoinRecharge);
        document.querySelectorAll('[data-coin-tab]').forEach(function (button) {
            button.addEventListener('click', function () { switchCoinTab(this.dataset.coinTab); });
        });
        document.getElementById('commerceOrders').addEventListener('click', function (event) {
            var button = event.target.closest('[data-invoice-order]');
            if (button) openInvoiceForm(button.dataset.invoiceOrder);
        });
        document.getElementById('coinLedgerPrev').addEventListener('click', function () {
            if (state.coinPage > 1) { state.coinPage--; loadCoins(); }
        });
        document.getElementById('coinLedgerNext').addEventListener('click', function () {
            if (state.coinHasNext) { state.coinPage++; loadCoins(); }
        });
        document.getElementById('commerceInvoiceForm').addEventListener('submit', submitInvoice);
        document.getElementById('invoiceCancelBtn').addEventListener('click', function () { document.getElementById('commerceInvoiceForm').style.display = 'none'; });
        document.getElementById('invoiceType').addEventListener('change', function () {
            var enterprise = this.value === 'ENTERPRISE';
            document.getElementById('invoiceTaxRow').style.display = enterprise ? 'block' : 'none';
            document.getElementById('invoiceTaxNo').required = enterprise;
        });
    }

    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init);
    else init();
})();
