(function () {
    'use strict';

    var state = { plans: [], currentGroup: null, membership: null, vip: false };

    function planName(id) {
        var plan = state.plans.find(function (item) { return String(item.id) === String(id); });
        return plan ? plan.name : '会员套餐';
    }

    function buyPlan(id) {
        var plan = state.plans.find(function (item) { return String(item.id) === String(id); });
        if (!plan) return;
        window.Commerce.openPurchase({
            itemType: 'MEMBERSHIP',
            itemId: String(plan.id),
            title: plan.name,
            priceCash: plan.priceCash,
            priceCoin: plan.priceCoin,
            onSuccess: function () { loadMembershipStatus(); }
        });
    }

    function renderPlans() {
        var container = document.getElementById('membershipPlans');
        var select = document.getElementById('groupPlanSelect');
        if (!state.plans.length) {
            container.innerHTML = '<div class="commerce-panel" style="grid-column:1/-1;">暂无可购买的会员套餐，请稍后再来。</div>';
            select.innerHTML = '<option value="">暂无套餐</option>';
            return;
        }
        var actionLabel = state.vip ? '续费会员' : '查看优惠并购买';
        container.innerHTML = state.plans.map(function (plan) {
            var days = Number(plan.durationDays);
            var period = days === 365 ? '年会员 · 365 天' : days === 30 ? '月会员 · 30 天' : days + ' 天会员';
            return '<article class="membership-card' + (days === 365 ? ' recommended' : '') + '">'
                + '<div class="membership-duration">' + window.Commerce.esc(period) + (days === 365 ? ' · 推荐' : '') + '</div>'
                + '<h3>' + window.Commerce.esc(plan.name) + '</h3>'
                + '<div class="membership-price">' + window.Commerce.money(plan.priceCash) + '</div>'
                + '<div class="membership-coin">或 ' + window.Commerce.coins(plan.priceCoin) + ' 金币</div>'
                + '<p style="min-height:44px;color:var(--text-secondary);line-height:1.65;">' + window.Commerce.esc(plan.description || '会员期内畅学会员内容并使用专属学习工具。') + '</p>'
                + '<div class="membership-actions"><button type="button" class="commerce-btn primary" data-buy-plan="' + window.Commerce.esc(plan.id) + '">' + actionLabel + '</button></div></article>';
        }).join('');
        select.innerHTML = state.plans.map(function (plan) {
            return '<option value="' + window.Commerce.esc(plan.id) + '">' + window.Commerce.esc(plan.name) + '（' + window.Commerce.esc(plan.durationDays) + ' 天）</option>';
        }).join('');
    }

    function renderMembershipStatus() {
        var target = document.getElementById('membershipStatus');
        if (!state.vip || !state.membership) {
            target.hidden = true;
            target.innerHTML = '';
            return;
        }
        var membership = state.membership;
        var endsAt = membership.endsAt || membership.ends_at;
        target.innerHTML = '<h2 style="color:var(--primary);margin-bottom:.5rem;">会员已生效</h2>'
            + '<div style="font-size:1.1rem;font-weight:700;">到期时间：' + window.Commerce.esc(window.Commerce.date(endsAt)) + '</div>'
            + '<p style="margin:.55rem 0 0;color:var(--text-secondary);">续费将在当前有效期结束后继续累加。</p>';
        target.hidden = false;
    }

    async function loadMembershipStatus() {
        try {
            var overview = await window.Commerce.api('/api/commerce/overview');
            state.vip = overview.vip === true;
            state.membership = overview.membership || null;
        } catch (error) {
            state.vip = false;
            state.membership = null;
        }
        renderMembershipStatus();
        if (state.plans.length) renderPlans();
    }

    async function loadPlans() {
        try {
            state.plans = window.Commerce.asList(await window.Commerce.api('/api/public/commerce/plans'));
            renderPlans();
        } catch (error) {
            document.getElementById('membershipPlans').innerHTML = '<div class="commerce-panel" style="grid-column:1/-1;color:#dc2626;">会员套餐加载失败：' + window.Commerce.esc(error.message) + ' <button type="button" class="commerce-btn" id="retryPlans">重试</button></div>';
            document.getElementById('retryPlans').addEventListener('click', loadPlans);
        }
    }

    async function claimCoupon(code, button) {
        if (!code) { window.Commerce.toast('请输入优惠券兑换码', 'error'); return; }
        await window.Commerce.busy(button, async function () {
            try {
                await window.Commerce.api('/api/commerce/coupons/claim', { method: 'POST', json: { code: code } });
                window.Commerce.toast('优惠券领取成功，可在下单时选择', 'success');
                var input = document.getElementById('couponClaimCode');
                if (input) input.value = '';
            } catch (error) {
                window.Commerce.toast(error.message, 'error');
            }
        });
    }

    async function loadCoupons() {
        var container = document.getElementById('availableCoupons');
        try {
            var coupons = window.Commerce.asList(await window.Commerce.api('/api/public/commerce/coupons'));
            if (!coupons.length) {
                container.innerHTML = '<span style="color:var(--text-secondary);">暂无可领取优惠券</span>';
                return;
            }
            container.innerHTML = coupons.map(function (coupon) {
                var code = coupon.code || coupon.couponCode || '';
                var discount = Number(coupon.discountAmount || coupon.discount_amount || 0);
                var percent = Number(coupon.discountPercent || coupon.discount_percent || 0);
                var rule = discount > 0 ? '减 ' + window.Commerce.money(discount) : percent > 0 ? (percent / 10) + ' 折' : '专属优惠';
                return '<div class="available-coupon"><div><strong>' + window.Commerce.esc(coupon.name || coupon.title || '学习优惠券') + '</strong>'
                    + '<div style="font-size:.8rem;color:var(--text-secondary);margin-top:4px;">' + window.Commerce.esc(rule) + ' · 满 ' + window.Commerce.money(coupon.minAmount || coupon.min_amount) + ' 可用</div></div>'
                    + '<button type="button" class="commerce-btn" data-claim-code="' + window.Commerce.esc(code) + '">领取</button></div>';
            }).join('');
        } catch (error) {
            container.innerHTML = '<span style="color:#dc2626;">优惠券加载失败：' + window.Commerce.esc(error.message) + '</span>';
        }
    }

    function openGroupPurchase() {
        var planId = document.getElementById('groupPlanSelect').value;
        var promotionId = document.getElementById('groupPromotionId').value.trim();
        var groupId = document.getElementById('joinGroupId').value.trim();
        if (state.currentGroup) {
            planId = state.currentGroup.item_id || state.currentGroup.itemId || planId;
            promotionId = state.currentGroup.promotion_id || state.currentGroup.promotionId || promotionId;
            groupId = state.currentGroup.id || groupId;
        }
        if (!planId || !/^\d+$/.test(promotionId) || Number(promotionId) < 1) {
            window.Commerce.toast('请选择套餐并填写有效的拼团活动 ID', 'error');
            return;
        }
        if (groupId && (!/^\d+$/.test(groupId) || Number(groupId) < 1)) {
            window.Commerce.toast('团 ID 必须为正整数', 'error');
            return;
        }
        window.Commerce.openPurchase({
            itemType: (state.currentGroup && (state.currentGroup.item_type || state.currentGroup.itemType)) || 'MEMBERSHIP',
            itemId: String(planId),
            title: planName(planId),
            groupPromotionId: promotionId,
            groupId: groupId || null,
            onSuccess: function () { loadMembershipStatus(); }
        });
    }

    async function loadSharedGroup(id) {
        var container = document.getElementById('publicGroupDetail');
        container.innerHTML = '<p>正在读取分享拼团...</p>';
        try {
            var result = await window.Commerce.api('/api/public/commerce/groups/' + encodeURIComponent(id));
            var group = result.group;
            if (!group) throw new Error('拼团不存在或已结束');
            state.currentGroup = group;
            container.innerHTML = window.Commerce.groupHtml(group, result.members)
                + '<button type="button" class="commerce-btn primary" id="joinSharedGroupBtn" style="margin-top:10px;">按拼团价参团</button>';
            var type = group.item_type || group.itemType;
            if (type === 'MEMBERSHIP') document.getElementById('groupPlanSelect').value = String(group.item_id || group.itemId);
            document.getElementById('groupPromotionId').value = group.promotion_id || group.promotionId || '';
            document.getElementById('joinGroupId').value = group.id || id;
            document.getElementById('joinSharedGroupBtn').addEventListener('click', openGroupPurchase);
            document.getElementById('groupTitle').scrollIntoView({ behavior: 'smooth', block: 'start' });
        } catch (error) {
            container.innerHTML = '<p style="color:#dc2626;">' + window.Commerce.esc(error.message) + '</p>';
        }
    }

    function init() {
        loadPlans();
        loadMembershipStatus();
        loadCoupons();
        document.getElementById('membershipPlans').addEventListener('click', function (event) {
            var button = event.target.closest('[data-buy-plan]');
            if (button) buyPlan(button.dataset.buyPlan);
        });
        document.getElementById('availableCoupons').addEventListener('click', function (event) {
            var button = event.target.closest('[data-claim-code]');
            if (button) claimCoupon(button.dataset.claimCode, button);
        });
        document.getElementById('couponClaimBtn').addEventListener('click', function () {
            claimCoupon(document.getElementById('couponClaimCode').value.trim(), this);
        });
        document.getElementById('groupQuoteBtn').addEventListener('click', openGroupPurchase);
        var sharedGroupId = new URLSearchParams(window.location.search).get('groupId');
        if (sharedGroupId && /^\d+$/.test(sharedGroupId)) loadSharedGroup(sharedGroupId);
    }

    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init);
    else init();
})();
