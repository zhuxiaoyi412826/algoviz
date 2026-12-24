/* 学习中心：学习计划 / LeetBook 专栏 / 视频课程 / 模拟面试 / 企业真题 */
(function () {
    'use strict';

    // 页面由后端托管时使用同源地址；本地静态预览或非 80 端口时回退到后端 80 端口
    const API_BASE = (location.protocol === 'file:' || (location.port && location.port !== '80' && location.port !== '443'))
        ? 'http://localhost/api'
        : '/api';

    const state = {
        paths: [],
        courses: [],
        videos: [],
        dashboard: null,
        recordCache: {}
    };

    const levelText = { BEGINNER: '入门', INTERMEDIATE: '进阶', ADVANCED: '高阶' };
    const levelClass = { BEGINNER: 'badge-beginner', INTERMEDIATE: 'badge-intermediate', ADVANCED: 'badge-advanced' };
    const difficultyText = { easy: '简单', medium: '中等', hard: '困难', EASY: '简单', MEDIUM: '中等', HARD: '困难' };

    // ==================== 基础工具 ====================

    function currentUser() {
        try {
            const raw = localStorage.getItem('userInfo');
            if (!raw) return null;
            const user = JSON.parse(raw);
            const id = user && (user.id || user.userId);
            return id ? { id: id, name: user.nickname || user.username || '同学' } : null;
        } catch (e) {
            return null;
        }
    }

    async function api(path, options) {
        const opt = options || {};
        const headers = Object.assign({}, opt.headers || {});
        if (opt.body) headers['Content-Type'] = 'application/json';
        const user = currentUser();
        if (user) headers['X-User-Id'] = String(user.id);
        const response = await fetch(API_BASE + path, Object.assign({ credentials: 'include' }, opt, { headers: headers }));
        if (response.status === 401) {
            const error = new Error('请先登录');
            error.needLogin = true;
            throw error;
        }
        const data = await response.json().catch(function () { return {}; });
        if (!response.ok) throw new Error(data.message || ('请求失败（' + response.status + '）'));
        return data;
    }

    function escapeHtml(value) {
        return String(value == null ? '' : value)
            .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    }

    function toast(message) {
        const el = document.getElementById('toast');
        if (!el) return;
        el.textContent = message;
        el.classList.add('show');
        clearTimeout(el._timer);
        el._timer = setTimeout(function () { el.classList.remove('show'); }, 2200);
    }

    function needLogin() {
        toast('请先登录后再使用该功能');
        setTimeout(function () { location.href = 'login.html'; }, 900);
    }

    function renderMarkdown(text) {
        if (window.marked && text) return window.marked.parse(text);
        return '<p>' + escapeHtml(text || '').replace(/\n/g, '<br>') + '</p>';
    }

    function openModal(html) {
        document.getElementById('modalBody').innerHTML = html;
        document.getElementById('modalMask').classList.add('show');
    }

    function closeModal() {
        document.getElementById('modalMask').classList.remove('show');
        document.getElementById('modalBody').innerHTML = '';
    }

    // ==================== 概览 ====================

    async function loadPublicOverview() {
        try {
            const res = await api('/public/learning/overview');
            if (res.success) {
                state.paths = res.data.paths || [];
                state.courses = res.data.courses || [];
                state.videos = res.data.videos || [];
            }
        } catch (e) {
            console.warn('学习中心概览加载失败', e);
        }
        renderPaths();
        renderCourses();
        renderVideos();
    }

    async function loadDashboard() {
        try {
            const res = await api('/learning/dashboard');
            if (res.success) {
                state.dashboard = res.data || {};
                const summaries = state.dashboard.paths || [];
                const enrolled = summaries.filter(function (p) { return Number(p.joinedCount) > 0; });
                const solved = summaries.reduce(function (sum, p) { return sum + Number(p.solvedCount || 0); }, 0);
                document.getElementById('ovPaths').textContent = enrolled.length + ' 个';
                document.getElementById('ovSolved').textContent = solved + ' 题';
                const checkin = state.dashboard.checkin || {};
                const streak = checkin.currentStreak != null ? checkin.currentStreak
                    : (checkin.continuousDays != null ? checkin.continuousDays : null);
                document.getElementById('ovCheckin').textContent = streak == null ? '--' : streak + ' 天';
                const exp = state.dashboard.exp || {};
                const level = exp.level != null ? exp.level : (exp.currentLevel != null ? exp.currentLevel : null);
                document.getElementById('ovLevel').textContent = level == null ? '--' : ('Lv.' + level);
                renderPaths();
            }
        } catch (e) {
            if (e.needLogin) {
                ['ovPaths', 'ovSolved', 'ovCheckin', 'ovLevel'].forEach(function (id) {
                    document.getElementById(id).textContent = '登录后统计';
                });
            } else if (/会员|VIP/.test(e.message || '')) {
                toast((e.message || '学习看板为会员权益') + '，请前往商品中心开通会员');
                document.getElementById('ovPaths').innerHTML = '<a href="products.html" style="color:var(--primary);font-size:.85rem;">开通会员</a>';
            }
        }
    }

    // ==================== 学习计划 ====================

    function progressMap() {
        const map = {};
        const summaries = (state.dashboard && state.dashboard.paths) || [];
        summaries.forEach(function (item) { map[item.id] = item; });
        return map;
    }

    function renderPaths() {
        const grid = document.getElementById('pathGrid');
        const level = document.querySelector('#pathFilters .filter-chip.active').dataset.level;
        const list = state.paths.filter(function (p) { return !level || p.level === level; });
        if (!list.length) {
            grid.innerHTML = '<div class="empty-box"><div class="empty-title">暂无学习计划</div>'
                + '可先去个人中心用 AI 生成一份成长计划，或稍后再来看看'
                + '<div><a class="btn-sm primary" href="profile.html">前往个人中心</a></div></div>';
            return;
        }
        const summary = progressMap();
        grid.innerHTML = list.map(function (path) {
            const my = summary[path.id];
            const joined = my && Number(my.joinedCount) > 0;
            const solved = my ? Number(my.solvedCount || 0) : 0;
            const total = Number(path.problemCount || (my && my.problemCount) || 0);
            const percent = total > 0 ? Math.min(100, Math.round(solved * 100 / total)) : 0;
            return '<div class="learn-card">'
                + '<div class="learn-card-head"><h3>' + escapeHtml(path.title) + '</h3>'
                + '<span class="badge ' + (levelClass[path.level] || 'badge-muted') + '">' + (levelText[path.level] || '入门') + '</span></div>'
                + '<div class="sub">' + escapeHtml(path.subtitle || path.description || '') + '</div>'
                + '<div class="meta"><span>📝 ' + total + ' 题</span><span>🗓️ ' + Number(path.estimatedDays || 0) + ' 天</span>'
                + '<span>👥 ' + Number(path.subscriberCount || 0) + ' 人加入</span></div>'
                + (joined
                    ? '<div class="progress-line"><span>已完成 ' + solved + ' / ' + total + ' 题</span><span>' + percent + '%</span></div>'
                      + '<div class="progress-track"><div class="progress-fill" style="width:' + percent + '%"></div></div>'
                    : '<div class="progress-line"><span>加入后自动追踪每题完成情况</span></div>')
                + '<div class="learn-card-foot"><span class="tagline">' + escapeHtml(path.tags || '') + '</span>'
                + '<button class="btn-sm primary" data-path="' + path.id + '">' + (joined ? '继续学习' : '查看计划') + '</button></div>'
                + '</div>';
        }).join('');
    }

    async function openPath(id) {
        if (window.AccessControl) window.AccessControl.notify('学习板块内容');
        try {
            const res = await api('/public/learning/paths/' + id);
            if (!res.success) { toast(res.message || '学习计划加载失败'); return; }
            const data = res.data;
            const path = data.path || {};
            const locked = [data.locked, path.locked].some(function (value) {
                return value === true || value === 1 || value === '1' || value === 'true';
            });
            if (locked) {
                const unlockPanel = window.Commerce
                    ? window.Commerce.lockHtml({
                        itemType: 'PATH',
                        itemId: path.id || id,
                        title: path.title || '学习题单',
                        priceCash: path.priceCash != null ? path.priceCash : (data.priceCash != null ? data.priceCash : (path.price_cash != null ? path.price_cash : data.price_cash)),
                        priceCoin: path.priceCoin != null ? path.priceCoin : (data.priceCoin != null ? data.priceCoin : (path.price_coin != null ? path.price_coin : data.price_coin))
                    })
                    : '<div class="empty-box">此学习题单需要解锁，请前往商品中心。</div>';
                openModal('<h2>' + escapeHtml(path.title || '学习题单') + ' <span class="badge badge-muted">VIP</span></h2>'
                    + '<div class="modal-sub">' + escapeHtml(path.description || path.subtitle || '') + '</div>'
                    + '<div class="meta"><span>题目数 ' + Number(path.problemCount || data.totalCount || 0) + '</span><span>预计 ' + Number(path.estimatedDays || 0) + ' 天</span></div>'
                    + unlockPanel);
                return;
            }
            const groups = {};
            const order = [];
            (data.problems || []).forEach(function (problem) {
                const stage = problem.stage || '全部题目';
                if (!groups[stage]) { groups[stage] = []; order.push(stage); }
                groups[stage].push(problem);
            });
            let rows = '';
            order.forEach(function (stage) {
                rows += '<div class="stage-title">' + escapeHtml(stage) + '</div>';
                groups[stage].forEach(function (problem) {
                    const done = problem.status === 'AC';
                    rows += '<div class="problem-row">'
                        + '<a href="oj.html?id=' + problem.problemId + '">'
                        + '<span class="badge badge-muted">' + escapeHtml(problem.problemNo || '') + '</span> '
                        + escapeHtml(problem.title || ('题目 ' + problem.problemId)) + '</a>'
                        + '<span style="display:flex;gap:.4rem;align-items:center;">'
                        + '<span class="badge ' + (problem.difficulty === 'easy' ? 'badge-beginner' : (problem.difficulty === 'hard' ? 'badge-advanced' : 'badge-intermediate')) + '">'
                        + (difficultyText[problem.difficulty] || problem.difficulty || '') + '</span>'
                        + (done ? '<span class="badge badge-free">已完成</span>' : '<a class="btn-sm" href="oj.html?id=' + problem.problemId + '">去完成</a>')
                        + '</span></div>';
                });
            });
            const percent = data.totalCount > 0 ? Math.round(data.solvedCount * 100 / data.totalCount) : 0;
            openModal(
                '<h2>' + escapeHtml(path.title || '学习计划') + '</h2>'
                + '<div class="modal-sub">' + escapeHtml(path.description || path.subtitle || '')
                + '　已完成 ' + data.solvedCount + ' / ' + data.totalCount + ' 题（' + percent + '%）</div>'
                + '<div style="display:flex;gap:.6rem;margin-bottom:1rem;flex-wrap:wrap;">'
                + '<button class="btn-sm primary" id="startPathBtn">' + (data.enrolled ? '刷新进度' : '加入计划并开始') + '</button>'
                + '<a class="btn-sm" href="exam.html?mode=ALGORITHM">去模拟面试检验</a></div>'
                + (rows || '<div class="empty-box">该计划暂未配置题目</div>')
            );
            document.getElementById('startPathBtn').addEventListener('click', function () { startPath(id); });
        } catch (e) {
            if (e.needLogin) return;
            toast(e.message || '学习计划加载失败');
        }
    }

    async function startPath(id) {
        const btn = document.getElementById('startPathBtn');
        if (btn) btn.disabled = true;
        try {
            const res = await api('/learning/paths/' + id + '/start', { method: 'POST' });
            if (!res.success) { toast(res.message || '加入计划失败'); return; }
            toast('已加入学习计划，进度会自动追踪');
            closeModal();
            await loadDashboard();
            await openPath(id);
        } catch (e) {
            if (e.needLogin) { needLogin(); return; }
            toast(e.message || '加入计划失败');
        } finally {
            if (btn) btn.disabled = false;
        }
    }

    // ==================== LeetBook 专栏 ====================

    function renderCourses() {
        const grid = document.getElementById('courseGrid');
        if (!state.courses.length) {
            grid.innerHTML = '<div class="empty-box">暂无专栏，后台「专栏课程管理」新建后即可展示</div>';
            return;
        }
        grid.innerHTML = state.courses.map(function (course) {
            const free = Number(course.isFree) === 1;
            return '<div class="learn-card">'
                + '<div class="learn-card-head"><h3>' + escapeHtml(course.title) + '</h3>'
                + '<span class="badge ' + (free ? 'badge-free' : 'badge-paid') + '">' + (free ? '免费' : (Number(course.priceCoin) + ' 金币')) + '</span></div>'
                + '<div class="sub">' + escapeHtml(course.summary || course.subtitle || '') + '</div>'
                + '<div class="meta"><span>📖 ' + Number(course.chapterCount || 0) + ' 章</span>'
                + '<span>👥 ' + Number(course.subscriberCount || 0) + ' 人订阅</span>'
                + '<span class="badge ' + (levelClass[course.level] || 'badge-muted') + '">' + (levelText[course.level] || '入门') + '</span></div>'
                + '<div class="learn-card-foot"><span class="tagline">' + escapeHtml(course.author || 'AlgoVize') + '</span>'
                + '<button class="btn-sm primary" data-course="' + course.id + '">阅读专栏</button></div>'
                + '</div>';
        }).join('');
    }

    async function openCourse(id) {
        if (window.AccessControl) window.AccessControl.notify('学习板块内容');
        try {
            const res = await api('/public/learning/courses/' + id);
            if (!res.success) { toast(res.message || '专栏加载失败'); return; }
            const data = res.data;
            const course = data.course || {};
            const free = Number(course.isFree) === 1;
            const chapters = data.chapters || [];
            let rows = chapters.map(function (chapter) {
                const locked = chapter.locked || Number(chapter.isFree) !== 1 && !data.subscribed && !free;
                return '<div class="chapter-row' + (locked ? ' locked' : '') + '" data-chapter="' + chapter.id + '" data-locked="' + (locked ? '1' : '0') + '">'
                    + '<span>第 ' + (chapter.chapterNo || '') + ' 章 · ' + escapeHtml(chapter.title)
                    + (Number(chapter.isFree) === 1 ? ' <span class="badge badge-free">试读</span>' : '') + '</span>'
                    + '<span class="badge ' + (locked ? 'badge-muted' : 'badge-beginner') + '">' + (locked ? '🔒 订阅解锁' : '阅读') + '</span>'
                    + '</div>';
            }).join('');
            openModal(
                '<h2>' + escapeHtml(course.title) + '</h2>'
                + '<div class="modal-sub">' + escapeHtml(course.summary || course.subtitle || '') + '</div>'
                + '<div class="meta" style="display:flex;gap:1rem;color:var(--text-secondary);font-size:.8rem;margin-bottom:1rem;">'
                + '<span>' + escapeHtml(course.author || 'AlgoVize') + '</span>'
                + '<span>' + Number(course.chapterCount || chapters.length) + ' 章</span>'
                + '<span>' + Number(course.subscriberCount || 0) + ' 人订阅</span>'
                + '<span>' + (free ? '免费专栏' : Number(course.priceCoin) + ' 金币') + '</span></div>'
                + '<div style="display:flex;gap:.6rem;margin-bottom:1rem;">'
                + (data.subscribed
                    ? '<span class="badge badge-free">已订阅</span>'
                    : '<button class="btn-sm primary" id="subscribeBtn">' + (free ? '订阅专栏' : '用 ' + Number(course.priceCoin) + ' 金币订阅') + '</button>')
                + '</div>'
                + (rows || '<div class="empty-box">该专栏暂未发布章节</div>')
            );
            const subscribeBtn = document.getElementById('subscribeBtn');
            if (subscribeBtn) subscribeBtn.addEventListener('click', function () { subscribeCourse(id); });
            document.querySelectorAll('#modalBody .chapter-row').forEach(function (row) {
                row.addEventListener('click', function () {
                    if (row.dataset.locked === '1') { toast('订阅专栏后可阅读该章节'); return; }
                    openChapter(id, row.dataset.chapter);
                });
            });
        } catch (e) {
            if (e.needLogin) return;
            toast(e.message || '专栏加载失败');
        }
    }

    async function subscribeCourse(id) {
        const btn = document.getElementById('subscribeBtn');
        if (btn) btn.disabled = true;
        try {
            const res = await api('/learning/courses/' + id + '/subscribe', { method: 'POST' });
            if (!res.success) { toast(res.message || '订阅失败'); return; }
            toast('订阅成功，已解锁全部章节');
            openCourse(id);
        } catch (e) {
            if (e.needLogin) { needLogin(); return; }
            toast(e.message || '订阅失败');
        } finally {
            if (btn) btn.disabled = false;
        }
    }

    async function openChapter(courseId, chapterId) {
        if (window.AccessControl) window.AccessControl.notify('学习板块内容');
        try {
            const res = await api('/public/learning/courses/' + courseId + '/chapters/' + chapterId);
            if (!res.success) { toast(res.message || '章节加载失败'); return; }
            const chapter = res.data;
            openModal(
                '<h2>第 ' + (chapter.chapterNo || '') + ' 章 · ' + escapeHtml(chapter.title) + '</h2>'
                + '<div class="modal-sub"><button class="btn-sm" id="backCourseBtn">← 返回目录</button></div>'
                + '<div class="chapter-content">' + renderMarkdown(chapter.content || '') + '</div>'
            );
            document.getElementById('backCourseBtn').addEventListener('click', function () { openCourse(courseId); });
        } catch (e) {
            if (e.needLogin) {
                if (window.AccessControl) window.AccessControl.notify('学习板块内容');
                return;
            }
            toast(e.message || '章节加载失败');
        }
    }

    // ==================== 视频课程 ====================

    function renderVideos() {
        const grid = document.getElementById('videoGrid');
        if (!state.videos.length) {
            grid.innerHTML = '<div class="empty-box">暂无视频课程，后台「视频课程管理」新建后即可展示</div>';
            return;
        }
        grid.innerHTML = state.videos.map(function (video) {
            return '<div class="learn-card">'
                + '<div class="learn-card-head"><h3>' + escapeHtml(video.title) + '</h3>'
                + '<span class="badge badge-muted">' + Number(video.durationMinutes || 0) + ' 分钟</span></div>'
                + '<div class="sub">' + escapeHtml(video.description || '') + '</div>'
                + '<div class="meta"><span>🎬 ' + escapeHtml(video.category || '通用') + '</span>'
                + '<span>👀 ' + Number(video.viewCount || 0) + ' 次播放</span></div>'
                + '<div class="learn-card-foot"><span class="badge ' + (levelClass[video.level] || 'badge-muted') + '">'
                + (levelText[video.level] || '入门') + '</span>'
                + '<button class="btn-sm primary" data-video="' + video.id + '">播放</button></div>'
                + '</div>';
        }).join('');
    }

    async function openVideo(id) {
        if (window.AccessControl) window.AccessControl.notify('学习板块内容');
        try {
            const res = await api('/public/learning/videos/' + id);
            if (!res.success) { toast(res.message || '视频加载失败'); return; }
            const video = res.data;
            openModal(
                '<h2>' + escapeHtml(video.title) + '</h2>'
                + '<div class="modal-sub">' + escapeHtml(video.description || '') + '</div>'
                + '<video src="' + escapeHtml(video.videoUrl) + '" controls autoplay playsinline '
                + 'style="width:100%;border-radius:12px;background:#000;max-height:60vh;"></video>'
            );
        } catch (e) {
            toast(e.message || '视频加载失败');
        }
    }

    // ==================== 模拟面试 ====================

    async function startMockInterview() {
        const count = Number(document.getElementById('mockCount').value || 2);
        const duration = Number(document.getElementById('mockDuration').value || 45);
        const difficulty = document.getElementById('mockDifficulty').value;
        const body = {
            title: '模拟面试 ' + new Date().toLocaleString('zh-CN', { hour12: false }),
            description: '学习中心生成的模拟面试试卷，交卷后可生成 AI 复盘',
            timeLimitMinutes: duration,
            easyCount: difficulty === 'hard' ? 0 : Math.ceil(count / 2),
            mediumCount: difficulty === 'easy' ? 0 : (difficulty === 'hard' ? count : Math.floor(count / 2)),
            hardCount: 0
        };
        const btn = document.getElementById('startMockBtn');
        btn.disabled = true;
        try {
            const res = await api('/algorithm-exam/generate/random', { method: 'POST', body: JSON.stringify(body) });
            if (!res.success) { toast(res.message || '组卷失败'); return; }
            toast('模拟面试试卷已生成，即将进入答题…');
            setTimeout(function () { location.href = 'exam.html?mode=ALGORITHM'; }, 900);
        } catch (e) {
            if (e.needLogin) { needLogin(); return; }
            toast(e.message || '组卷失败');
        } finally {
            btn.disabled = false;
        }
    }

    async function loadMockRecords() {
        const box = document.getElementById('mockRecords');
        try {
            const res = await api('/algorithm-exam/records/mine');
            if (!res.success) { box.innerHTML = '<div class="empty-box">记录加载失败</div>'; return; }
            const list = (res.data && res.data.list) || [];
            state.recordCache = {};
            list.forEach(function (item) { state.recordCache[item.id] = item; });
            const submitted = list.filter(function (item) { return item.status === 'SUBMITTED'; }).slice(0, 5);
            if (!submitted.length) {
                box.innerHTML = '<div class="empty-box">还没有已交卷的模拟面试，先在上方生成一套试试</div>';
                return;
            }
            box.innerHTML = submitted.map(function (item) {
                const date = item.submittedAt ? String(item.submittedAt).replace('T', ' ').slice(0, 16) : '';
                return '<div class="record-item">'
                    + '<div class="rec-head"><span class="rec-title">' + escapeHtml(item.paperTitle || ('试卷 #' + item.paperId)) + '</span>'
                    + '<button class="btn-sm" data-review="' + item.id + '">✨ AI 复盘</button></div>'
                    + '<div class="rec-meta">通过 ' + Number(item.acceptedCount || 0) + ' / ' + Number(item.totalCount || 0)
                    + ' 题　得分 ' + Number(item.score || 0) + '　交卷时间 ' + escapeHtml(date) + '</div>'
                    + '</div>';
            }).join('');
        } catch (e) {
            box.innerHTML = '<div class="empty-box">' + (e.needLogin ? '登录后可查看模拟面试记录' : '记录加载失败') + '</div>';
        }
    }

    async function reviewRecord(recordId) {
        const box = document.getElementById('reviewBox');
        box.style.display = 'block';
        box.innerHTML = '正在请 AI 面试官复盘，请稍候…';
        try {
            const res = await api('/learning/mock-interview/review', {
                method: 'POST',
                body: JSON.stringify({ recordId: recordId })
            });
            if (!res.success) { box.textContent = res.message || '复盘生成失败'; return; }
            box.innerHTML = renderMarkdown((res.data && res.data.content) || '暂无复盘内容');
        } catch (e) {
            if (e.needLogin) { needLogin(); return; }
            box.textContent = e.message || '复盘生成失败';
        }
    }

    // ==================== 企业真题 ====================

    async function loadCompanies() {
        const grid = document.getElementById('companyGrid');
        try {
            const res = await api('/problems/companies');
            const companies = (res && res.companies) || [];
            if (!companies.length) {
                grid.innerHTML = '<div class="empty-box">题库暂未配置企业标签，可在 OJ 题目管理中维护</div>';
                return;
            }
            grid.innerHTML = companies.slice(0, 12).map(function (company) {
                return '<a class="company-card" href="oj-list.html?company=' + encodeURIComponent(company.name) + '">'
                    + '<strong>' + escapeHtml(company.name) + '</strong>'
                    + '<span>' + Number(company.count || 0) + ' 道真题</span></a>';
            }).join('');
        } catch (e) {
            grid.innerHTML = '<div class="empty-box">企业真题加载失败，请稍后重试</div>';
        }
    }

    // ==================== 事件绑定 ====================

    function bindEvents() {
        document.getElementById('modalClose').addEventListener('click', closeModal);
        document.getElementById('modalMask').addEventListener('click', function (e) {
            if (e.target === document.getElementById('modalMask')) closeModal();
        });
        document.addEventListener('keydown', function (e) {
            if (e.key === 'Escape') closeModal();
        });

        document.getElementById('pathFilters').addEventListener('click', function (e) {
            const chip = e.target.closest('.filter-chip');
            if (!chip) return;
            document.querySelectorAll('#pathFilters .filter-chip').forEach(function (item) {
                item.classList.toggle('active', item === chip);
            });
            renderPaths();
        });

        document.getElementById('pathGrid').addEventListener('click', function (e) {
            const btn = e.target.closest('[data-path]');
            if (btn) openPath(btn.dataset.path);
        });

        document.getElementById('courseGrid').addEventListener('click', function (e) {
            const btn = e.target.closest('[data-course]');
            if (btn) openCourse(btn.dataset.course);
        });

        document.getElementById('videoGrid').addEventListener('click', function (e) {
            const btn = e.target.closest('[data-video]');
            if (btn) openVideo(btn.dataset.video);
        });

        document.getElementById('startMockBtn').addEventListener('click', startMockInterview);
        document.getElementById('refreshRecordsBtn').addEventListener('click', loadMockRecords);
        document.getElementById('mockRecords').addEventListener('click', function (e) {
            const btn = e.target.closest('[data-review]');
            if (btn) reviewRecord(btn.dataset.review);
        });

        const nav = document.getElementById('learningNav');
        const links = nav.querySelectorAll('a');
        window.addEventListener('scroll', function () {
            let activeId = links[0].getAttribute('href');
            links.forEach(function (link) {
                const section = document.querySelector(link.getAttribute('href'));
                if (section && section.getBoundingClientRect().top <= 200) activeId = link.getAttribute('href');
            });
            links.forEach(function (link) {
                link.classList.toggle('active', link.getAttribute('href') === activeId);
            });
        });
    }

    document.addEventListener('DOMContentLoaded', function () {
        bindEvents();
        loadPublicOverview();
        loadDashboard();
        loadMockRecords();
        loadCompanies();
    });
})();
