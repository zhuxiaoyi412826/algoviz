export interface User {
  id: string
  username: string
  nickname: string
  avatar?: string
  email?: string
  phone?: string
  role: string  // 角色编码，如 SUPER_ADMIN, LEVEL1_ADMIN, DS_PUBLISHER 等
  status: 'active' | 'disabled'
  lastLoginTime?: string
  lastLoginIp?: string
  createTime: string
  updateTime: string
  // 可选扩展字段
  roleCode?: string
  roleCategory?: 'level1' | 'level2'
  roleLabel?: string
}

export interface LoginLog {
  id: string
  userId: string
  username: string
  ip: string
  device: string
  location?: string
  loginTime: string
  status: 'success' | 'failed'
  failReason?: string
}

export interface OperationLog {
  id: string
  userId: string
  username: string
  module: string
  action: string
  detail: string
  ip: string
  createTime: string
}

export interface SystemConfig {
  key: string
  value: string | number | boolean
  type: 'string' | 'number' | 'boolean' | 'json'
  label: string
  description?: string
  group: 'basic' | 'security' | 'api' | 'theme'
}

export type AIServiceProvider = 'deepseek' | 'qwen' | 'openai'

export interface AIServiceConfig {
  id: string
  name: string
  provider: AIServiceProvider
  apiUrl: string
  model: string
  maxTokens: number
  temperature: number
  requestTimeout: number
  hasApiKey: boolean
  maskedApiKey: string
  active: boolean
  createdAt: string
  updatedAt: string
}

export interface AIServiceConfigPayload {
  name: string
  provider: AIServiceProvider
  apiUrl: string
  model: string
  maxTokens: number
  temperature: number
  requestTimeout: number
  apiKey?: string
}

export interface AIServiceConfigTestPayload extends AIServiceConfigPayload {
  id?: string
}

export interface Changelog {
  id: number
  version: string
  type: 'new' | 'optimize' | 'fix' | 'urgent'
  summary: string
  releaseDate: string       // YYYY-MM-DD
  modules: string           // JSON 字符串：["个人中心","商品"]
  details: string           // Markdown 正文
  knownIssues: string       // Markdown（可以为空）
  issuesTitle: string       // 默认 "已知问题"
  status: 0 | 1             // 0=草稿 1=已发布
  createdAt?: string
  updatedAt?: string
}


export interface DataStructure {
  id: string
  name: string
  type: 'array' | 'linked_list' | 'tree' | 'graph' | 'stack' | 'queue' | 'hash'
  description: string
  status: 'enabled' | 'disabled'
  createTime: string
  updateTime: string
}

export interface Algorithm {
  id: string
  name: string
  category: 'sort' | 'search' | 'graph' | 'dynamic' | 'tree' | 'other'
  description: string
  timeComplexity: string
  spaceComplexity: string
  pseudocode?: string
  status: 'enabled' | 'disabled'
  createTime: string
  updateTime: string
}

export interface OJProblem {
  id: string
  problemNo: string
  title: string
  difficulty: 'easy' | 'medium' | 'hard'
  tags: string[]
  description: string
  template: Record<string, string>
  status: 'online' | 'offline'
  isVip: 0 | 1
  priceCash: number
  priceCoin: number
  submissionCount: number
  acceptedCount: number
  acRate: number
  companies: string[]
  createTime: string
  updateTime: string
}

export interface InterviewProblem {
  id: string
  problemNo: string
  title: string
  difficulty: 'easy' | 'medium' | 'hard'
  tags: string[]
  category: string
  description: string
  inputFormat: string
  outputFormat: string
  solution: string
  status: 'online' | 'offline'
  isFrequent: boolean
  isVip: 0 | 1
  priceCash: number
  priceCoin: number
  viewCount: number
  createTime: string
}

export interface TestCase {
  id: string
  problemId: string
  input: string
  output: string
  score: number
  isSample: boolean
}

export interface AIPrompt {
  id: string
  title: string
  category: string
  content: string
  usageCount: number
  status: 'enabled' | 'disabled'
  createTime: string
}

export interface AppUser {
  id: string
  openid: string
  nickname: string
  avatar: string
  bindTime: string
  status: 'active' | 'disabled'
  dsVisits: number
  algoVisits: number
  ojVisits: number
  aiDialogues: number
  lastVisitTime?: string
}

export interface Statistics {
  date: string
  dau: number
  wau: number
  mau: number
  dsVisits: number
  algoVisits: number
  ojSubmissions: number
  ojACRate: number
  aiDialogues: number
}

export interface OJSubmission {
  id: string
  userId: string
  problemId: string
  language: string
  code: string
  status: 'pending' | 'judging' | 'ac' | 'wa' | 'ce' | 're' | 'tle' | 'mle'
  score: number
  timeUsage?: number
  memoryUsage?: number
  createTime: string
}

export interface ServiceStatus {
  name: string
  status: 'running' | 'stopped' | 'error'
  cpu: number
  memory: number
  disk: number
  uptime: string
  lastCheck: string
}

export interface Announcement {
  id: string
  title: string
  content: string
  type: 'update' | 'notice' | 'activity'
  isTop: boolean
  publishTime?: string
  status: 'published' | 'draft' | 'scheduled'
  createTime: string
}

export interface Feedback {
  id: string
  userId: string
  userNickname: string
  type: 'visualization' | 'oj' | 'ai' | 'other'
  content: string
  images?: string[]
  status: 'pending' | 'processing' | 'resolved' | 'rejected'
  reply?: string
  replyTime?: string
  createTime: string
}

export interface MenuItem {
  path: string
  name: string
  icon?: string
  children?: MenuItem[]
  meta?: {
    title: string
    icon?: string
    roles?: string[]
    hidden?: boolean
  }
}
