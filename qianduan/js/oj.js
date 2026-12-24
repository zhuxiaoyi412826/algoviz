/**
 * Online Judge - 前端逻辑
 */

// API基础地址
const API_BASE = 'http://localhost:80/api';

// 从localStorage获取当前登录用户信息
function getCurrentUser() {
    try {
        const raw = localStorage.getItem('userInfo');
        if (raw) {
            const u = JSON.parse(raw);
            return {
                id: u.id || u.userId || 1,
                username: u.username || u.nickname || '前端用户'
            };
        }
    } catch (e) {}
    return { id: 1, username: '前端用户' };
}

// 语言配置映射
const LANGUAGE_CONFIG = {
    java: { label: 'Java', mode: 'text/x-java', ext: 'java' },
    c: { label: 'C', mode: 'text/x-csrc', ext: 'c' },
    python: { label: 'Python', mode: 'text/x-python', ext: 'py' },
    go: { label: 'Go', mode: 'text/x-go', ext: 'go' }
};

// 空模板（编辑器默认显示）
const EMPTY_TEMPLATES = {
    java: 'public class Main {\n    public static void main(String[] args) {\n        // 在此处编写你的代码\n        int a = 12;\n        int b = 28;\n        int sum = a + b;\n        System.out.println(sum);\n    }\n}',
    c: '#include <stdio.h>\n\nint main() {\n    // 在此处编写你的代码\n    return 0;\n}',
    python: 'def main():\n    # 在此处编写你的代码\n    pass\n\nif __name__ == "__main__":\n    main()',
    go: 'package main\n\nimport "fmt"\n\nfunc main() {\n    // 在此处编写你的代码\n    fmt.Println("Hello")\n}'
};

// 离线题目数据
const OFFLINE_PROBLEMS = [
    {
        id: 1001, title: '两数之和', difficulty: 'easy', tags: ['数组', '哈希表'],
        description: '<p>给定一个整数数组 <code>nums</code> 和一个整数目标值 <code>target</code>，请你在该数组中找出和为目标值 <code>target</code> 的那两个整数，并返回它们的数组下标。</p><p>你可以假设每种输入只会对应一个答案，并且你不能使用两次相同的元素。</p>',
        inputFormat: 'nums = [2,7,11,15], target = 9',
        outputFormat: '[0,1]',
        sampleInput: 'nums = [2,7,11,15], target = 9',
        sampleOutput: '[0,1]',
        templateCode: {
            java: 'class Solution {\n    public int[] twoSum(int[] nums, int target) {\n        // 在此处编写你的代码\n        \n    }\n}',
            c: '#include <stdlib.h>\nint* twoSum(int* nums, int numsSize, int target, int* returnSize) {\n    // 在此处编写你的代码\n    \n}',
            python: 'class Solution:\n    def twoSum(self, nums: list[int], target: int) -> list[int]:\n        # 在此处编写你的代码\n        pass',
            go: 'func twoSum(nums []int, target int) []int {\n    // 在此处编写你的代码\n    \n}'
        }
    },
    {
        id: 1002, title: '反转链表', difficulty: 'easy', tags: ['链表', '递归'],
        description: '<p>给你单链表的头节点 <code>head</code> ，请你反转链表，并返回反转后的链表。</p>',
        inputFormat: 'head = [1,2,3,4,5]',
        outputFormat: '[5,4,3,2,1]',
        sampleInput: 'head = [1,2,3,4,5]',
        sampleOutput: '[5,4,3,2,1]',
        templateCode: {
            java: 'class Solution {\n    public ListNode reverseList(ListNode head) {\n        // 在此处编写你的代码\n        \n    }\n}',
            c: 'struct ListNode* reverseList(struct ListNode* head) {\n    // 在此处编写你的代码\n    \n}',
            python: 'class Solution:\n    def reverseList(self, head: ListNode) -> ListNode:\n        # 在此处编写你的代码\n        pass',
            go: 'func reverseList(head *ListNode) *ListNode {\n    // 在此处编写你的代码\n    \n}'
        }
    },
    {
        id: 1003, title: 'LRU缓存', difficulty: 'medium', tags: ['设计', '哈希表', '链表'],
        description: '<p>请你设计并实现一个满足 <b>LRU (最近最少使用) 缓存</b> 约束的数据结构。</p><p>实现 <code>LRUCache</code> 类：</p><ul><li><code>LRUCache(int capacity)</code> 以正整数作为容量 <code>capacity</code> 初始化 LRU 缓存</li><li><code>int get(int key)</code> 如果关键字 <code>key</code> 存在于缓存中，则返回关键字的值，否则返回 <code>-1</code></li><li><code>void put(int key, int value)</code> 如果关键字 <code>key</code> 已经存在，则变更其数据值 <code>value</code>；如果不存在，则向缓存中插入该组 <code>key-value</code>。如果插入操作导致关键字数量超过 <code>capacity</code>，则应该逐出最久未使用的关键字。</li></ul>',
        inputFormat: '["LRUCache", "put", "put", "get", "put", "get", "put", "get", "get", "get"]\n[[2], [1, 1], [2, 2], [1], [3, 3], [2], [4, 4], [1], [3], [4]]',
        outputFormat: '[null, null, null, 1, null, -1, null, -1, 3, 4]',
        sampleInput: 'capacity = 2, operations = ["put(1,1)","put(2,2)","get(1)","put(3,3)","get(2)","put(4,4)","get(1)","get(3)","get(4)"]',
        sampleOutput: '[null,null,1,null,-1,null,-1,3,4]',
        templateCode: {
            java: 'class LRUCache {\n    public LRUCache(int capacity) {\n        // 初始化缓存\n    }\n    public int get(int key) {\n        // 获取缓存\n        return -1;\n    }\n    public void put(int key, int value) {\n        // 设置缓存\n    }\n}',
            c: 'typedef struct {\n    int key;\n    int value;\n} LRUCache;\n\nLRUCache* lRUCacheCreate(int capacity) {\n    // 初始化\n    return NULL;\n}\nint lRUCacheGet(LRUCache* obj, int key) {\n    // 获取\n    return -1;\n}\nvoid lRUCachePut(LRUCache* obj, int key, int value) {\n    // 设置\n}\nvoid lRUCacheFree(LRUCache* obj) {\n    // 释放内存\n}',
            python: 'class LRUCache:\n    def __init__(self, capacity: int):\n        # 初始化\n        pass\n    def get(self, key: int) -> int:\n        # 获取\n        return -1\n    def put(self, key: int, value: int) -> None:\n        # 设置\n        pass',
            go: 'type LRUCache struct {\n    // 定义数据结构\n}\n\nfunc Constructor(capacity int) LRUCache {\n    // 初始化\n    return LRUCache{}\n}\n\nfunc (this *LRUCache) Get(key int) int {\n    // 获取\n    return -1\n}\n\nfunc (this *LRUCache) Put(key int, value int) {\n    // 设置\n}'
        }
    },
    {
        id: 1004, title: '无重复字符的最长子串', difficulty: 'medium', tags: ['哈希表', '字符串', '滑动窗口'],
        description: '<p>给定一个字符串 <code>s</code> ，请你找出其中不含有重复字符的 <b>最长子串</b> 的长度。</p>',
        inputFormat: 's = "abcabcbb"',
        outputFormat: '3',
        sampleInput: 's = "abcabcbb"',
        sampleOutput: '3',
        templateCode: {
            java: 'class Solution {\n    public int lengthOfLongestSubstring(String s) {\n        // 在此处编写你的代码\n        \n    }\n}',
            c: 'int lengthOfLongestSubstring(char* s) {\n    // 在此处编写你的代码\n    \n}',
            python: 'class Solution:\n    def lengthOfLongestSubstring(self, s: str) -> int:\n        # 在此处编写你的代码\n        pass',
            go: 'func lengthOfLongestSubstring(s string) int {\n    // 在此处编写你的代码\n    \n}'
        }
    },
    {
        id: 1005, title: '接雨水', difficulty: 'hard', tags: ['栈', '双指针', '动态规划'],
        description: '<p>给定 <code>n</code> 个非负整数表示每个宽度为 <code>1</code> 的柱子的高度图，计算按此排列的柱子，下雨之后能接多少雨水。</p>',
        inputFormat: 'height = [0,1,0,2,1,0,1,3,2,1,2,1]',
        outputFormat: '6',
        sampleInput: 'height = [0,1,0,2,1,0,1,3,2,1,2,1]',
        sampleOutput: '6',
        templateCode: {
            java: 'class Solution {\n    public int trap(int[] height) {\n        // 在此处编写你的代码\n        \n    }\n}',
            c: 'int trap(int* height, int heightSize) {\n    // 在此处编写你的代码\n    \n}',
            python: 'class Solution:\n    def trap(self, height: list[int]) -> int:\n        # 在此处编写你的代码\n        pass',
            go: 'func trap(height []int) int {\n    // 在此处编写你的代码\n    \n}'
        }
    },
    {
        id: 1006, title: '合并两个有序链表', difficulty: 'easy', tags: ['链表', '递归'],
        description: '<p>将两个升序链表合并为一个新的 <b>升序</b> 链表并返回。新链表是通过拼接给定的两个链表的所有节点组成的。</p>',
        inputFormat: 'l1 = [1,2,4], l2 = [1,3,4]',
        outputFormat: '[1,1,2,3,4,4]',
        sampleInput: 'l1 = [1,2,4], l2 = [1,3,4]',
        sampleOutput: '[1,1,2,3,4,4]',
        templateCode: {
            java: 'class Solution {\n    public ListNode mergeTwoLists(ListNode l1, ListNode l2) {\n        // 在此处编写你的代码\n        \n    }\n}',
            c: 'struct ListNode* mergeTwoLists(struct ListNode* l1, struct ListNode* l2) {\n    // 在此处编写你的代码\n    \n}',
            python: 'class Solution:\n    def mergeTwoLists(self, l1: ListNode, l2: ListNode) -> ListNode:\n        # 在此处编写你的代码\n        pass',
            go: 'func mergeTwoLists(l1 *ListNode, l2 *ListNode) *ListNode {\n    // 在此处编写你的代码\n    \n}'
        }
    }
];

// OJ 全局状态
const OJState = {
    problems: [],
    currentProblem: null,
    currentProblemId: null,
    currentLanguage: 'java',
    currentSolutionLang: 'java',
    editor: null,
    fullscreenEditor: null,
    isFullscreen: false,
    isRunning: false,
    isSubmitting: false,
    similarRequestId: 0,
    similarRequestController: null,
    favoriteRequestId: 0,
    favoriteLoaded: false,
    favoriteBusy: false,
    favorited: false,
    reportProblemId: null,
    reportSubmitting: false,
    versionProblemId: null,
    versionRequestId: 0,
    submissionTimeline: [],
    tutorSessions: new Map(),
    tutorActiveView: 'review',
    tutorFloating: false,
    // 仅当用户停留在底部时才跟随流式输出自动滚动
    tutorStickBottom: true
};

// HTML 转义函数
function escapeHtml(str) {
    if (str == null) return '';
    const div = document.createElement('div');
    div.textContent = String(str);
    return div.innerHTML;
}

function formatAcRate(value) {
    const rate = Number(value);
    return `${Number.isFinite(rate) ? rate.toFixed(1) : '0.0'}%`;
}

// 页面加载完成后初始化
document.addEventListener('DOMContentLoaded', initOJ);

// 初始化 OJ
async function initOJ() {
    // 从URL获取题目ID
    const urlParams = new URLSearchParams(window.location.search);
    const problemId = urlParams.get('id');

    try {
        // 加载题目列表
        await loadProblems();

        // 初始化编辑器
        initEditor();
        initFullscreenEditor();

        // 初始化控件
        initOJControls();
        initStudyTools();
        initTabs();
        initLanguageSwitchers();

        // 初始化可拖动分栏
        initResizableLayout();
        initVerticalResize();

        // 根据URL参数选择题目
        if (problemId) {
            const id = parseInt(problemId);
            let problem = OJState.problems.find(p => p.id === id);
            if (!problem) {
                // 不在第一页（前20道）→ 直接按题号/ID 查详情，修复第 21 道之后打开显示错题目的 bug
                problem = await fetchProblemById(problemId);
            }
            selectProblem(problem || OJState.problems[0]);
        } else {
            // 没有ID参数，选择第一题
            if (OJState.problems.length > 0) {
                selectProblem(OJState.problems[0]);
            }
        }
    } catch (error) {
        console.error('OJ初始化失败:', error);
        // 使用离线数据
        OJState.problems = OFFLINE_PROBLEMS;
        initEditor();
        initFullscreenEditor();
        initOJControls();
        initStudyTools();
        initTabs();
        initLanguageSwitchers();
        initResizableLayout();
        initVerticalResize();
        selectProblem(OJState.problems[0]);
    }
    openInitialUserSolution();
}

// 从关注动态等入口直接打开指定用户题解，避免先加载列表造成内容覆盖。
function openInitialUserSolution() {
    const solutionId = new URLSearchParams(window.location.search).get('solutionId');
    if (!solutionId || !OJState.currentProblem || !window.OJSolution) return;
    document.querySelectorAll('.oj-problem-tab').forEach(tab => {
        tab.classList.toggle('active', tab.dataset.tab === 'userSolutions');
    });
    document.getElementById('ojProblemContent').style.display = 'none';
    document.getElementById('ojSolutionContent').style.display = 'none';
    document.getElementById('ojSubmissionsContent').style.display = 'none';
    document.getElementById('ojUserSolutionsContent').style.display = 'block';
    document.getElementById('ojSolutionLangBar').style.display = 'none';
    OJSolution.loadDetail(solutionId, OJState.currentProblem.id);
}

// 后端题目 → 前端题目对象（id 取题号 problem_no，与列表页跳转链接的 ?id= 保持一致）
function mapProblem(problem, index) {
    const problemNoValue = problem.problem_no || problem.problemNo;
    let problemId = 0;
    if (problemNoValue) {
        if (typeof problemNoValue === 'number') {
            problemId = problemNoValue;
        } else {
            const parsed = parseInt(problemNoValue);
            problemId = isNaN(parsed) ? (index + 1) * 1000 : parsed;
        }
    } else {
        problemId = (index + 1) * 1000;
    }

    return {
        id: problemId,
        databaseId: problem.id,
        locked: problem.locked === true || problem.locked === 1 || problem.locked === '1' || problem.locked === 'true',
        entitlementChecked: problem.locked !== undefined && problem.locked !== null,
        isVip: problem.isVip === true || problem.isVip === 1 || problem.isVip === '1' || problem.isVip === 'true',
        priceCash: Number(problem.priceCash != null ? problem.priceCash : problem.price_cash) || 0,
        priceCoin: Number(problem.priceCoin != null ? problem.priceCoin : problem.price_coin) || 0,
        title: problem.title || '未命名题目',
        difficulty: problem.difficulty || 'easy',
        tags: problem.tags ? problem.tags.split(',').map(tag => tag.trim()).filter(t => t) : [],
        companies: problem.companies ? problem.companies.split(',').map(company => company.trim()).filter(company => company) : [],
        submissionCount: Number(problem.submissionCount) || 0,
        acceptedCount: Number(problem.acceptedCount) || 0,
        acRate: Number(problem.acRate) || 0,
        description: problem.description || '',
        inputFormat: problem.inputFormat || '',
        outputFormat: problem.outputFormat || '',
        sampleInput: problem.sampleInput || '',
        sampleOutput: problem.sampleOutput || '',
        referenceSolution: problem.template || ''
    };
}

// 从后端获取题目列表（第一页，用于列表导航）
async function loadProblems() {
    try {
        const curUser = getCurrentUser();
        const response = await fetch(`${API_BASE}/problems`, {
            credentials: 'include',
            headers: { 'X-User-Id': String(curUser.id) }
        });
        const data = await response.json();

        if (data.success && data.problems && data.problems.length > 0) {
            OJState.problems = data.problems.map(mapProblem);
        } else {
            OJState.problems = OFFLINE_PROBLEMS;
        }
    } catch (error) {
        console.log('使用离线题目数据');
        OJState.problems = OFFLINE_PROBLEMS;
    }
}

// 按题号/ID 直接拉取题目详情（URL ?id= 传的是题号 problem_no；兼容 DB 主键 id）
async function fetchProblemById(id) {
    const curUser = getCurrentUser();
    // 优先按题号查（前端链接 id=题号），再兜底按 DB 主键查
    for (const url of [`${API_BASE}/problems/by-no/${id}`, `${API_BASE}/problems/${id}`]) {
        try {
            const response = await fetch(url, {
                credentials: 'include',
                headers: { 'X-User-Id': String(curUser.id) }
            });
            const data = await response.json();
            if (data.success && data.problem) {
                const mapped = mapProblem(data.problem);
                mapped.locked = data.locked === true || data.locked === 1 || data.locked === '1' || data.locked === 'true';
                mapped.entitlementChecked = true;
                return mapped;
            }
        } catch (e) { /* 尝试下一个接口 */ }
    }
    return null;
}

// 初始化代码编辑器
function initEditor() {
    const textarea = document.getElementById('ojCodeEditor');
    OJState.editor = CodeMirror.fromTextArea(textarea, {
        mode: LANGUAGE_CONFIG[OJState.currentLanguage].mode,
        theme: 'monokai',
        lineNumbers: true,
        matchBrackets: true,
        autoCloseBrackets: true,
        styleActiveLine: true,
        indentUnit: 4,
        tabSize: 4,
        indentWithTabs: false,
        electricChars: true,
        extraKeys: {
            'Ctrl-Z': 'undo', 'Cmd-Z': 'undo',
            'Ctrl-Y': 'redo', 'Cmd-Y': 'redo',
            'Ctrl-/': 'toggleComment',
            'Tab': 'indentMore', 'Shift-Tab': 'indentLess'
        }
    });
    OJState.editor.setSize(null, '100%');
    OJState.editor.on('change', scheduleDraftSave);
    let savedFontSize = 14;
    try { savedFontSize = Number(localStorage.getItem(FONT_SIZE_KEY)) || 14; } catch (e) { savedFontSize = 14; }
    const fontSizeSelect = document.getElementById('ojFontSizeSelect');
    if (fontSizeSelect) fontSizeSelect.value = String(savedFontSize);
    applyFontSize(savedFontSize);
}

// 初始化全屏编辑器
function initFullscreenEditor() {
    const textarea = document.getElementById('ojFullscreenCodeEditor');
    OJState.fullscreenEditor = CodeMirror.fromTextArea(textarea, {
        mode: LANGUAGE_CONFIG[OJState.currentLanguage].mode,
        theme: 'monokai',
        lineNumbers: true,
        matchBrackets: true,
        autoCloseBrackets: true,
        styleActiveLine: true,
        indentUnit: 4,
        tabSize: 4,
        indentWithTabs: false,
        extraKeys: {
            'Ctrl-Z': 'undo', 'Cmd-Z': 'undo',
            'Ctrl-Y': 'redo', 'Cmd-Y': 'redo',
            'Ctrl-/': 'toggleComment',
            'Tab': 'indentMore', 'Shift-Tab': 'indentLess',
            'Esc': exitFullscreen
        }
    });
    OJState.fullscreenEditor.setSize(null, '100%');
}

// 初始化标签页切换
function initTabs() {
    document.querySelectorAll('.oj-problem-tab').forEach(tab => {
        tab.addEventListener('click', () => {
            const tabName = tab.dataset.tab;
            console.log('标签页切换:', tabName);
            
            // 更新标签状态
            document.querySelectorAll('.oj-problem-tab').forEach(t => t.classList.remove('active'));
            tab.classList.add('active');

            // 切换内容区域
            document.getElementById('ojProblemContent').style.display = 'none';
            document.getElementById('ojSolutionContent').style.display = 'none';
            document.getElementById('ojSubmissionsContent').style.display = 'none';
            document.getElementById('ojUserSolutionsContent').style.display = 'none';

            // 切换语言选择栏（仅解法标签显示）
            const langBar = document.getElementById('ojSolutionLangBar');

            if (tabName === 'description') {
                document.getElementById('ojProblemContent').style.display = 'block';
                langBar.style.display = 'none';
            } else if (tabName === 'solution') {
                document.getElementById('ojSolutionContent').style.display = 'block';
                langBar.style.display = 'flex';
                console.log('调用 renderSolutionContent, currentProblem:', !!OJState.currentProblem);
                renderSolutionContent();
            } else if (tabName === 'submissions') {
                document.getElementById('ojSubmissionsContent').style.display = 'block';
                langBar.style.display = 'none';
            } else if (tabName === 'userSolutions') {
                document.getElementById('ojUserSolutionsContent').style.display = 'block';
                langBar.style.display = 'none';
                if (window.OJSolution && OJState.currentProblem) {
                    OJSolution.loadList(OJState.currentProblem.id);
                }
            }
        });
    });

    // 结果标签
    document.querySelectorAll('.oj-result-tab').forEach(tab => {
        tab.addEventListener('click', () => {
            document.querySelectorAll('.oj-result-tab').forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
        });
    });
}

// 初始化语言切换器
function initLanguageSwitchers() {
    // 编辑器语言切换（保留各语言草稿）
    document.getElementById('ojLangSelect')?.addEventListener('change', (e) => {
        const lang = e.target.value;
        saveDraft(OJState.currentProblem, OJState.currentLanguage, OJState.editor.getValue());
        OJState.currentLanguage = lang;

        OJState.editor.setOption('mode', LANGUAGE_CONFIG[lang].mode);
        OJState.fullscreenEditor.setOption('mode', LANGUAGE_CONFIG[lang].mode);

        // 更新全屏语言选择
        const fsSelect = document.getElementById('ojFullscreenLangSelect');
        if (fsSelect && fsSelect.value !== lang) fsSelect.value = lang;

        // 加载该语言草稿或默认模板
        const code = loadDraft(OJState.currentProblem, lang) || templateFor(OJState.currentProblem, lang);
        OJState.editor.setValue(code);
        OJState.fullscreenEditor.setValue(code);
    });

    // 解法标签页语言切换
    document.getElementById('ojSolutionLangSelect')?.addEventListener('change', (e) => {
        OJState.currentSolutionLang = e.target.value;
        renderSolutionContent();
    });

    // 全屏语言切换
    document.getElementById('ojFullscreenLangSelect')?.addEventListener('change', (e) => {
        const lang = e.target.value;
        saveDraft(OJState.currentProblem, OJState.currentLanguage, OJState.editor.getValue());
        OJState.currentLanguage = lang;
        OJState.editor.setOption('mode', LANGUAGE_CONFIG[lang].mode);
        OJState.fullscreenEditor.setOption('mode', LANGUAGE_CONFIG[lang].mode);
        // 更新编辑器语言选择
        const mainSelect = document.getElementById('ojLangSelect');
        if (mainSelect && mainSelect.value !== lang) mainSelect.value = lang;

        // 加载该语言草稿或默认模板
        const code = loadDraft(OJState.currentProblem, lang) || templateFor(OJState.currentProblem, lang);
        OJState.editor.setValue(code);
        OJState.fullscreenEditor.setValue(code);
    });
}

// ==================== 草稿 / 模板 / 测试输入 ====================
const DRAFT_PREFIX = 'algoviz-oj-draft-';
const INPUT_PREFIX = 'algoviz-oj-input-';
const FONT_SIZE_KEY = 'algoviz-oj-font-size';

function problemStorageKey(problem) {
    if (!problem) return 'unknown';
    return String(problem.databaseId || problem.id || 'unknown');
}

function draftKey(problem, lang) {
    return DRAFT_PREFIX + problemStorageKey(problem) + '-' + lang;
}

function loadDraft(problem, lang) {
    try { return localStorage.getItem(draftKey(problem, lang)); } catch (e) { return null; }
}

function saveDraft(problem, lang, code) {
    try {
        if (code && code.trim()) localStorage.setItem(draftKey(problem, lang), code);
        else localStorage.removeItem(draftKey(problem, lang));
    } catch (e) { /* 本地存储不可用时静默降级 */ }
}

function templateFor(problem, lang) {
    if (problem && problem.templateCode && problem.templateCode[lang]) return problem.templateCode[lang];
    return EMPTY_TEMPLATES[lang] || '';
}

let draftSaveTimer = null;
function scheduleDraftSave() {
    if (draftSaveTimer) clearTimeout(draftSaveTimer);
    draftSaveTimer = setTimeout(() => {
        if (!OJState.currentProblem || !OJState.editor) return;
        saveDraft(OJState.currentProblem, OJState.currentLanguage, OJState.editor.getValue());
    }, 400);
}

function resetTemplate() {
    if (!OJState.currentProblem) return;
    saveDraft(OJState.currentProblem, OJState.currentLanguage, '');
    const code = templateFor(OJState.currentProblem, OJState.currentLanguage);
    OJState.editor.setValue(code);
    if (OJState.fullscreenEditor) OJState.fullscreenEditor.setValue(code);
    showToast('已恢复默认代码模板');
}

function applyFontSize(size) {
    const value = Number(size) || 14;
    const main = document.querySelector('#ojEditorContainer .CodeMirror');
    const full = document.querySelector('.oj-fullscreen-editor-container .CodeMirror');
    if (main) main.style.fontSize = value + 'px';
    if (full) full.style.fontSize = value + 'px';
    try { localStorage.setItem(FONT_SIZE_KEY, String(value)); } catch (e) { /* ignore */ }
}

function inputKey(problem) {
    return INPUT_PREFIX + problemStorageKey(problem);
}

function restoreCustomInput(problem) {
    const textarea = document.getElementById('ojCustomInput');
    if (!textarea) return;
    let saved = null;
    try { saved = localStorage.getItem(inputKey(problem)); } catch (e) { saved = null; }
    textarea.value = saved != null ? saved : (problem && problem.sampleInput ? problem.sampleInput : '');
}

function saveCustomInput() {
    const textarea = document.getElementById('ojCustomInput');
    if (!textarea || !OJState.currentProblem) return;
    try { localStorage.setItem(inputKey(OJState.currentProblem), textarea.value); } catch (e) { /* ignore */ }
}

// 渲染解法内容（显示后端参考解法）
function renderSolutionContent() {
    try {
        const content = document.getElementById('ojSolutionContent');
        if (!content) {
            console.error('找不到 ojSolutionContent 元素');
            return;
        }
        
        if (!OJState.currentProblem) {
            content.innerHTML = '<div style="padding: 20px; color: #f14c4c;">错误：未选择题目</div>';
            return;
        }

        const lang = OJState.currentSolutionLang || 'java';
        const langLabel = LANGUAGE_CONFIG[lang]?.label || 'Java';
        const referenceSolution = OJState.currentProblem.referenceSolution || '';

        console.log('渲染解法内容:', {
            problemId: OJState.currentProblem.databaseId || OJState.currentProblem.id,
            problemTitle: OJState.currentProblem.title,
            hasReferenceSolution: !!referenceSolution,
            solutionLength: referenceSolution.length
        });

        let solutionHtml = '';
        if (referenceSolution) {
            solutionHtml = referenceSolution;
        } else {
            solutionHtml = '暂无该题目的参考解法';
        }

        content.innerHTML = `
            <div style="margin-bottom: 16px;">
                <div style="font-size: 12px; color: var(--oj-solution-muted); margin-bottom: 8px;">
                    <span style="background: rgba(102,126,234,0.15); color: var(--oj-solution-accent-text); padding: 2px 8px; border-radius: 4px; margin-right: 8px;">${langLabel} 参考解法</span>
                    <span style="color: var(--oj-solution-muted);">以下是该题的参考解法</span>
                </div>
                <pre style="background: var(--oj-solution-surface); border: 1px solid var(--oj-solution-border); border-radius: 6px; padding: 12px; font-family: 'Fira Code', monospace; font-size: 13px; line-height: 1.6; color: var(--oj-solution-text); overflow-x: auto; white-space: pre-wrap; word-break: break-all;">${escapeHtml(solutionHtml)}</pre>
                <div style="margin-top: 12px; display: flex; gap: 8px;">
                    <button onclick="copyReferenceSolution()" style="padding: 6px 12px; background: rgba(102,126,234,0.15); border: 1px solid rgba(102,126,234,0.3); border-radius: 4px; color: var(--oj-solution-accent-text); cursor: pointer; font-size: 12px;">📋 复制解法</button>
                    <button onclick="applyReferenceSolution()" style="padding: 6px 12px; background: rgba(78,201,176,0.15); border: 1px solid rgba(78,201,176,0.3); border-radius: 4px; color: var(--oj-solution-success-text); cursor: pointer; font-size: 12px;">✅ 应用到编辑器</button>
                </div>
            </div>
        `;
    } catch (e) {
        console.error('渲染解法内容失败:', e);
        const content = document.getElementById('ojSolutionContent');
        if (content) {
            content.innerHTML = `<div style="padding: 20px; color: #f14c4c;">加载解法失败: ${escapeHtml(e.message)}</div>`;
        }
    }
}

// 复制参考解法
function copyReferenceSolution() {
    if (!OJState.currentProblem) return;
    const solution = OJState.currentProblem.referenceSolution || '';
    navigator.clipboard.writeText(solution).then(() => {
        showToast('参考解法已复制到剪贴板');
    }).catch(() => showToast('复制失败'));
}

// 应用参考解法到编辑器
function applyReferenceSolution() {
    if (!OJState.currentProblem) return;
    const solution = OJState.currentProblem.referenceSolution || '';
    if (!solution) {
        showToast('暂无参考解法');
        return;
    }
    OJState.editor.setValue(solution);
    OJState.fullscreenEditor.setValue(solution);
    showToast('参考解法已应用到编辑器');
}

// 用户题解代码块入口：沿用当前题目、语言草稿键和现有样例运行，不触发提交。
async function runUserSolutionInIDE(options) {
    options = options || {};
    if (!OJState.currentProblem || !OJState.editor) {
        showToast('IDE 尚未就绪，请稍后重试');
        return false;
    }
    if (OJState.isRunning) {
        showToast('当前代码正在运行，请稍后再试');
        return false;
    }
    const aliases = { java: 'java', c: 'c', python: 'python', py: 'python', python3: 'python', go: 'go', golang: 'go' };
    const language = aliases[String(options.language || '').toLowerCase()] || '';
    const code = String(options.code || '');
    if (!language || !LANGUAGE_CONFIG[language]) {
        showToast('暂不支持该代码语言');
        return false;
    }
    if (!code.trim()) {
        showToast('代码不能为空');
        return false;
    }

    const previousLanguage = OJState.currentLanguage;
    const existingCode = previousLanguage === language
        ? OJState.editor.getValue()
        : (loadDraft(OJState.currentProblem, language) || '');
    if (existingCode.trim() && !window.confirm('当前题目该语言已有代码，送入题解代码将覆盖它，是否继续？')) {
        return false;
    }

    if (draftSaveTimer) {
        clearTimeout(draftSaveTimer);
        draftSaveTimer = null;
    }
    if (previousLanguage !== language) {
        saveDraft(OJState.currentProblem, previousLanguage, OJState.editor.getValue());
        OJState.currentLanguage = language;
    }
    OJState.editor.setOption('mode', LANGUAGE_CONFIG[language].mode);
    if (OJState.fullscreenEditor) OJState.fullscreenEditor.setOption('mode', LANGUAGE_CONFIG[language].mode);
    const mainSelect = document.getElementById('ojLangSelect');
    const fullscreenSelect = document.getElementById('ojFullscreenLangSelect');
    if (mainSelect) mainSelect.value = language;
    if (fullscreenSelect) fullscreenSelect.value = language;
    OJState.editor.setValue(code);
    if (OJState.fullscreenEditor) OJState.fullscreenEditor.setValue(code);
    saveDraft(OJState.currentProblem, language, code);

    const descriptionTab = document.querySelector('.oj-problem-tab[data-tab="description"]');
    if (descriptionTab) descriptionTab.click();
    const editorContainer = document.getElementById('ojEditorContainer');
    if (editorContainer) editorContainer.scrollIntoView({ behavior: 'smooth', block: 'center' });
    OJState.editor.focus();
    await runCode();
    return true;
}
window.runUserSolutionInIDE = runUserSolutionInIDE;

// 选择题目并显示详情
async function selectProblem(problem) {
    if (!problem) return;
    if (window.AccessControl) window.AccessControl.notify('OJ 题目详情');
    if (problem.isVip && !problem.entitlementChecked) {
        const detail = await fetchProblemById(problem.id);
        if (detail) {
            problem = detail;
        } else {
            // 无法确认会员权益时按锁定处理，避免题面泄露或编辑器被绕过
            problem = Object.assign({}, problem, {
                locked: true,
                description: '',
                inputFormat: '',
                outputFormat: '',
                sampleInput: '',
                sampleOutput: '',
                referenceSolution: ''
            });
        }
    }

    OJState.currentProblem = problem;
    OJState.currentProblemId = problem.id;
    renderTutorSession();

    const runButton = document.getElementById('ojRunBtn');
    const submitButton = document.getElementById('ojSubmitBtn');
    if (runButton) {
        runButton.disabled = !!problem.locked;
        runButton.title = problem.locked ? '解锁题目后可运行代码' : '运行代码';
    }
    if (submitButton) {
        submitButton.disabled = !!problem.locked;
        submitButton.title = problem.locked ? '解锁题目后可提交代码' : '提交代码';
    }

    // 更新难度标签
    const diffMap = {
        'easy': { label: '简单', class: 'oj-difficulty-easy' },
        'medium': { label: '中等', class: 'oj-difficulty-medium' },
        'hard': { label: '困难', class: 'oj-difficulty-hard' }
    };
    const diff = diffMap[problem.difficulty] || diffMap['easy'];
    const diffSpan = document.getElementById('ojProblemDifficulty');
    diffSpan.textContent = diff.label;
    diffSpan.className = `oj-problem-difficulty ${diff.class}`;

    // 更新题目内容
    const contentDiv = document.getElementById('ojProblemContent');
    const tagsHtml = problem.tags.map(t => {
        const cls = ['easy', 'medium', 'hard'].includes(t.toLowerCase())
            ? `oj-tag oj-tag-${t.toLowerCase()}`
            : 'oj-tag';
        return `<span class="${cls}">${escapeHtml(t)}</span>`;
    }).join('');
    const companies = problem.companies || [];
    const companiesHtml = companies.length
        ? `<div class="oj-company-tags"><span class="oj-company-label">企业</span>${companies.map(company => `<span class="oj-tag oj-tag-related">${escapeHtml(company)}</span>`).join('')}</div>`
        : '';

    if (problem.locked) {
        const unlockPanel = window.Commerce
            ? window.Commerce.lockHtml({
                itemType: 'PROBLEM',
                itemId: problem.databaseId || problem.id,
                title: problem.title,
                priceCash: problem.priceCash,
                priceCoin: problem.priceCoin
            })
            : '<section style="padding:18px;border:1px solid #667eea;border-radius:10px;"><h3>此会员题目需要解锁</h3><a href="products.html" style="color:#8b9cff;">前往商品中心</a></section>';
        contentDiv.innerHTML = `
            <h2 style="font-size: 18px; font-weight: 700; margin: 0 0 12px 0; color: #fff;">${escapeHtml(problem.id)}. ${escapeHtml(problem.title)} <span class="oj-tag">VIP</span></h2>
            <div class="oj-problem-stats">
                <span>提交数 <strong>${problem.submissionCount || 0}</strong></span>
                <span>通过率 <strong>${formatAcRate(problem.acRate)}</strong></span>
                <span>通过人数 <strong>${problem.acceptedCount || 0}</strong></span>
            </div>
            <div class="oj-problem-tags" style="display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 10px;">${tagsHtml}</div>
            ${companiesHtml}
            ${unlockPanel}
        `;
        OJState.editor.setValue('');
        OJState.fullscreenEditor.setValue('');
        resetResultPanel();
        updateNavButtons();
        const descriptionTab = document.querySelector('.oj-problem-tab[data-tab="description"]');
        if (descriptionTab) descriptionTab.click();
        return;
    }

    // 使用 marked 解析 Markdown 描述
    let descriptionHtml = problem.description || '暂无题目描述';
    if (typeof marked !== 'undefined') {
        try {
            descriptionHtml = marked.parse(descriptionHtml);
        } catch (e) {
            console.warn('Markdown 解析失败，使用原始文本:', e);
            descriptionHtml = `<p>${escapeHtml(problem.description || '暂无题目描述')}</p>`;
        }
    }

    contentDiv.innerHTML = `
        <h2 style="font-size: 18px; font-weight: 700; margin: 0 0 12px 0; color: #fff;">${escapeHtml(problem.id)}. ${escapeHtml(problem.title)}</h2>
        <div class="oj-problem-stats">
            <span>提交数 <strong>${problem.submissionCount || 0}</strong></span>
            <span>通过率 <strong>${formatAcRate(problem.acRate)}</strong></span>
            <span>通过人数 <strong>${problem.acceptedCount || 0}</strong></span>
        </div>
        <div class="oj-problem-tags" style="display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 10px;">${tagsHtml}</div>
        ${companiesHtml}
        <div class="oj-problem-body markdown-body" style="color: #d4d4d4; line-height: 1.8; font-size: 13px;">
            ${descriptionHtml}
            ${problem.inputFormat ? `<div style="margin-top: 14px;"><h4 style="color: #9cdcfe; font-size: 12px; font-weight: 600; margin-bottom: 6px;">输入格式</h4><pre style="background: #2d2d30; padding: 10px; border-radius: 4px; font-family: 'Fira Code', monospace; font-size: 12px; color: #d4d4d4;">${escapeHtml(problem.inputFormat)}</pre></div>` : ''}
            ${problem.outputFormat ? `<div style="margin-top: 10px;"><h4 style="color: #9cdcfe; font-size: 12px; font-weight: 600; margin-bottom: 6px;">输出格式</h4><pre style="background: #2d2d30; padding: 10px; border-radius: 4px; font-family: 'Fira Code', monospace; font-size: 12px; color: #d4d4d4;">${escapeHtml(problem.outputFormat)}</pre></div>` : ''}
            ${problem.sampleInput ? `<div style="margin-top: 14px;"><h4 style="color: #9cdcfe; font-size: 12px; font-weight: 600; margin-bottom: 6px;">示例</h4><div style="background: #2d2d30; padding: 12px; border-radius: 4px; font-family: 'Fira Code', monospace; font-size: 12px;"><div><span style="color: #858585;">输入：</span>${escapeHtml(problem.sampleInput)}</div>${problem.sampleOutput ? `<div style="margin-top: 6px;"><span style="color: #858585;">输出：</span>${escapeHtml(problem.sampleOutput)}</div>` : ''}</div></div>` : ''}
        </div>
        <section class="oj-similar-problems" id="ojSimilarProblems" aria-live="polite">
            <h3>相似题推荐</h3>
            <div class="oj-similar-empty">加载相似题中...</div>
        </section>
    `;
    loadSimilarProblems(problem);

    // 加载草稿或多语言默认模板（编辑器默认显示）
    const lang = OJState.currentLanguage;
    const template = loadDraft(problem, lang) || templateFor(problem, lang);
    OJState.editor.setValue(template);
    OJState.fullscreenEditor.setValue(template);

    // 恢复该题上次保存的自定义测试输入
    restoreCustomInput(problem);

    // 更新导航按钮
    updateNavButtons();

    // 重置结果
    resetResultPanel();

    // 如果当前显示的是解法标签，重新渲染
    const activeTab = document.querySelector('.oj-problem-tab.active');
    if (activeTab && activeTab.dataset.tab === 'solution') {
        renderSolutionContent();
    }

    updateProblemTools(problem);
    loadFavoriteStatus(problem);

    console.log('题目已选择:', problem.title);
}

// 渲染相似题，链接参数沿用题号而不是数据库主键
function renderSimilarProblems(problems) {
    const container = document.getElementById('ojSimilarProblems');
    if (!container) return;
    if (problems.length === 0) {
        container.innerHTML = '<h3>相似题推荐</h3><div class="oj-similar-empty">暂无相似题推荐</div>';
        return;
    }

    const diffMap = {
        'easy': { label: '简单', class: 'oj-difficulty-easy' },
        'medium': { label: '中等', class: 'oj-difficulty-medium' },
        'hard': { label: '困难', class: 'oj-difficulty-hard' }
    };
    const itemsHtml = problems.map((item, index) => {
        const problem = mapProblem(item, index);
        const diff = diffMap[problem.difficulty] || diffMap['easy'];
        return `
            <a class="oj-similar-item" href="oj.html?id=${encodeURIComponent(problem.id)}">
                <span class="oj-similar-no">${escapeHtml(problem.id)}</span>
                <span class="oj-similar-title">${escapeHtml(problem.title)}</span>
                <span class="oj-problem-difficulty ${diff.class}">${diff.label}</span>
                <span class="oj-similar-rate">${formatAcRate(problem.acRate)}</span>
            </a>
        `;
    }).join('');
    container.innerHTML = `<h3>相似题推荐</h3><div class="oj-similar-list">${itemsHtml}</div>`;
}

// 加载相似题；切题后忽略旧请求，避免旧题推荐覆盖新题内容
async function loadSimilarProblems(problem) {
    const requestId = ++OJState.similarRequestId;
    if (OJState.similarRequestController) {
        OJState.similarRequestController.abort();
    }

    const container = document.getElementById('ojSimilarProblems');
    if (!container) return;
    const controller = new AbortController();
    OJState.similarRequestController = controller;
    const apiId = problem.databaseId || problem.id;

    try {
        const curUser = getCurrentUser();
        const response = await fetch(`${API_BASE}/problems/${encodeURIComponent(apiId)}/similar?limit=5`, {
            credentials: 'include',
            headers: { 'X-User-Id': String(curUser.id) },
            signal: controller.signal
        });
        if (!response.ok) throw new Error('服务器返回错误: ' + response.status);
        const data = await response.json();
        if (requestId !== OJState.similarRequestId || OJState.currentProblem !== problem) return;
        if (!data.success || !Array.isArray(data.problems)) throw new Error('相似题数据格式异常');
        renderSimilarProblems(data.problems);
    } catch (error) {
        if (requestId !== OJState.similarRequestId || error.name === 'AbortError') return;
        console.warn('加载相似题失败:', error);
        container.innerHTML = '<h3>相似题推荐</h3><div class="oj-similar-empty">相似题暂时无法加载，请稍后再试</div>';
    } finally {
        if (requestId === OJState.similarRequestId) {
            OJState.similarRequestController = null;
        }
    }
}

// 重置结果面板
function resetResultPanel() {
    document.getElementById('ojResultBody').innerHTML = `
        <div class="oj-empty-state" style="display: flex; flex-direction: column; align-items: center; justify-content: center; height: 100%; color: #6a6a6a;">
            <div style="font-size: 32px; margin-bottom: 8px;">▶</div>
            <span>点击运行查看结果</span>
        </div>
    `;
}

// 更新导航按钮状态
function updateNavButtons() {
    const currentIndex = OJState.problems.findIndex(p => p.id === OJState.currentProblemId);
    document.getElementById('ojPrevBtn').disabled = currentIndex <= 0;
    document.getElementById('ojRandomBtn').disabled = OJState.problems.length < 2;
    document.getElementById('ojNextBtn').disabled = currentIndex >= OJState.problems.length - 1;
}

// 初始化OJ控件
function initOJControls() {
    // 返回题目列表
    document.getElementById('ojBackToListBtn')?.addEventListener('click', () => {
        window.location.href = 'oj-list.html';
    });

    // 上一题
    document.getElementById('ojPrevBtn')?.addEventListener('click', () => {
        switchToProblem(-1);
    });

    // 随机一题
    document.getElementById('ojRandomBtn')?.addEventListener('click', switchToRandomProblem);

    // 下一题
    document.getElementById('ojNextBtn')?.addEventListener('click', () => {
        switchToProblem(1);
    });

    // 运行代码
    document.getElementById('ojRunBtn')?.addEventListener('click', runCode);
    document.getElementById('ojFullscreenRunBtn')?.addEventListener('click', () => {
        OJState.editor.setValue(OJState.fullscreenEditor.getValue());
        exitFullscreen();
        runCode();
    });

    // 提交代码
    document.getElementById('ojSubmitBtn')?.addEventListener('click', submitCode);
    document.getElementById('ojFullscreenSubmitBtn')?.addEventListener('click', () => {
        OJState.editor.setValue(OJState.fullscreenEditor.getValue());
        exitFullscreen();
        submitCode();
    });

    // 格式化代码
    document.getElementById('ojFormatBtn')?.addEventListener('click', formatCode);
    document.getElementById('ojFormatBtn2')?.addEventListener('click', formatCode);
    document.getElementById('ojFullscreenFormatBtn')?.addEventListener('click', () => formatCode(true));

    // 清空代码
    document.getElementById('ojClearBtn')?.addEventListener('click', () => OJState.editor.setValue(''));
    document.getElementById('ojClearBtn2')?.addEventListener('click', () => OJState.editor.setValue(''));
    document.getElementById('ojFullscreenClearBtn')?.addEventListener('click', () => OJState.fullscreenEditor.setValue(''));

    // 复制代码
    document.getElementById('ojCopyBtn')?.addEventListener('click', copyCode);
    document.getElementById('ojCopyBtn2')?.addEventListener('click', copyCode);
    document.getElementById('ojFullscreenCopyBtn')?.addEventListener('click', copyFullscreenCode);

    // 最右侧按钮切换浏览器全屏，编辑器内部全屏逻辑保持独立
    document.getElementById('ojFullscreenBtn')?.addEventListener('click', toggleBrowserFullscreen);
    document.getElementById('ojFullscreenBtn2')?.addEventListener('click', enterFullscreen);
    document.getElementById('ojExitFullscreenBtn')?.addEventListener('click', exitFullscreen);
    document.addEventListener('fullscreenchange', updateBrowserFullscreenButton);

    // 收藏、举报与历史版本
    document.getElementById('ojFavoriteBtn')?.addEventListener('click', toggleFavorite);
    document.getElementById('ojReportBtn')?.addEventListener('click', openReportModal);
    document.getElementById('ojHistoryBtn')?.addEventListener('click', openHistoryModal);
    document.getElementById('ojReportCloseBtn')?.addEventListener('click', closeReportModal);
    document.getElementById('ojReportCancelBtn')?.addEventListener('click', closeReportModal);
    document.getElementById('ojReportSubmitBtn')?.addEventListener('click', submitProblemReport);
    document.getElementById('ojHistoryCloseBtn')?.addEventListener('click', closeHistoryModal);
    document.getElementById('ojReportModal')?.addEventListener('click', event => {
        if (event.target === event.currentTarget) closeReportModal();
    });
    document.getElementById('ojHistoryModal')?.addEventListener('click', event => {
        if (event.target === event.currentTarget) closeHistoryModal();
    });
    document.getElementById('ojVersionList')?.addEventListener('click', event => {
        const button = event.target.closest('[data-version-id]');
        if (button) loadVersionSnapshot(button.dataset.versionId, button);
    });
    document.addEventListener('keydown', event => {
        if (event.key !== 'Escape') return;
        if (document.fullscreenElement) toggleBrowserFullscreen();
        closeReportModal();
        closeHistoryModal();
    });
}

// ==================== 编辑器增强 / 提交历史 / AI 导师 / 复杂度分析 ====================
function initStudyTools() {
    document.getElementById('ojFontSizeSelect')?.addEventListener('change', event => applyFontSize(event.target.value));
    document.getElementById('ojResetTemplateBtn')?.addEventListener('click', resetTemplate);
    document.getElementById('ojCustomInput')?.addEventListener('input', saveCustomInput);
    document.getElementById('ojClearInputBtn')?.addEventListener('click', () => {
        const textarea = document.getElementById('ojCustomInput');
        if (!textarea) return;
        textarea.value = '';
        saveCustomInput();
        showToast('测试输入已清空');
    });

    document.getElementById('ojSubmissionHistoryBtn')?.addEventListener('click', openSubmissionHistoryModal);
    document.getElementById('ojSubmissionHistoryCloseBtn')?.addEventListener('click', closeSubmissionHistoryModal);
    document.getElementById('ojSubmissionHistoryModal')?.addEventListener('click', event => {
        if (event.target === event.currentTarget) closeSubmissionHistoryModal();
    });
    document.getElementById('ojSubmissionHistoryList')?.addEventListener('click', event => {
        const item = event.target.closest('[data-history-index]');
        if (item) showSubmissionDiff(Number(item.dataset.historyIndex));
    });

    document.getElementById('ojTutorBtn')?.addEventListener('click', openTutorModal);
    document.getElementById('ojTutorCloseBtn')?.addEventListener('click', closeTutorModal);
    document.getElementById('ojTutorAskBtn')?.addEventListener('click', askTutor);
    document.querySelectorAll('[data-tutor-view]').forEach(button => {
        button.addEventListener('click', () => switchTutorView(button.dataset.tutorView));
    });
    document.getElementById('ojTutorQuestion')?.addEventListener('input', event => {
        getTutorSession().question = event.target.value;
    });
    document.getElementById('ojTutorClearBtn')?.addEventListener('click', () => {
        const session = getTutorSession();
        session.answer = '';
        session.error = '';
        session.messages = [];
        session.followUpDraft = '';
        session.followUpActive = false;
        renderTutorSession();
    });
    document.getElementById('ojTutorFollowupBtn')?.addEventListener('click', sendTutorFollowUp);
    document.getElementById('ojTutorFollowupInput')?.addEventListener('input', event => {
        const state = getTutorViewState(getTutorSession(), OJState.tutorActiveView);
        state.followUpDraft = event.target.value;
    });
    document.getElementById('ojTutorFollowupInput')?.addEventListener('keydown', event => {
        if (event.key !== 'Enter' || !event.ctrlKey) return;
        event.preventDefault();
        sendTutorFollowUp();
    });
    document.getElementById('ojTutorDockBtn')?.addEventListener('click', () => {
        setTutorFloating(!OJState.tutorFloating);
    });
    // 用户手动向上滚动即停止自动跟随，滚回底部或发送新问题后再恢复
    const tutorBody = document.querySelector('.oj-tutor-body');
    tutorBody?.addEventListener('scroll', () => {
        OJState.tutorStickBottom = tutorBody.scrollHeight - tutorBody.scrollTop - tutorBody.clientHeight <= 16;
    }, { passive: true });
    initTutorPanelMovement();

    document.getElementById('ojComplexityAnalyzeBtn')?.addEventListener('click', analyzeComplexity);
    document.getElementById('ojAiGenRunBtn')?.addEventListener('click', generateAiCode);
    document.getElementById('ojAiGenApplyBtn')?.addEventListener('click', applyAiGeneratedCode);
    document.getElementById('ojAiGenMode')?.addEventListener('change', event => {
        getTutorSession().generation.mode = event.target.value;
    });
    document.getElementById('ojAiGenDescription')?.addEventListener('input', event => {
        getTutorSession().generation.description = event.target.value;
    });

    document.getElementById('ojAiTransformBtn')?.addEventListener('click', openAiTransformModal);
    document.getElementById('ojAiTransformCloseBtn')?.addEventListener('click', closeAiTransformModal);
    document.getElementById('ojAiTransformRunBtn')?.addEventListener('click', runAiTransform);
    document.getElementById('ojAiTransformApplyBtn')?.addEventListener('click', applyAiTransformedCode);
    document.getElementById('ojAiTransformModal')?.addEventListener('click', event => {
        if (event.target === event.currentTarget) closeAiTransformModal();
    });

    document.addEventListener('keydown', event => {
        if (event.key !== 'Escape') return;
        closeSubmissionHistoryModal();
        closeTutorModal();
        closeAiTransformModal();
    });
}

function renderMarkdownSafe(text) {
    const raw = String(text || '');
    try {
        if (window.marked && window.DOMPurify) {
            const html = typeof window.marked.parse === 'function' ? window.marked.parse(raw) : window.marked(raw);
            return window.DOMPurify.sanitize(html);
        }
    } catch (e) { /* 回退到纯文本 */ }
    return escapeHtml(raw).replace(/\n/g, '<br>');
}

function openSubmissionHistoryModal() {
    const problem = OJState.currentProblem;
    if (!problem || !problem.databaseId) {
        showToast('离线题目暂不支持查看提交历史');
        return;
    }
    document.getElementById('ojSubmissionHistoryProblem').textContent = `#${problem.id} ${problem.title}`;
    document.getElementById('ojSubmissionHistoryList').innerHTML = '<div class="oj-tool-empty">加载中...</div>';
    document.getElementById('ojSubmissionDiffPanel').innerHTML = '<div class="oj-tool-empty">点击左侧任意一次提交，与当前编辑器代码对比</div>';
    document.getElementById('ojSubmissionHistoryModal').classList.add('active');
    document.getElementById('ojSubmissionHistoryModal').setAttribute('aria-hidden', 'false');
    loadSubmissionHistory(problem);
}

function closeSubmissionHistoryModal() {
    const modal = document.getElementById('ojSubmissionHistoryModal');
    if (!modal) return;
    modal.classList.remove('active');
    modal.setAttribute('aria-hidden', 'true');
}

const SUBMISSION_STATUS_LABELS = {
    AC: '通过', WA: '答案错误', TLE: '超时', MLE: '内存超限', RE: '运行错误', CE: '编译错误', PENDING: '判题中'
};

async function loadSubmissionHistory(problem) {
    try {
        const result = await requestProblemTool(`/study/problems/${encodeURIComponent(problem.databaseId)}/submissions`);
        if (OJState.currentProblem !== problem) return;
        const data = result.data || {};
        OJState.submissionTimeline = data.timeline || [];
        if (!OJState.submissionTimeline.length) {
            document.getElementById('ojSubmissionHistoryList').innerHTML = '<div class="oj-tool-empty">还没有提交记录</div>';
            return;
        }
        document.getElementById('ojSubmissionHistoryList').innerHTML = OJState.submissionTimeline.map((item, index) => {
            const label = SUBMISSION_STATUS_LABELS[item.status] || item.status || '';
            const color = item.status === 'AC' ? '#4ec9b0' : '#f48771';
            const beat = item.beatRate == null ? '' : ` · 击败 ${item.beatRate}%`;
            return `<button type="button" data-history-index="${index}" style="display:block;width:100%;text-align:left;background:transparent;border:1px solid #3c3c3c;border-radius:6px;padding:8px 10px;margin-bottom:8px;cursor:pointer;color:#d4d4d4;">
                <div style="display:flex;justify-content:space-between;gap:8px;font-size:12px;">
                    <span style="color:${color};font-weight:600;">${escapeHtml(label)}</span>
                    <span style="color:#858585;">${escapeHtml(item.language || '')}</span>
                </div>
                <div style="font-size:11px;color:#858585;margin-top:4px;">${escapeHtml(String(item.submitTime || '').replace('T', ' ').slice(0, 19))}</div>
                <div style="font-size:11px;color:#858585;margin-top:2px;">${item.runtime != null ? item.runtime + ' ms' : '--'}${beat}</div>
            </button>`;
        }).join('');
    } catch (error) {
        document.getElementById('ojSubmissionHistoryList').innerHTML = `<div class="oj-tool-empty">${escapeHtml(error.message)}</div>`;
    }
}

function showSubmissionDiff(index) {
    const timeline = OJState.submissionTimeline || [];
    const target = timeline[index];
    if (!target) return;
    const currentCode = OJState.editor.getValue();
    const oldCode = target.code || '';
    const label = SUBMISSION_STATUS_LABELS[target.status] || target.status || '';
    const header = `<div style="display:flex;justify-content:space-between;font-size:11px;color:#858585;margin-bottom:8px;">
        <span>当前代码</span><span>${escapeHtml(label)} · ${escapeHtml(String(target.submitTime || '').replace('T', ' ').slice(0, 19))}</span></div>`;
    document.getElementById('ojSubmissionDiffPanel').innerHTML = header + renderLineDiff(currentCode, oldCode);
}

// 基于 LCS 的行级差异，展示当前代码与历史提交的差异
function renderLineDiff(currentCode, oldCode) {
    const currentLines = String(currentCode || '').split('\n');
    const oldLines = String(oldCode || '').split('\n');
    const rows = [];
    const n = currentLines.length;
    const m = oldLines.length;
    if (n * m > 250000) {
        const max = Math.max(n, m);
        for (let i = 0; i < max; i++) {
            const same = currentLines[i] === oldLines[i];
            rows.push({ type: same ? 'same' : 'changed', current: currentLines[i], old: oldLines[i] });
        }
    } else {
        const dp = Array.from({ length: n + 1 }, () => new Int32Array(m + 1));
        for (let i = n - 1; i >= 0; i--) {
            for (let j = m - 1; j >= 0; j--) {
                dp[i][j] = currentLines[i] === oldLines[j] ? dp[i + 1][j + 1] + 1 : Math.max(dp[i + 1][j], dp[i][j + 1]);
            }
        }
        let i = 0;
        let j = 0;
        while (i < n || j < m) {
            if (i < n && j < m && currentLines[i] === oldLines[j]) {
                rows.push({ type: 'same', current: currentLines[i], old: oldLines[j] });
                i++;
                j++;
            } else if (j < m && (i >= n || dp[i][j + 1] >= dp[i + 1][j])) {
                rows.push({ type: 'removed', current: '', old: oldLines[j] });
                j++;
            } else {
                rows.push({ type: 'added', current: currentLines[i], old: '' });
                i++;
            }
        }
    }
    const body = rows.map(row => {
        const currentBg = row.type === 'added' ? 'background:rgba(78,201,176,0.14);' : row.type === 'removed' ? 'background:rgba(244,135,113,0.08);' : '';
        const oldBg = row.type === 'removed' ? 'background:rgba(244,135,113,0.14);' : row.type === 'added' ? 'background:rgba(78,201,176,0.06);' : '';
        return `<tr>`
            + `<td style="width:50%;padding:2px 8px;vertical-align:top;white-space:pre-wrap;word-break:break-all;${currentBg}">${escapeHtml(row.current)}</td>`
            + `<td style="width:50%;padding:2px 8px;vertical-align:top;white-space:pre-wrap;word-break:break-all;${oldBg}">${escapeHtml(row.old)}</td>`
            + `</tr>`;
    }).join('');
    return `<table style="width:100%;border-collapse:collapse;font-family:'Fira Code',monospace;font-size:12px;line-height:1.5;">
        <thead><tr><th style="text-align:left;padding:4px 8px;color:#858585;border-bottom:1px solid #3c3c3c;">当前代码（绿为新增）</th>
        <th style="text-align:left;padding:4px 8px;color:#858585;border-bottom:1px solid #3c3c3c;">历史提交（红为删除/修改）</th></tr></thead>
        <tbody>${body}</tbody></table>`;
}

function getTutorSessionKey() {
    const problem = OJState.currentProblem;
    return problem ? String(problem.databaseId || problem.id) : 'global';
}

function getTutorSession() {
    const key = getTutorSessionKey();
    if (!OJState.tutorSessions.has(key)) {
        OJState.tutorSessions.set(key, {
            question: '',
            answer: '',
            error: '',
            loading: false,
            messages: [],
            followUpDraft: '',
            followUpActive: false,
            complexity: {
                result: null,
                streamText: '',
                error: '',
                loading: false,
                messages: [],
                followUpDraft: '',
                followUpActive: false
            },
            generation: {
                mode: 'new',
                description: '',
                code: '',
                explanation: '',
                complexity: '',
                streamText: '',
                error: '',
                loading: false,
                messages: [],
                followUpDraft: '',
                followUpActive: false
            }
        });
    }
    return OJState.tutorSessions.get(key);
}

function getTutorViewState(session, view) {
    if (view === 'complexity') return session.complexity;
    if (view === 'generate') return session.generation;
    return session;
}

function buildTutorHistory(messages) {
    return messages
        .filter(message => !message.initial || message.role === 'assistant')
        .filter(message => message.content && message.content.trim())
        .map(message => ({ role: message.role, content: message.content }));
}

function renderTutorConversation(session) {
    const containers = {
        review: document.getElementById('ojReviewMessages'),
        complexity: document.getElementById('ojComplexityMessages'),
        generate: document.getElementById('ojGenerateMessages')
    };
    Object.entries(containers).forEach(([view, container]) => {
        if (!container) return;
        const state = getTutorViewState(session, view);
        const messages = state.messages.filter(message => !message.initial);
        container.innerHTML = messages.map((message, index) => {
            const streaming = state.loading && state.followUpActive
                && index === messages.length - 1 && message.role === 'assistant';
            let content;
            if (message.role === 'user') {
                content = escapeHtml(message.content);
            } else if (message.content) {
                content = renderMarkdownSafe(message.content);
            } else {
                content = '<span class="oj-tool-empty">AI 正在组织回答...</span>';
            }
            return `<div class="oj-tutor-message ${message.role}">
                <div class="oj-tutor-message-role">${message.role === 'user' ? '你' : 'AI 导师'}</div>
                <div class="oj-tutor-message-content ${message.role === 'assistant' ? 'markdown-body' : ''}">${content}${streaming ? '<span class="oj-stream-cursor" aria-hidden="true">▍</span>' : ''}</div>
            </div>`;
        }).join('');
    });

    const state = getTutorViewState(session, OJState.tutorActiveView);
    const composer = document.getElementById('ojTutorFollowup');
    const input = document.getElementById('ojTutorFollowupInput');
    const button = document.getElementById('ojTutorFollowupBtn');
    if (!composer || !input || !button) return;
    composer.hidden = !state.messages.some(message => message.role === 'assistant' && message.content.trim());
    if (input.value !== state.followUpDraft) input.value = state.followUpDraft;
    input.disabled = state.loading;
    button.disabled = state.loading;
    button.textContent = state.loading && state.followUpActive ? '回答中...' : '发送追问';
    input.placeholder = OJState.tutorActiveView === 'generate'
        ? '询问代码原理，或明确要求修改、补全、重写代码'
        : '输入你对本次回答不理解或想继续了解的地方';
}

function shouldUpdateGeneratedCode(question) {
    const text = question.trim();
    if (/^(请)?(解释|说明|分析|为什么|怎么|如何)/.test(text)
        && !/(帮我|直接|同时).{0,12}(修改|改一下|重写|修复|优化)/.test(text)) return false;
    return /^(请|帮我|麻烦|直接|重新|继续|再)?\s*(修改|改一下|改成|改为|重写|补全|完善|修复|优化|调整|替换)/
        .test(text)
        || /(请|帮我|麻烦|直接|重新|继续).{0,12}(修改|改一下|改成|改为|重写|补全|完善|修复|优化|调整|替换)/.test(text)
        || /(把|将).{0,24}(改成|改为|重写|修复|优化|调整|替换)/.test(text);
}

function updateTutorPanelMode() {
    const dockButton = document.getElementById('ojTutorDockBtn');
    const handle = document.getElementById('ojTutorDragHandle');
    if (dockButton) {
        dockButton.textContent = OJState.tutorFloating ? '停靠' : '浮动';
        dockButton.title = OJState.tutorFloating ? '停靠到编辑器右侧' : '切换为浮动面板';
    }
    if (handle) handle.title = OJState.tutorFloating ? '按住标题栏拖动' : '按住拖动为浮动面板';
}

function switchTutorView(view) {
    if (!['review', 'complexity', 'generate'].includes(view)) return;
    OJState.tutorActiveView = view;
    OJState.tutorStickBottom = true;
    renderTutorSession();
}

function renderTutorSession() {
    const session = getTutorSession();
    const problem = OJState.currentProblem;
    const question = document.getElementById('ojTutorQuestion');
    const answer = document.getElementById('ojTutorAnswer');
    const error = document.getElementById('ojTutorError');
    const askButton = document.getElementById('ojTutorAskBtn');
    const clearButton = document.getElementById('ojTutorClearBtn');
    if (!question || !answer || !error || !askButton || !clearButton) return;

    document.getElementById('ojTutorProblem').textContent = problem ? `#${problem.id} ${problem.title}` : '';
    document.querySelectorAll('[data-tutor-view]').forEach(button => {
        const active = button.dataset.tutorView === OJState.tutorActiveView;
        button.classList.toggle('active', active);
        button.setAttribute('aria-pressed', String(active));
    });
    document.querySelectorAll('[data-tutor-view-panel]').forEach(panel => {
        panel.hidden = panel.dataset.tutorViewPanel !== OJState.tutorActiveView;
    });
    document.querySelectorAll('[data-tutor-footer]').forEach(footer => {
        footer.hidden = footer.dataset.tutorFooter !== OJState.tutorActiveView;
    });

    question.value = session.question;
    const initialReviewLoading = session.loading && !session.followUpActive;
    answer.innerHTML = initialReviewLoading && !session.answer
        ? '<div class="oj-tool-empty">AI 正在评判你的代码...</div>'
        : renderMarkdownSafe(session.answer) + (initialReviewLoading ? '<span class="oj-stream-cursor" aria-hidden="true">▍</span>' : '');
    error.textContent = session.error;
    askButton.disabled = session.loading;
    askButton.textContent = initialReviewLoading ? '评判中...' : '评判当前代码';
    clearButton.disabled = session.loading;
    renderComplexitySession(session);
    renderAiGenSession(session);
    renderTutorConversation(session);
    updateTutorPanelMode();
    if (OJState.tutorStickBottom) {
        const body = document.querySelector('.oj-tutor-body');
        if (body) body.scrollTop = body.scrollHeight;
    }
}

function openTutorModal() {
    if (!window.AccessControl.requireLogin('使用 OJ AI 功能')) return;
    const modal = document.getElementById('ojTutorModal');
    if (!modal) return;
    renderTutorSession();
    modal.classList.add('active');
    modal.setAttribute('aria-hidden', 'false');
    document.getElementById('ojTutorBtn')?.setAttribute('aria-expanded', 'true');
    keepTutorPanelInViewport();
    requestAnimationFrame(() => OJState.editor?.refresh());
}

function closeTutorModal() {
    const modal = document.getElementById('ojTutorModal');
    if (!modal) return;
    const tutorButton = document.getElementById('ojTutorBtn');
    getTutorSession().question = document.getElementById('ojTutorQuestion').value;
    if (modal.contains(document.activeElement)) tutorButton?.focus({ preventScroll: true });
    modal.classList.remove('active');
    modal.setAttribute('aria-hidden', 'true');
    tutorButton?.setAttribute('aria-expanded', 'false');
    requestAnimationFrame(() => OJState.editor?.refresh());
}

function setTutorFloating(floating) {
    const panel = document.getElementById('ojTutorModal');
    if (!panel) return;
    if (floating) {
        const rect = panel.getBoundingClientRect();
        const width = Math.min(400, window.innerWidth - 24);
        const height = Math.min(640, window.innerHeight - 24);
        const left = Math.min(Math.max(rect.left || window.innerWidth - width - 24, 8), Math.max(8, window.innerWidth - width - 8));
        const top = Math.min(Math.max(rect.top || 64, 8), Math.max(8, window.innerHeight - height - 8));
        OJState.tutorFloating = true;
        panel.classList.remove('docked');
        panel.classList.add('floating');
        panel.style.width = `${width}px`;
        panel.style.height = `${height}px`;
        panel.style.left = `${left}px`;
        panel.style.top = `${top}px`;
        panel.style.right = 'auto';
        panel.style.bottom = 'auto';
    } else {
        OJState.tutorFloating = false;
        panel.classList.remove('floating');
        panel.classList.add('docked');
        ['left', 'top', 'right', 'bottom', 'width', 'height'].forEach(property => panel.style.removeProperty(property));
    }
    updateTutorPanelMode();
    keepTutorPanelInViewport();
    requestAnimationFrame(() => OJState.editor?.refresh());
}

function keepTutorPanelInViewport() {
    const panel = document.getElementById('ojTutorModal');
    if (!panel || !OJState.tutorFloating || !panel.classList.contains('active')) return;
    const rect = panel.getBoundingClientRect();
    const width = Math.min(rect.width, Math.max(240, window.innerWidth - 16));
    const height = Math.min(rect.height, Math.max(280, window.innerHeight - 16));
    panel.style.width = `${width}px`;
    panel.style.height = `${height}px`;
    const left = Math.min(Math.max(rect.left, 8), Math.max(8, window.innerWidth - width - 8));
    const top = Math.min(Math.max(rect.top, 8), Math.max(8, window.innerHeight - height - 8));
    panel.style.left = `${left}px`;
    panel.style.top = `${top}px`;
}

function initTutorPanelMovement() {
    const handle = document.getElementById('ojTutorDragHandle');
    const panel = document.getElementById('ojTutorModal');
    if (!handle || !panel) return;
    let drag = null;

    handle.addEventListener('pointerdown', event => {
        if (event.button !== 0 || event.target.closest('button, input, textarea, select') || !panel.classList.contains('active')) return;
        if (!OJState.tutorFloating) setTutorFloating(true);
        const rect = panel.getBoundingClientRect();
        drag = { pointerId: event.pointerId, offsetX: event.clientX - rect.left, offsetY: event.clientY - rect.top };
        handle.setPointerCapture(event.pointerId);
        event.preventDefault();
    });
    handle.addEventListener('pointermove', event => {
        if (!drag || drag.pointerId !== event.pointerId) return;
        const left = Math.min(Math.max(event.clientX - drag.offsetX, 8), Math.max(8, window.innerWidth - panel.offsetWidth - 8));
        const top = Math.min(Math.max(event.clientY - drag.offsetY, 8), Math.max(8, window.innerHeight - panel.offsetHeight - 8));
        panel.style.left = `${left}px`;
        panel.style.top = `${top}px`;
        event.preventDefault();
    });
    const stopDrag = event => {
        if (!drag || drag.pointerId !== event.pointerId) return;
        drag = null;
        if (handle.hasPointerCapture(event.pointerId)) handle.releasePointerCapture(event.pointerId);
    };
    handle.addEventListener('pointerup', stopDrag);
    handle.addEventListener('pointercancel', stopDrag);

    let resize = null;
    panel.querySelectorAll('[data-tutor-resize]').forEach(resizeHandle => {
        const direction = resizeHandle.getAttribute('data-tutor-resize');
        resizeHandle.addEventListener('pointerdown', event => {
            if (event.button !== 0 || !OJState.tutorFloating || !panel.classList.contains('active')) return;
            const rect = panel.getBoundingClientRect();
            resize = {
                pointerId: event.pointerId,
                direction,
                startX: event.clientX,
                startY: event.clientY,
                left: rect.left,
                top: rect.top,
                width: rect.width,
                height: rect.height,
                bodyCursor: document.body.style.cursor,
                bodyUserSelect: document.body.style.userSelect
            };
            resizeHandle.setPointerCapture(event.pointerId);
            document.body.style.cursor = direction === 'right' ? 'ew-resize' : direction === 'bottom' ? 'ns-resize' : 'nwse-resize';
            document.body.style.userSelect = 'none';
            event.preventDefault();
            event.stopPropagation();
        });
        resizeHandle.addEventListener('pointermove', event => {
            if (!resize || resize.pointerId !== event.pointerId) return;
            if (resize.direction === 'right' || resize.direction === 'corner') {
                const maxWidth = Math.max(240, window.innerWidth - resize.left - 8);
                const minWidth = Math.min(320, maxWidth);
                const width = Math.min(Math.max(resize.width + event.clientX - resize.startX, minWidth), maxWidth);
                panel.style.width = `${Math.round(width)}px`;
            }
            if (resize.direction === 'bottom' || resize.direction === 'corner') {
                const maxHeight = Math.max(280, window.innerHeight - resize.top - 8);
                const minHeight = Math.min(360, maxHeight);
                const height = Math.min(Math.max(resize.height + event.clientY - resize.startY, minHeight), maxHeight);
                panel.style.height = `${Math.round(height)}px`;
            }
            event.preventDefault();
        });
        const stopResize = event => {
            if (!resize || resize.pointerId !== event.pointerId) return;
            document.body.style.cursor = resize.bodyCursor;
            document.body.style.userSelect = resize.bodyUserSelect;
            resize = null;
            if (resizeHandle.hasPointerCapture(event.pointerId)) resizeHandle.releasePointerCapture(event.pointerId);
        };
        resizeHandle.addEventListener('pointerup', stopResize);
        resizeHandle.addEventListener('pointercancel', stopResize);
    });

    window.addEventListener('resize', keepTutorPanelInViewport);
}

async function askTutor() {
    if (!window.AccessControl.requireLogin('使用 OJ AI 功能')) return;
    const sessionKey = getTutorSessionKey();
    const session = getTutorSession();
    const code = OJState.editor.getValue();
    if (!code || !code.trim()) {
        session.error = '请先在编辑器中编写代码';
        renderTutorSession();
        return;
    }
    const problem = OJState.currentProblem;
    session.question = document.getElementById('ojTutorQuestion').value;
    session.answer = '';
    session.error = '';
    session.loading = true;
    OJState.tutorStickBottom = true;
    session.followUpActive = false;
    session.followUpDraft = '';
    const initialAnswer = { role: 'assistant', content: '', initial: true };
    session.messages = [
        { role: 'user', content: session.question.trim() || '请评判当前代码', initial: true },
        initialAnswer
    ];
    const renderer = createTutorStreamRenderer(sessionKey);
    renderTutorSession();
    try {
        const data = await requestProblemToolStream('/study/ai/tutor/stream', {
            problemId: problem && problem.databaseId ? problem.databaseId : null,
            code: code,
            language: OJState.currentLanguage,
            question: session.question.trim()
        }, delta => {
            session.answer += delta;
            initialAnswer.content = session.answer;
            renderer.schedule();
        });
        session.answer = String(data.content || session.answer).trim();
        initialAnswer.content = session.answer;
    } catch (e) {
        session.error = e.message;
    } finally {
        session.loading = false;
        session.followUpActive = false;
        renderer.flush();
    }
}

function renderComplexitySession(session) {
    const state = session.complexity;
    const button = document.getElementById('ojComplexityAnalyzeBtn');
    const container = document.getElementById('ojComplexityResult');
    const error = document.getElementById('ojComplexityError');
    if (!button || !container || !error) return;

    const initialLoading = state.loading && !state.followUpActive;
    const result = state.result || (state.streamText ? parseComplexityStreamText(state.streamText) : null);
    container.innerHTML = result
        ? renderComplexityResult(result, initialLoading)
            + (initialLoading ? '<span class="oj-stream-cursor" aria-hidden="true">▍</span>' : '')
        : initialLoading
            ? '<div class="oj-tool-empty">AI 正在分析复杂度...</div>'
            : state.error && !state.messages.length
                ? '<div class="oj-tool-empty">分析失败</div>'
                : '<div class="oj-tool-empty">点击下方按钮分析当前编辑器中的代码</div>';
    error.textContent = state.error;
    button.disabled = state.loading;
    button.textContent = initialLoading ? '分析中...' : '开始分析';
}

function parseComplexityStreamText(content) {
    const normalized = content.replace(/\r\n/g, '\n').replace(/\r/g, '\n').trim();
    const extractMetric = label => {
        const match = new RegExp(`^[ \\t]*(?:[#*]+[ \\t]*)?${label}[ \\t]*[：:][ \\t]*([^\\n]+)`, 'm').exec(normalized);
        return match ? match[1].replace(/^[*_\s]+|[*_\s]+$/g, '') : '';
    };
    const timeComplexity = extractMetric('时间复杂度');
    const spaceComplexity = extractMetric('空间复杂度');
    let suggestions = extractTutorMarkdownSection(normalized, '优化建议').trim();
    const riskCases = extractTutorMarkdownSection(normalized, '风险场景').split('\n')
        .map(line => line.trim().replace(/^([-*+]\s+|\d+[.、)]\s*)/, '').trim())
        .filter(Boolean);
    if (!timeComplexity && !spaceComplexity && !suggestions && !riskCases.length) {
        suggestions = normalized;
    }
    return { timeComplexity, spaceComplexity, suggestions, riskCases };
}

function renderComplexityResult(data, streaming = false) {
    const risks = Array.isArray(data.riskCases) ? data.riskCases : [];
    const suggestions = String(data.suggestions || '').trim();
    const emptySuggestions = streaming ? '正在生成优化建议...' : '未检测到需要补充的优化建议。';
    return `
        <div class="oj-complexity-metrics">
            <div class="oj-complexity-metric">
                <div class="oj-complexity-metric-label">时间复杂度</div>
                <div class="oj-complexity-metric-value time">${escapeHtml(data.timeComplexity || '--')}</div>
            </div>
            <div class="oj-complexity-metric">
                <div class="oj-complexity-metric-label">空间复杂度</div>
                <div class="oj-complexity-metric-value space">${escapeHtml(data.spaceComplexity || '--')}</div>
            </div>
        </div>
        <section class="oj-complexity-section">
            <h4 class="oj-complexity-section-title">优化建议</h4>
            <div class="oj-complexity-suggestions markdown-body">${suggestions ? renderMarkdownSafe(suggestions) : `<p>${emptySuggestions}</p>`}</div>
        </section>
        ${risks.length ? `<section class="oj-complexity-section oj-complexity-risks"><h4 class="oj-complexity-section-title">风险场景</h4><ul class="oj-complexity-risk-list">${risks.map(r => `<li>${escapeHtml(r)}</li>`).join('')}</ul></section>` : ''}
    `;
}

async function analyzeComplexity() {
    if (!window.AccessControl.requireLogin('使用 OJ AI 功能')) return;
    const sessionKey = getTutorSessionKey();
    const state = getTutorSession().complexity;
    const code = OJState.editor.getValue();
    if (!code || !code.trim()) {
        state.error = '请先在编辑器中编写代码';
        renderTutorSession();
        return;
    }
    const problem = OJState.currentProblem;
    state.result = null;
    state.streamText = '';
    state.error = '';
    state.loading = true;
    OJState.tutorStickBottom = true;
    state.followUpActive = false;
    state.followUpDraft = '';
    const initialAnswer = { role: 'assistant', content: '', initial: true };
    state.messages = [
        { role: 'user', content: '请分析当前代码的复杂度', initial: true },
        initialAnswer
    ];
    const renderer = createTutorStreamRenderer(sessionKey);
    renderTutorSession();
    try {
        state.result = await requestProblemToolStream('/study/ai/complexity/stream', {
            problemId: problem && problem.databaseId ? problem.databaseId : null,
            code: code,
            language: OJState.currentLanguage
        }, delta => {
            state.streamText += delta;
            initialAnswer.content = state.streamText;
            renderer.schedule();
        });
    } catch (e) {
        state.error = e.message;
    } finally {
        state.loading = false;
        state.followUpActive = false;
        renderer.flush();
    }
}

// ==================== AI 生成代码 ====================
function parseAiGenerationStream(content) {
    const normalized = content.replace(/\r\n/g, '\n').replace(/\r/g, '\n');
    const explanation = extractTutorMarkdownSection(normalized, '思路说明').trim();
    const complexity = extractTutorMarkdownSection(normalized, '复杂度').trim();
    const heading = /^[ \t]*#{1,6}[ \t]*完整代码[ \t]*$/m.exec(normalized);
    const codeSection = heading ? normalized.slice(heading.index + heading[0].length) : '';
    const fenceStart = codeSection.indexOf('```');
    const codeStart = fenceStart < 0 ? -1 : codeSection.indexOf('\n', fenceStart);
    let code = '';
    if (codeStart >= 0) {
        const codeContent = codeSection.slice(codeStart + 1);
        const fenceEnd = codeContent.indexOf('```');
        code = fenceEnd < 0 ? codeContent : codeContent.slice(0, fenceEnd);
    }
    return { explanation, complexity, code };
}

function renderAiGenSession(session) {
    const state = session.generation;
    const button = document.getElementById('ojAiGenRunBtn');
    const resultBox = document.getElementById('ojAiGenResult');
    const error = document.getElementById('ojAiGenError');
    const applyBtn = document.getElementById('ojAiGenApplyBtn');
    const modeSelect = document.getElementById('ojAiGenMode');
    const descriptionInput = document.getElementById('ojAiGenDescription');
    if (!button || !resultBox || !error || !applyBtn || !modeSelect || !descriptionInput) return;

    modeSelect.value = state.mode;
    descriptionInput.value = state.description;
    const initialLoading = state.loading && !state.followUpActive;
    const partial = !state.code && state.streamText ? parseAiGenerationStream(state.streamText) : null;
    const displayState = partial ? { ...state, ...partial } : state;
    const hasContent = displayState.explanation || displayState.complexity || displayState.code;
    resultBox.innerHTML = hasContent
        ? renderAiGenResult(displayState)
            + (initialLoading ? '<span class="oj-stream-cursor" aria-hidden="true">▍</span>' : '')
        : initialLoading
            ? '<div class="oj-tool-empty">AI 正在生成代码，请稍候...</div>'
            : state.error
                ? '<div class="oj-tool-empty">生成失败</div>'
                : '';
    error.textContent = state.error;
    applyBtn.disabled = state.loading || !state.code;
    button.disabled = state.loading;
    button.textContent = initialLoading ? '生成中...' : '开始生成';
}

function renderAiGenResult(state) {
    const explanation = state.explanation
        ? `<div class="oj-ai-gen-explanation markdown-body">${renderMarkdownSafe(state.explanation)}</div>`
        : '';
    const complexity = state.complexity
        ? `<div class="oj-ai-gen-complexity">复杂度：${escapeHtml(state.complexity)}</div>`
        : '';
    const codeBlock = state.code
        ? `<pre class="oj-ai-gen-code">${escapeHtml(state.code)}</pre>`
        : '';
    return explanation + complexity + codeBlock;
}

async function generateAiCode() {
    if (!window.AccessControl.requireLogin('使用 OJ AI 功能')) return;
    const sessionKey = getTutorSessionKey();
    const state = getTutorSession().generation;
    state.mode = document.getElementById('ojAiGenMode').value;
    state.description = document.getElementById('ojAiGenDescription').value;
    const description = state.description.trim();
    const problem = OJState.currentProblem;
    const problemId = problem && problem.databaseId ? problem.databaseId : null;

    if (!problemId && !description) {
        state.error = '请先打开一道题目，或填写需求描述';
        renderTutorSession();
        return;
    }
    state.code = '';
    state.explanation = '';
    state.complexity = '';
    state.streamText = '';
    state.error = '';
    state.loading = true;
    OJState.tutorStickBottom = true;
    state.followUpActive = false;
    state.followUpDraft = '';
    const initialAnswer = { role: 'assistant', content: '', initial: true };
    state.messages = [
        { role: 'user', content: description || (state.mode === 'complete' ? '请补全当前代码' : '请生成当前题目的完整代码'), initial: true },
        initialAnswer
    ];
    const renderer = createTutorStreamRenderer(sessionKey);
    renderTutorSession();
    try {
        const data = await requestProblemToolStream('/ai/code/generate/stream', {
            problemId: problemId,
            language: OJState.currentLanguage,
            description: description,
            currentCode: OJState.editor.getValue(),
            mode: description ? 'describe' : state.mode
        }, delta => {
            state.streamText += delta;
            initialAnswer.content = state.streamText;
            renderer.schedule();
        });
        state.code = data.code || '';
        state.explanation = data.explanation || '';
        state.complexity = data.complexity || '';
    } catch (e) {
        state.error = e.message;
    } finally {
        state.loading = false;
        state.followUpActive = false;
        renderer.flush();
    }
}

async function sendTutorFollowUp() {
    if (!window.AccessControl.requireLogin('使用 OJ AI 功能')) return;
    const input = document.getElementById('ojTutorFollowupInput');
    if (!input) return;
    const followUp = input.value.trim();
    if (!followUp) {
        showToast('请输入追问内容');
        input.focus();
        return;
    }

    const sessionKey = getTutorSessionKey();
    const session = getTutorSession();
    const view = OJState.tutorActiveView;
    const state = getTutorViewState(session, view);
    if (state.loading || !state.messages.length) return;
    const history = buildTutorHistory(state.messages);
    if (!history.some(message => message.role === 'assistant')) {
        showToast('请先获得 AI 回答后再追问');
        return;
    }

    const problem = OJState.currentProblem;
    const problemId = problem && problem.databaseId ? problem.databaseId : null;
    const language = OJState.currentLanguage;
    const updateCode = view === 'generate' && shouldUpdateGeneratedCode(followUp);
    let path;
    let body;
    if (view === 'generate') {
        path = '/ai/code/generate/stream';
        body = {
            problemId,
            language,
            description: state.description.trim(),
            currentCode: state.code || OJState.editor.getValue(),
            mode: state.mode,
            followUp,
            history,
            updateCode
        };
    } else {
        const code = OJState.editor.getValue();
        if (!code || !code.trim()) {
            state.error = '请先在编辑器中编写代码';
            renderTutorSession();
            return;
        }
        path = view === 'complexity' ? '/study/ai/complexity/stream' : '/study/ai/tutor/stream';
        body = { problemId, code, language, followUp, history };
        if (view === 'review') body.question = session.question.trim();
    }

    state.error = '';
    state.loading = true;
    state.followUpActive = true;
    OJState.tutorStickBottom = true;
    state.followUpDraft = '';
    const assistantMessage = { role: 'assistant', content: '' };
    state.messages.push({ role: 'user', content: followUp }, assistantMessage);
    const renderer = createTutorStreamRenderer(sessionKey);
    renderTutorSession();
    try {
        const data = await requestProblemToolStream(path, body, delta => {
            assistantMessage.content += delta;
            renderer.schedule();
        });
        if (view === 'generate' && updateCode) {
            if (!data.code) throw new Error('AI 未返回完整代码，当前代码保持不变');
            state.code = String(data.code);
            state.explanation = String(data.explanation || '');
            state.complexity = String(data.complexity || '');
            state.streamText = assistantMessage.content;
        } else {
            assistantMessage.content = String(data.content || assistantMessage.content).trim();
        }
    } catch (e) {
        state.error = e.message;
    } finally {
        state.loading = false;
        state.followUpActive = false;
        renderer.flush();
    }
}

function applyAiGeneratedCode() {
    const state = getTutorSession().generation;
    if (state.loading) {
        showToast('请等待代码完整生成');
        return;
    }
    if (!state.code) {
        showToast(state.error || '还没有生成代码');
        return;
    }
    applyCodeToEditor(state.code);
    closeTutorModal();
    showToast('AI 代码已插入编辑器');
}

function openAiTransformModal() {
    if (!window.AccessControl.requireLogin('使用 OJ AI 功能')) return;
    const problem = OJState.currentProblem;
    document.getElementById('ojAiTransformProblem').textContent = problem
        ? `#${problem.id} ${problem.title}`
        : '当前编辑器代码';
    document.getElementById('ojAiTransformError').textContent = '';
    document.getElementById('ojAiTransformResult').innerHTML = '';
    document.getElementById('ojAiTransformApplyBtn').disabled = true;
    const targetSelect = document.getElementById('ojAiTransformTargetLang');
    if (targetSelect) targetSelect.value = OJState.currentLanguage;
    OJState.aiTransformedCode = '';
    document.getElementById('ojAiTransformModal').classList.add('active');
    document.getElementById('ojAiTransformModal').setAttribute('aria-hidden', 'false');
}

function closeAiTransformModal() {
    const modal = document.getElementById('ojAiTransformModal');
    if (!modal) return;
    modal.classList.remove('active');
    modal.setAttribute('aria-hidden', 'true');
}

async function runAiTransform() {
    if (!window.AccessControl.requireLogin('使用 OJ AI 功能')) return;
    const button = document.getElementById('ojAiTransformRunBtn');
    const resultBox = document.getElementById('ojAiTransformResult');
    const error = document.getElementById('ojAiTransformError');
    const applyBtn = document.getElementById('ojAiTransformApplyBtn');
    const code = OJState.editor.getValue();
    if (!code || !code.trim()) {
        error.textContent = '请先在编辑器中编写代码';
        return;
    }
    const mode = document.getElementById('ojAiTransformMode').value;
    const toLanguage = document.getElementById('ojAiTransformTargetLang').value;
    const style = document.getElementById('ojAiTransformStyle').value;
    button.disabled = true;
    button.textContent = '处理中...';
    error.textContent = '';
    applyBtn.disabled = true;
    resultBox.innerHTML = '<div class="oj-tool-empty">AI 正在处理代码，请稍候...</div>';
    try {
        const result = await requestProblemTool('/ai/code/transform', {
            method: 'POST',
            body: {
                code: code,
                fromLanguage: OJState.currentLanguage,
                toLanguage: toLanguage,
                mode: mode,
                style: style
            }
        });
        const data = result.data || {};
        OJState.aiTransformedCode = data.code || '';
        OJState.aiTransformTarget = mode === 'translate' ? (data.toLanguage || toLanguage) : OJState.currentLanguage;
        applyBtn.disabled = !OJState.aiTransformedCode;
        const notes = data.notes ? `<div style="margin-bottom:8px;">${renderMarkdownSafe(data.notes)}</div>` : '';
        const codeBlock = data.code
            ? `<pre style="background:#1e1e1e;border:1px solid #3c3c3c;border-radius:8px;padding:12px;overflow:auto;font-family:'Fira Code',monospace;font-size:12.5px;line-height:1.6;white-space:pre;">${escapeHtml(data.code)}</pre>`
            : '';
        resultBox.innerHTML = notes + codeBlock;
    } catch (e) {
        resultBox.innerHTML = '';
        error.textContent = e.message;
    } finally {
        button.disabled = false;
        button.textContent = '开始处理';
    }
}

function applyAiTransformedCode() {
    const code = OJState.aiTransformedCode;
    if (!code) {
        showToast('还没有处理结果');
        return;
    }
    applyCodeToEditor(code, OJState.aiTransformTarget);
    closeAiTransformModal();
    showToast('已替换编辑器代码');
}

// 将 AI 生成的代码写入编辑器；语言变化时同步语言选择器
function applyCodeToEditor(code, language) {
    if (!OJState.editor || !code) return;
    if (language && language !== OJState.currentLanguage && LANGUAGE_CONFIG[language]) {
        OJState.currentLanguage = language;
        OJState.editor.setOption('mode', LANGUAGE_CONFIG[language].mode);
        if (OJState.fullscreenEditor) OJState.fullscreenEditor.setOption('mode', LANGUAGE_CONFIG[language].mode);
        const mainSelect = document.getElementById('ojLangSelect');
        if (mainSelect && mainSelect.value !== language) mainSelect.value = language;
        const fsSelect = document.getElementById('ojFullscreenLangSelect');
        if (fsSelect && fsSelect.value !== language) fsSelect.value = language;
    }
    OJState.editor.setValue(code);
    if (OJState.fullscreenEditor) OJState.fullscreenEditor.setValue(code);
    if (OJState.currentProblem) saveDraft(OJState.currentProblem, OJState.currentLanguage, code);
}

// 切换题目
function switchToProblem(direction) {
    const currentIndex = OJState.problems.findIndex(p => p.id === OJState.currentProblemId);
    const newIndex = currentIndex + direction;
    if (newIndex >= 0 && newIndex < OJState.problems.length) {
        selectProblem(OJState.problems[newIndex]);
        window.scrollTo(0, 0);
    }
}

// 在当前前后导航的题目列表中随机切换，避免重复当前题
function switchToRandomProblem() {
    if (OJState.problems.length < 2) return;
    const currentIndex = OJState.problems.findIndex(p => p.id === OJState.currentProblemId);
    let newIndex;
    do {
        newIndex = Math.floor(Math.random() * OJState.problems.length);
    } while (newIndex === currentIndex);
    selectProblem(OJState.problems[newIndex]);
    window.scrollTo(0, 0);
}

// 格式化代码
function formatCode(isFullscreen = false) {
    const editor = isFullscreen ? OJState.fullscreenEditor : OJState.editor;
    let code = editor.getValue();

    if (OJState.currentLanguage === 'java' || OJState.currentLanguage === 'c') {
        code = code.replace(/\s+/g, ' ');
        code = code.replace(/\s*{\s*/g, ' {\n    ');
        code = code.replace(/\s*}\s*/g, '\n}\n');
        code = code.replace(/;\s*/g, ';\n');
    } else if (OJState.currentLanguage === 'python') {
        // Python 格式化（简单缩进）
        code = code.replace(/\n\s*\n/g, '\n\n');
    }

    editor.setValue(code);
    showToast('代码已格式化');
}

// 复制代码
function copyCode() {
    const code = OJState.editor.getValue();
    navigator.clipboard.writeText(code).then(() => showToast('代码已复制')).catch(() => showToast('复制失败'));
}

// 复制全屏代码
function copyFullscreenCode() {
    const code = OJState.fullscreenEditor.getValue();
    navigator.clipboard.writeText(code).then(() => showToast('代码已复制')).catch(() => showToast('复制失败'));
}

// 切换浏览器原生全屏，效果与 F11 一致
async function toggleBrowserFullscreen() {
    try {
        if (document.fullscreenElement) {
            await document.exitFullscreen();
        } else if (document.documentElement.requestFullscreen) {
            await document.documentElement.requestFullscreen();
        } else {
            showToast('当前浏览器不支持全屏模式，请使用 F11');
        }
    } catch (error) {
        console.error('浏览器全屏切换失败:', error);
        showToast('浏览器拒绝了全屏请求，请使用 F11');
    }
}

function updateBrowserFullscreenButton() {
    const button = document.getElementById('ojFullscreenBtn');
    if (!button) return;
    const isBrowserFullscreen = Boolean(document.fullscreenElement);
    const label = isBrowserFullscreen ? '退出浏览器全屏（Esc）' : '进入浏览器全屏（F11 同效）';
    button.title = label;
    button.setAttribute('aria-label', label);
    button.setAttribute('aria-pressed', String(isBrowserFullscreen));
    if (OJState.editor) OJState.editor.refresh();
    if (OJState.fullscreenEditor) OJState.fullscreenEditor.refresh();
}

// 进入全屏
function enterFullscreen() {
    const overlay = document.getElementById('ojFullscreenOverlay');
    const currentCode = OJState.editor.getValue();
    OJState.fullscreenEditor.setValue(currentCode);
    overlay.classList.add('active');
    OJState.isFullscreen = true;
    document.body.style.overflow = 'hidden';
    let savedFontSize = 14;
    try { savedFontSize = Number(localStorage.getItem(FONT_SIZE_KEY)) || 14; } catch (e) { savedFontSize = 14; }
    OJState.fullscreenEditor.refresh();
    applyFontSize(savedFontSize);
}

// 退出全屏
function exitFullscreen() {
    const overlay = document.getElementById('ojFullscreenOverlay');
    OJState.editor.setValue(OJState.fullscreenEditor.getValue());
    overlay.classList.remove('active');
    OJState.isFullscreen = false;
    document.body.style.overflow = '';
}

// 运行代码（调用后端真实接口）
async function runCode() {
    if (!window.AccessControl.requireLogin('运行代码')) return;
    if (OJState.isRunning) return;
    if (OJState.currentProblem && OJState.currentProblem.locked) {
        displayRunResult({ status: 'error', message: '请先解锁此会员题目，再运行代码' });
        return;
    }
    const code = OJState.editor.getValue();
    const lang = OJState.currentLanguage;
    const input = document.getElementById('ojCustomInput').value;

    if (!code.trim()) {
        displayRunResult({ status: 'error', message: '代码不能为空' });
        return;
    }

    if (!OJState.currentProblem) {
        displayRunResult({ status: 'error', message: '请先选择一道题目' });
        return;
    }

    OJState.isRunning = true;
    const runBtn = document.getElementById('ojRunBtn');
    runBtn.disabled = true;
    runBtn.innerHTML = '<span class="oj-spinner" style="display:inline-block;width:12px;height:12px;border:2px solid #3c3c3c;border-top-color: #4ec9b0;border-radius:50%;animation:spin 0.8s linear infinite;vertical-align:middle;"></span> 运行中...';

    document.getElementById('ojResultBody').innerHTML = `
        <div style="display: flex; flex-direction: column; align-items: center; justify-content: center; height: 100%; color: #858585;">
            <div class="oj-spinner" style="width: 25px; height: 25px; border: 2px solid #3c3c3c; border-top-color: #4ec9b0; border-radius: 50%; animation: spin 0.8s linear infinite; margin-bottom: 8px;"></div>
            <span>正在编译运行...</span>
        </div>
    `;

    try {
        const curUser = getCurrentUser();
        const response = await fetch(`${API_BASE}/submissions/run`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'X-User-Id': String(curUser.id) },
            credentials: 'include',
            body: JSON.stringify({
                problemId: OJState.currentProblem.databaseId || OJState.currentProblem.id,
                code: code,
                language: lang,
                input: input
            })
        });

        const data = await response.json();
        
        if (data.success) {
            const statusMap = {
                'SUCCESS': 'success',
                'CE': 'ce',
                'RE': 'error',
                'TLE': 'error'
            };
            const displayStatus = statusMap[data.status] || 'error';
            
            let result = {
                status: displayStatus,
                output: data.output || '',
                time: data.runtime || 0,
                memory: data.memory || 0
            };
            
            if (data.compileError) {
                result.message = data.compileError;
            } else if (data.error) {
                result.message = data.error;
            }
            
            displayRunResult(result);
        } else {
            displayRunResult({ status: 'error', message: data.message || '运行失败' });
        }
    } catch (error) {
        displayRunResult({ status: 'error', message: '无法连接到服务器: ' + error.message });
    } finally {
        OJState.isRunning = false;
        runBtn.disabled = !!(OJState.currentProblem && OJState.currentProblem.locked);
        runBtn.innerHTML = '<span>▶</span> 运行';
    }
}

// 提交代码（调用后端真实接口 + 轮询判题结果）
async function submitCode() {
    if (!window.AccessControl.requireLogin('提交代码')) return;
    if (OJState.isSubmitting) return;
    if (OJState.currentProblem && OJState.currentProblem.locked) {
        displayJudgeResult({ status: 'ce', message: '请先解锁此会员题目，再提交代码', results: [], passedCount: 0, totalCount: 0 });
        return;
    }
    const code = OJState.editor.getValue();
    const lang = OJState.currentLanguage;

    if (!code.trim()) {
        displayJudgeResult({ status: 'ce', message: '代码不能为空', results: [], passedCount: 0, totalCount: 0 });
        return;
    }

    if (!OJState.currentProblem) {
        displayJudgeResult({ status: 'ce', message: '请先选择一道题目', results: [], passedCount: 0, totalCount: 0 });
        return;
    }

    OJState.isSubmitting = true;
    const submitBtn = document.getElementById('ojSubmitBtn');
    submitBtn.disabled = true;
    submitBtn.innerHTML = '<span class="oj-spinner" style="display:inline-block;width:12px;height:12px;border:2px solid #3c3c3c;border-top-color: #4ec9b0;border-radius:50%;animation:spin 0.8s linear infinite;vertical-align:middle;"></span> 提交中...';

    document.getElementById('ojResultBody').innerHTML = `
        <div style="display: flex; flex-direction: column; align-items: center; justify-content: center; height: 100%; color: #858585;">
            <div class="oj-spinner" style="width: 25px; height: 25px; border: 2px solid #3c3c3c; border-top-color: #4ec9b0; border-radius: 50%; animation: spin 0.8s linear infinite; margin-bottom: 8px;"></div>
            <span>正在提交代码...</span>
        </div>
    `;

    try {
        // 1. 提交代码
        const curUser = getCurrentUser();
        const submitResponse = await fetch(`${API_BASE}/submissions`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'X-User-Id': String(curUser.id) },
            credentials: 'include',
            body: JSON.stringify({
                problemId: OJState.currentProblem.databaseId || OJState.currentProblem.id,
                code: code,
                language: lang,
                userId: curUser.id,
                username: curUser.username
            })
        });

        const submitData = await submitResponse.json();
        
        if (!submitData.success) {
            displayJudgeResult({ status: 'ce', message: submitData.message || '提交失败', results: [], passedCount: 0, totalCount: 0 });
            OJState.isSubmitting = false;
            submitBtn.disabled = !!(OJState.currentProblem && OJState.currentProblem.locked);
            submitBtn.innerHTML = '<span>📤</span> 提交';
            return;
        }

        const submissionId = submitData.submissionId;
        
        // 2. 轮询判题结果
        document.getElementById('ojResultBody').innerHTML = `
            <div style="display: flex; flex-direction: column; align-items: center; justify-content: center; height: 100%; color: #858585;">
                <div class="oj-spinner" style="width: 25px; height: 25px; border: 2px solid #3c3c3c; border-top-color: #4ec9b0; border-radius: 50%; animation: spin 0.8s linear infinite; margin-bottom: 8px;"></div>
                <span>判题中...</span>
            </div>
        `;

        const maxPollCount = 30; // 最多轮询30次
        let pollCount = 0;
        
        while (pollCount < maxPollCount) {
            await new Promise(resolve => setTimeout(resolve, 500)); // 等待500ms
            
            const detailResponse = await fetch(`${API_BASE}/submissions/${submissionId}`, {
                credentials: 'include',
                headers: { 'X-User-Id': String(curUser.id) }
            });
            const detailData = await detailResponse.json();
            
            if (detailData.success && detailData.submission) {
                const submission = detailData.submission;
                const status = submission.status;
                
                if (status !== 'PENDING' && status !== 'JUDGING') {
                    // 判题完成
                    const statusMap = {
                        'AC': 'accepted',
                        'WA': 'wa',
                        'CE': 'ce',
                        'RE': 're',
                        'TLE': 'tle',
                        'MLE': 'tle'
                    };
                    
                    const displayStatus = statusMap[status] || 'wa';
                    const judgeLog = submission.judgeLog || '';
                    const errorMessage = submission.errorMessage || '';
                    
                    // 解析判题日志获取通过用例数
                    let passedCount = 0;
                    let totalCount = 0;
                    const logLines = judgeLog.split('\n').filter(l => l.trim());
                    totalCount = logLines.length;
                    passedCount = (judgeLog.match(/通过/g) || []).length;
                    
                    const result = {
                        status: displayStatus,
                        results: [],
                        passedCount: passedCount,
                        totalCount: totalCount || 1,
                        time: submission.runtime || 0,
                        memory: submission.memory || 0,
                        message: errorMessage || judgeLog
                    };
                    
                    displayJudgeResult(result);
                    break;
                }
            }
            
            pollCount++;
        }
        
        if (pollCount >= maxPollCount) {
            displayJudgeResult({ status: 'wa', message: '判题超时，请稍后查看结果', results: [], passedCount: 0, totalCount: 0 });
        }
    } catch (error) {
        displayJudgeResult({ status: 'ce', message: '无法连接到服务器: ' + error.message, results: [], passedCount: 0, totalCount: 0 });
    } finally {
        OJState.isSubmitting = false;
        submitBtn.disabled = !!(OJState.currentProblem && OJState.currentProblem.locked);
        submitBtn.innerHTML = '<span>📤</span> 提交';
    }
}

// 显示运行结果
function displayRunResult(result) {
    const body = document.getElementById('ojResultBody');
    const ok = result.status === 'success';
    const color = ok ? '#4ec9b0' : '#f14c4c';

    if (result.status === 'success') {
        body.innerHTML = `
            <div style="width: 100%; padding: 4px 0;">
                <div style="font-size: 14px; font-weight: 600; color: ${color}; margin-bottom: 10px;">✅ 运行成功</div>
                <div style="background: #2d2d30; padding: 10px; border-radius: 4px; margin-bottom: 10px;">
                    <div style="color: #858585; font-size: 11px; margin-bottom: 4px;">运行输出</div>
                    <div style="color: #d4d4d4;">${escapeHtml(String(result.output || ''))}</div>
                </div>
                <div style="color: #858585; font-size: 11px;">耗时: <strong style="color: #d4d4d4;">${result.time}ms</strong> | 内存: <strong style="color: #d4d4d4;">${result.memory}KB</strong></div>
            </div>
        `;
    } else {
        body.innerHTML = `
            <div style="width: 100%; padding: 4px 0;">
                <div style="font-size: 14px; font-weight: 600; color: ${color}; margin-bottom: 10px;">❌ ${result.status === 'ce' ? '编译错误' : '运行错误'}</div>
                <div style="background: rgba(239, 68, 68, 0.1); border: 1px solid rgba(239, 68, 68, 0.2); padding: 10px; border-radius: 4px; color: #f14c4c; font-size: 12px; white-space: pre-wrap;">${escapeHtml(result.message || '未知错误')}</div>
            </div>
        `;
    }
}

// 显示判题结果
function displayJudgeResult(result) {
    const body = document.getElementById('ojResultBody');

    const statusConfig = {
        'accepted': { icon: '✅', label: '通过', color: '#4ec9b0' },
        'wa': { icon: '❌', label: '答案错误', color: '#f14c4c' },
        'ce': { icon: '⚠️', label: '编译失败', color: '#cca700' },
        're': { icon: '⚠️', label: '运行崩溃', color: '#cca700' },
        'tle': { icon: '⏱️', label: '超时', color: '#cca700' }
    };

    const config = statusConfig[result.status] || { icon: '❌', label: '错误', color: '#f14c4c' };

    let html = `
        <div style="width: 100%;">
            <div style="display: flex; align-items: center; gap: 10px; padding: 10px; background: #2d2d30; border-left: 3px solid ${config.color}; border-radius: 4px; margin-bottom: 12px;">
                <span style="font-size: 18px;">${config.icon}</span>
                <div>
                    <div style="font-weight: 600; color: ${config.color}; font-size: 13px;">${config.label}</div>
                    <div style="font-size: 11px; color: #858585; margin-top: 2px;">
                        通过 ${result.passedCount}/${result.totalCount} 个测试用例 | 耗时: ${result.time}ms | 内存: ${result.memory}KB
                    </div>
                </div>
            </div>
    `;

    if (result.results && result.results.length > 0) {
        html += '<div style="margin-bottom: 12px;">';
        const progress = result.totalCount > 0 ? (result.passedCount / result.totalCount) * 100 : 0;
        html += `
            <div style="margin-bottom: 10px;">
                <div style="display: flex; justify-content: space-between; font-size: 11px; margin-bottom: 4px;">
                    <span style="color: #858585;">进度</span>
                    <span style="color: #d4d4d4;">${result.passedCount}/${result.totalCount}</span>
                </div>
                <div style="height: 6px; background: #2d2d30; border-radius: 3px; overflow: hidden;">
                    <div style="height: 100%; width: ${progress}%; background: ${config.color}; transition: width 0.3s;"></div>
                </div>
            </div>
        `;

        result.results.forEach(tc => {
            const passed = tc.status === 'passed';
            html += `
                <div style="display: flex; align-items: center; gap: 10px; padding: 8px 10px; background: #252526; border-radius: 4px; margin-bottom: 4px; font-size: 12px;">
                    <span style="color: ${passed ? '#4ec9b0' : '#f14c4c'}; font-weight: 600;">${passed ? '✓' : '✗'}</span>
                    <span>测试用例 #${tc.index}</span>
                    <span style="margin-left: auto; color: #858585; font-size: 11px;">${tc.time}ms | ${tc.memory}KB</span>
                </div>
            `;
        });
        html += '</div>';
    }

    if (result.message) {
        html += `<div style="background: rgba(239, 68, 68, 0.1); border: 1px solid rgba(239, 68, 68, 0.2); padding: 10px; border-radius: 4px; color: #f14c4c; font-size: 12px; white-space: pre-wrap;">${escapeHtml(result.message)}</div>`;
    }

    html += '</div>';
    body.innerHTML = html;
}

// 显示提示
function showToast(message) {
    const toast = document.createElement('div');
    toast.style.cssText = `
        position: fixed; bottom: 20px; left: 50%;
        transform: translateX(-50%);
        background: #252526; border: 1px solid #667eea;
        color: #e2e8f0; padding: 12px 24px;
        border-radius: 8px; z-index: 10000;
        font-size: 13px; box-shadow: 0 4px 12px rgba(0,0,0,0.3);
        transition: opacity 0.3s;
    `;
    toast.textContent = message;
    document.body.appendChild(toast);

    setTimeout(() => {
        toast.style.opacity = '0';
        setTimeout(() => toast.remove(), 300);
    }, 2000);
}

// 成长中心通用请求：题单/收藏/举报使用 R 返回体，版本接口使用 {success,data}
async function requestProblemTool(path, options = {}) {
    const curUser = getCurrentUser();
    const headers = { 'X-User-Id': String(curUser.id) };
    if (options.body) headers['Content-Type'] = 'application/json';
    const response = await fetch(`${API_BASE}${path}`, {
        method: options.method || 'GET',
        credentials: 'include',
        headers,
        body: options.body ? JSON.stringify(options.body) : undefined
    });
    const result = await response.json().catch(() => ({}));
    if (!response.ok || !result.success) {
        throw new Error(result.message || (response.status === 401 ? '请先登录后再操作' : `请求失败（${response.status}）`));
    }
    return result;
}

async function requestProblemToolStream(path, body, onDelta) {
    const curUser = getCurrentUser();
    const response = await fetch(`${API_BASE}${path}`, {
        method: 'POST',
        credentials: 'include',
        headers: {
            'X-User-Id': String(curUser.id),
            'Content-Type': 'application/json',
            'Accept': 'text/event-stream'
        },
        body: JSON.stringify(body)
    });
    const contentType = response.headers.get('content-type') || '';
    if (!response.ok || !contentType.includes('text/event-stream')) {
        const result = await response.json().catch(() => ({}));
        throw new Error(result.message || result.error
            || (response.status === 401 ? '请先登录后再操作' : `请求失败（${response.status}）`));
    }
    if (!response.body) throw new Error('当前浏览器不支持流式响应');

    const reader = response.body.getReader();
    const decoder = new TextDecoder('utf-8');
    let buffer = '';
    let completed = false;
    let finalData = {};
    const consumeLine = rawLine => {
        const line = rawLine.replace(/\r$/, '');
        if (!line.startsWith('data:')) return;
        const data = line.slice(5).trim();
        if (!data) return;
        let event;
        try { event = JSON.parse(data); } catch (e) { return; }
        if (event.error) throw new Error(event.error);
        if (event.done) {
            completed = true;
            finalData = event.data || {};
            return;
        }
        if (typeof event.d === 'string') onDelta(event.d);
    };

    try {
        while (true) {
            const { done, value } = await reader.read();
            if (done) break;
            buffer += decoder.decode(value, { stream: true });
            let newlineIndex;
            while ((newlineIndex = buffer.indexOf('\n')) >= 0) {
                const line = buffer.slice(0, newlineIndex);
                buffer = buffer.slice(newlineIndex + 1);
                consumeLine(line);
            }
        }
        buffer += decoder.decode();
        if (buffer.trim()) consumeLine(buffer);
    } catch (error) {
        await reader.cancel().catch(() => {});
        throw error;
    }
    if (!completed) throw new Error('AI 响应中断，请重新生成');
    return finalData;
}

function createTutorStreamRenderer(sessionKey) {
    let timer = null;
    const flush = () => {
        timer = null;
        if (getTutorSessionKey() !== sessionKey) return;
        renderTutorSession();
    };
    return {
        schedule() {
            if (timer === null) timer = setTimeout(flush, 50);
        },
        flush() {
            if (timer !== null) clearTimeout(timer);
            flush();
        }
    };
}

function extractTutorMarkdownSection(content, title) {
    const heading = new RegExp(`^[ \\t]*#{1,6}[ \\t]*${title}[ \\t]*$`, 'm').exec(content);
    if (!heading) return '';
    const rest = content.slice(heading.index + heading[0].length).replace(/^\n/, '');
    const next = /^[ \t]*#{1,6}[ \t]+[^\n]+$/m.exec(rest);
    return next ? rest.slice(0, next.index) : rest;
}

function currentDatabaseProblemId() {
    return OJState.currentProblem && OJState.currentProblem.databaseId;
}

function updateProblemTools(problem) {
    const supported = !!(problem && problem.databaseId);
    OJState.favoriteRequestId++;
    OJState.favoriteLoaded = false;
    OJState.favoriteBusy = false;
    OJState.favorited = false;
    const reportBtn = document.getElementById('ojReportBtn');
    const historyBtn = document.getElementById('ojHistoryBtn');
    const submissionHistoryBtn = document.getElementById('ojSubmissionHistoryBtn');
    if (reportBtn) reportBtn.disabled = !supported;
    if (historyBtn) historyBtn.disabled = !supported;
    if (submissionHistoryBtn) submissionHistoryBtn.disabled = !supported;
    OJState.submissionTimeline = [];
    updateFavoriteButton();
}

function updateFavoriteButton() {
    const button = document.getElementById('ojFavoriteBtn');
    const icon = document.getElementById('ojFavoriteIcon');
    if (!button || !icon) return;
    const supported = !!currentDatabaseProblemId();
    button.disabled = !supported || OJState.favoriteBusy;
    button.classList.toggle('oj-favorite-active', OJState.favoriteLoaded && OJState.favorited);
    button.setAttribute('aria-pressed', String(OJState.favoriteLoaded && OJState.favorited));
    if (!supported) {
        icon.textContent = '☆';
        button.title = '离线题目暂不支持收藏';
    } else if (OJState.favoriteBusy) {
        icon.textContent = '…';
        button.title = '正在处理收藏状态';
    } else if (OJState.favoriteLoaded && OJState.favorited) {
        icon.textContent = '★';
        button.title = '取消收藏';
    } else {
        icon.textContent = '☆';
        button.title = OJState.favoriteLoaded ? '收藏题目' : '查询收藏状态';
    }
    button.setAttribute('aria-label', button.title);
}

async function loadFavoriteStatus(problem) {
    if (!problem || !problem.databaseId) {
        updateFavoriteButton();
        return;
    }
    const problemId = problem.databaseId;
    const requestId = ++OJState.favoriteRequestId;
    OJState.favoriteLoaded = false;
    OJState.favoriteBusy = true;
    updateFavoriteButton();
    try {
        const result = await requestProblemTool('/growth/problem-lists');
        const lists = Array.isArray(result.data) ? result.data : [];
        const defaultList = lists.find(list => list.isDefault === true || list.isDefault === 1) || lists.find(list => list.name === '默认收藏夹');
        const problems = defaultList ? (defaultList.problems || defaultList.items || []) : [];
        const favorited = problems.some(item => String(item.id != null ? item.id : item.problemId) === String(problemId));
        if (requestId !== OJState.favoriteRequestId || OJState.currentProblem !== problem) return;
        OJState.favorited = favorited;
        OJState.favoriteLoaded = true;
    } catch (error) {
        if (requestId === OJState.favoriteRequestId && OJState.currentProblem === problem) {
            OJState.favoriteLoaded = false;
            console.warn('收藏状态加载失败:', error.message);
        }
    } finally {
        if (requestId === OJState.favoriteRequestId && OJState.currentProblem === problem) {
            OJState.favoriteBusy = false;
            updateFavoriteButton();
        }
    }
}

async function toggleFavorite() {
    const problem = OJState.currentProblem;
    const problemId = problem && problem.databaseId;
    if (!problemId || OJState.favoriteBusy) return;
    if (!OJState.favoriteLoaded) {
        await loadFavoriteStatus(problem);
        return;
    }
    const nextFavorited = !OJState.favorited;
    OJState.favoriteBusy = true;
    updateFavoriteButton();
    try {
        const result = await requestProblemTool(`/growth/favorites/${encodeURIComponent(problemId)}`, {
            method: nextFavorited ? 'POST' : 'DELETE'
        });
        if (OJState.currentProblem === problem) {
            OJState.favorited = result.data && typeof result.data.favorited === 'boolean' ? result.data.favorited : nextFavorited;
            OJState.favoriteLoaded = true;
        }
        showToast(result.message || (nextFavorited ? '收藏成功' : '已取消收藏'));
    } catch (error) {
        showToast(error.message || '收藏操作失败');
    } finally {
        if (OJState.currentProblem === problem) {
            OJState.favoriteBusy = false;
            updateFavoriteButton();
        }
    }
}

function openReportModal() {
    const problem = OJState.currentProblem;
    if (!problem || !problem.databaseId) {
        showToast('当前题目暂不支持举报');
        return;
    }
    if (OJState.reportSubmitting) return;
    OJState.reportProblemId = problem.databaseId;
    document.getElementById('ojReportProblem').textContent = `${problem.id}. ${problem.title}`;
    document.getElementById('ojReportType').value = 'DESCRIPTION';
    document.getElementById('ojReportDescription').value = '';
    document.getElementById('ojReportError').textContent = '';
    const modal = document.getElementById('ojReportModal');
    modal.classList.add('active');
    modal.setAttribute('aria-hidden', 'false');
    setTimeout(() => document.getElementById('ojReportDescription').focus(), 0);
}

function closeReportModal() {
    if (OJState.reportSubmitting) return;
    const modal = document.getElementById('ojReportModal');
    if (!modal) return;
    modal.classList.remove('active');
    modal.setAttribute('aria-hidden', 'true');
    OJState.reportProblemId = null;
}

async function submitProblemReport() {
    if (OJState.reportSubmitting || !OJState.reportProblemId) return;
    const description = document.getElementById('ojReportDescription').value.trim();
    const errorNode = document.getElementById('ojReportError');
    if (description.length < 5 || description.length > 2000) {
        errorNode.textContent = '问题描述长度应为 5～2000 个字符';
        return;
    }
    errorNode.textContent = '';
    OJState.reportSubmitting = true;
    const submitButton = document.getElementById('ojReportSubmitBtn');
    submitButton.disabled = true;
    submitButton.textContent = '提交中...';
    let successMessage = '';
    try {
        const result = await requestProblemTool('/growth/problem-reports', {
            method: 'POST',
            body: {
                problemId: OJState.reportProblemId,
                type: document.getElementById('ojReportType').value,
                description
            }
        });
        successMessage = result.message || '举报已提交';
    } catch (error) {
        errorNode.textContent = error.message || '提交失败，请稍后重试';
    } finally {
        OJState.reportSubmitting = false;
        submitButton.disabled = false;
        submitButton.textContent = '提交举报';
    }
    if (successMessage) {
        closeReportModal();
        showToast(successMessage);
    }
}

async function openHistoryModal() {
    const problem = OJState.currentProblem;
    if (!problem || !problem.databaseId) {
        showToast('当前题目暂无历史版本');
        return;
    }
    const problemId = problem.databaseId;
    OJState.versionProblemId = problemId;
    OJState.versionRequestId++;
    document.getElementById('ojHistoryProblem').textContent = `${problem.id}. ${problem.title}`;
    document.getElementById('ojVersionList').innerHTML = '<div class="oj-tool-empty">加载版本中...</div>';
    document.getElementById('ojVersionSnapshot').innerHTML = '<div class="oj-tool-empty">选择左侧版本查看完整快照</div>';
    const modal = document.getElementById('ojHistoryModal');
    modal.classList.add('active');
    modal.setAttribute('aria-hidden', 'false');
    try {
        const result = await requestProblemTool(`/problems/${encodeURIComponent(problemId)}/versions`);
        if (String(OJState.versionProblemId) !== String(problemId)) return;
        const versions = Array.isArray(result.versions) ? result.versions : (Array.isArray(result.data) ? result.data : []);
        renderVersionList(versions);
    } catch (error) {
        if (String(OJState.versionProblemId) === String(problemId)) {
            document.getElementById('ojVersionList').innerHTML = `<div class="oj-tool-empty oj-tool-error-text">${escapeHtml(error.message || '版本加载失败')}</div>`;
        }
    }
}

function closeHistoryModal() {
    const modal = document.getElementById('ojHistoryModal');
    if (!modal) return;
    modal.classList.remove('active');
    modal.setAttribute('aria-hidden', 'true');
    OJState.versionProblemId = null;
    OJState.versionRequestId++;
}

function renderVersionList(versions) {
    const container = document.getElementById('ojVersionList');
    if (!versions.length) {
        container.innerHTML = '<div class="oj-tool-empty">暂无历史版本</div>';
        return;
    }
    container.innerHTML = versions.map(version => `
        <button type="button" class="oj-version-item" data-version-id="${escapeHtml(version.id)}">
            <div class="oj-version-item-title"><span>版本 ${escapeHtml(version.versionNo == null ? '-' : version.versionNo)}</span><span>${escapeHtml(version.status || '-')}</span></div>
            <div class="oj-version-item-meta">${escapeHtml(version.createdAt || '-')}${version.createdBy ? ` · ${escapeHtml(version.createdBy)}` : ''}</div>
            <div class="oj-version-item-note">${escapeHtml(version.changeNote || '无版本说明')}</div>
        </button>
    `).join('');
}

async function loadVersionSnapshot(versionId, button) {
    const problemId = OJState.versionProblemId;
    if (!problemId || !versionId) return;
    const requestId = ++OJState.versionRequestId;
    document.querySelectorAll('.oj-version-item').forEach(item => item.classList.toggle('active', item === button));
    const container = document.getElementById('ojVersionSnapshot');
    container.innerHTML = '<div class="oj-tool-empty">加载版本快照中...</div>';
    try {
        const result = await requestProblemTool(`/problems/${encodeURIComponent(problemId)}/versions/${encodeURIComponent(versionId)}`);
        if (requestId !== OJState.versionRequestId || String(OJState.versionProblemId) !== String(problemId)) return;
        if (!result.data) throw new Error('版本快照为空');
        renderVersionSnapshot(result.data);
    } catch (error) {
        if (requestId === OJState.versionRequestId) {
            container.innerHTML = `<div class="oj-tool-empty oj-tool-error-text">${escapeHtml(error.message || '快照加载失败')}</div>`;
        }
    }
}

function renderVersionSnapshot(version) {
    const fields = [
        ['版本号', version.versionNo],
        ['题号', version.problemNo],
        ['标题', version.title],
        ['难度', version.difficulty],
        ['标签', version.tags],
        ['企业', version.companies],
        ['状态', version.status],
        ['版本说明', version.changeNote],
        ['创建人', version.createdBy],
        ['创建时间', version.createdAt]
    ];
    const fieldsHtml = fields.map(([label, value]) => `<div class="oj-version-field"><dt>${label}</dt><dd>${escapeHtml(value == null || value === '' ? '-' : value)}</dd></div>`).join('');
    document.getElementById('ojVersionSnapshot').innerHTML = `
        <dl class="oj-version-fields">${fieldsHtml}</dl>
        <h4>题目描述（只读）</h4>
        <pre class="oj-version-pre">${escapeHtml(version.description || '暂无题目描述')}</pre>
        <h4>代码模板（只读）</h4>
        <pre class="oj-version-pre">${escapeHtml(version.template || '暂无代码模板')}</pre>
    `;
}

// 可拖动分栏 - 水平
function initResizableLayout() {
    const leftPanel = document.getElementById('ojResizableLeft');
    const rightPanel = document.getElementById('ojResizableRight');
    const handle = document.getElementById('ojResizeHandle');

    if (!leftPanel || !rightPanel || !handle) return;

    let isResizing = false, startX = 0, startWidth = 0;

    handle.addEventListener('mousedown', e => {
        isResizing = true;
        startX = e.clientX;
        startWidth = leftPanel.offsetWidth;
        document.body.style.cursor = 'col-resize';
        document.body.style.userSelect = 'none';
        e.preventDefault();
    });

    document.addEventListener('mousemove', e => {
        if (!isResizing) return;
        const deltaX = e.clientX - startX;
        const containerWidth = leftPanel.parentElement.offsetWidth;
        let newLeftWidth = startWidth + deltaX;
        newLeftWidth = Math.max(200, Math.min(newLeftWidth, containerWidth * 0.7));
        leftPanel.style.flex = `0 0 ${newLeftWidth}px`;
    });

    document.addEventListener('mouseup', () => {
        if (!isResizing) return;
        isResizing = false;
        document.body.style.cursor = '';
        document.body.style.userSelect = '';
    });
}

// 可拖动分栏 - 垂直
function initVerticalResize() {
    const handle = document.getElementById('ojVerticalResizeHandle');
    const topPanel = document.getElementById('ojVerticalTop');
    const bottomPanel = document.getElementById('ojVerticalBottom');
    const container = document.getElementById('ojVerticalLayout');

    if (!handle || !topPanel || !bottomPanel || !container) return;

    let isResizing = false, startY = 0, startHeight = 0;

    handle.addEventListener('mousedown', e => {
        isResizing = true;
        startY = e.clientY;
        startHeight = topPanel.offsetHeight;
        document.body.style.cursor = 'row-resize';
        document.body.style.userSelect = 'none';
        e.preventDefault();
    });

    document.addEventListener('mousemove', e => {
        if (!isResizing) return;
        const deltaY = e.clientY - startY;
        let newHeight = startHeight + deltaY;
        newHeight = Math.max(80, Math.min(newHeight, container.offsetHeight * 0.85));
        topPanel.style.flex = `0 0 ${newHeight}px`;
    });

    document.addEventListener('mouseup', () => {
        if (!isResizing) return;
        isResizing = false;
        document.body.style.cursor = '';
        document.body.style.userSelect = '';
    });
}

// 防止表单提交
document.addEventListener('submit', e => {
    e.preventDefault();
    e.stopPropagation();
    return false;
}, true);
