<template>
  <div class="chat-page">
    <div class="chat-header">
      <el-breadcrumb separator="/">
        <el-breadcrumb-item :to="{ path: '/knowledge' }">知识库管理</el-breadcrumb-item>
        <el-breadcrumb-item :to="{ path: `/document/${kbId}` }">文档管理</el-breadcrumb-item>
        <el-breadcrumb-item>智能问答</el-breadcrumb-item>
      </el-breadcrumb>
      <div class="header-actions">
        <el-button @click="handleNewSession" type="primary">
          <el-icon><Plus /></el-icon>
          新会话
        </el-button>
        <el-button @click="goToDocument">
          <el-icon><Document /></el-icon>
          管理文档
        </el-button>
      </div>
    </div>

    <div class="chat-main">
      <!-- 左侧会话列表 -->
      <div class="session-sidebar">
        <div class="sidebar-header">
          <span>会话列表</span>
        </div>
        <div class="session-list">
          <div
            v-for="session in sessionList"
            :key="session.id"
            class="session-item"
            :class="{ active: currentSessionId === session.id }"
            @click="switchSession(session.id)"
          >
            <div class="session-title" v-if="!session.editing">
              {{ session.title }}
            </div>
            <el-input
              v-else
              v-model="session.editTitle"
              size="small"
              @blur="handleUpdateTitle(session)"
              @keyup.enter="handleUpdateTitle(session)"
              ref="titleInputRef"
            />
            <div class="session-actions">
              <el-icon
                class="action-icon"
                @click.stop="handleRenameSession(session)"
                title="重命名"
              >
                <Edit />
              </el-icon>
              <el-icon
                class="action-icon delete-icon"
                @click.stop="handleDeleteSession(session.id)"
                title="删除会话"
              >
                <Delete />
              </el-icon>
            </div>
          </div>
          <div v-if="sessionList.length === 0" class="empty-session">
            <span>暂无会话，开始提问创建第一个会话吧</span>
          </div>
        </div>
      </div>

      <!-- 右侧聊天区域 -->
      <div class="chat-container">
        <div class="message-list" ref="messageListRef">
          <div v-if="messages.length === 0" class="empty-state">
            <el-empty description="暂无聊天记录，开始提问吧！" />
          </div>
          <div
            v-for="(msg, index) in messages"
            :key="index"
            class="message-item"
            :class="{ 'user-message': msg.role === 'user', 'ai-message': msg.role === 'assistant' }"
          >
            <div class="message-avatar">
              <el-icon v-if="msg.role === 'user'" size="24"><User /></el-icon>
              <el-icon v-else size="24" style="color: var(--el-color-primary)"><ChatDotRound /></el-icon>
            </div>
            <div class="message-content">
              <div class="message-role">
                {{ msg.role === 'user' ? '你' : 'AI 助手' }}
                <span class="message-time">{{ msg.time }}</span>
              </div>
              <div class="message-text" v-if="msg.role === 'user' || !msg.streaming">
                <p v-html="formatMessage(msg.content)"></p>
              </div>
              <div class="message-text streaming" v-else>
                <p v-html="formatMessage(msg.content)"></p>
                <span class="typing-indicator"></span>
              </div>
              <div class="message-sources" v-if="msg.sources && msg.sources.length > 0">
                <el-divider content-position="left">参考来源</el-divider>
                <el-tag
                  v-for="(source, idx) in msg.sources"
                  :key="idx"
                  size="small"
                  style="margin-right: 8px; margin-bottom: 5px"
                >
                  {{ source.documentName }} (相似度: {{ (source.score * 100).toFixed(1) }}%)
                </el-tag>
              </div>
            </div>
          </div>
        </div>

        <div class="input-area">
          <el-input
            v-model="inputMessage"
            type="textarea"
            :rows="3"
            placeholder="请输入您的问题..."
            :disabled="sending"
            @keyup.ctrl.enter="handleSend"
          />
          <div class="input-actions">
            <span class="tip">按 Ctrl+Enter 发送</span>
            <template v-if="sending">
              <el-button type="danger" @click="handleStop">
                <el-icon><Close /></el-icon>
                停止生成
              </el-button>
            </template>
            <template v-else>
              <el-button type="primary" @click="handleSend">
                发送
              </el-button>
            </template>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, nextTick, toRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { User, ChatDotRound, Delete, Document, Plus, Edit, Close } from '@element-plus/icons-vue'
import { getSessionList, getSessionHistory, sendQuestion, updateSessionTitle, deleteSession, stopQuestion } from '@/api/chat'
import { getKnowledgeBaseDetail } from '@/api/knowledge'

const route = useRoute()
const router = useRouter()
const messageListRef = ref<HTMLElement>()
const titleInputRef = ref<HTMLElement>()
const kbId = ref(route.params.kbId)
const kbName = ref('')
const inputMessage = ref('')
const sending = ref(false)
const currentTaskId = ref<string | null>(null) // 当前流式任务的taskId
const messages = ref<Array<{
  role: 'user' | 'assistant'
  content: string
  time: string
  streaming?: boolean
  sources?: any[]
}>>([])

// 会话相关变量
const sessionList = ref<Array<{
  id: string
  title: string
  editTitle?: string
  editing?: boolean
  lastMessageTime: string
}>>([])
const currentSessionId = ref<string | null>(null)

// 获取知识库信息
const fetchKbDetail = async () => {
  try {
    const kb = await getKnowledgeBaseDetail(kbId.value)
    kbName.value = kb.name
  } catch (error) {
    ElMessage.error('获取知识库信息失败')
  }
}

// 获取会话列表
const fetchSessionList = async () => {
  try {
    const res = await getSessionList(kbId.value)
    sessionList.value = res || []
    // 如果有会话，默认选中第一个
    if (sessionList.value.length > 0 && !currentSessionId.value) {
      switchSession(sessionList.value[0].id)
    }
  } catch (error) {
    ElMessage.error('获取会话列表失败')
  }
}

// 切换会话
const switchSession = async (sessionId: string) => {
  if (sending.value) {
    ElMessage.warning('正在回答中，请稍后再切换会话')
    return
  }
  currentSessionId.value = sessionId
  // 加载会话历史
  try {
    const res = await getSessionHistory(sessionId)
    messages.value = (res?.messages || []).map((item: any) => ({
      role: item.role,
      content: item.content,
      time: formatTime(item.createTime),
      sources: item.references || []
    }))
    scrollToBottom()
  } catch (error) {
    ElMessage.error('获取会话历史失败')
  }
}

// 新建会话
const handleNewSession = () => {
  if (sending.value) {
    ElMessage.warning('正在回答中，请稍后再新建会话')
    return
  }
  currentSessionId.value = null
  messages.value = []
  inputMessage.value = ''
}

// 重命名会话
const handleRenameSession = (session: any) => {
  session.editing = true
  session.editTitle = session.title
  nextTick(() => {
    if (titleInputRef.value) {
      (titleInputRef.value as any).focus()
    }
  })
}

// 更新会话标题
const handleUpdateTitle = async (session: any) => {
  const title = session.editTitle?.trim()
  if (!title) {
    ElMessage.warning('会话标题不能为空')
    session.editTitle = session.title
    session.editing = false
    return
  }
  try {
    await updateSessionTitle(session.id, title)
    session.title = title
    ElMessage.success('标题更新成功')
  } catch (error) {
    ElMessage.error('标题更新失败')
  } finally {
    session.editing = false
  }
}

// 删除会话
const handleDeleteSession = async (sessionId: string) => {
  try {
    await ElMessageBox.confirm(
      '确定要删除该会话吗？删除后无法恢复。',
      '确认删除',
      {
        confirmButtonText: '删除',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
    await deleteSession(sessionId)
    ElMessage.success('删除成功')
    // 刷新会话列表
    await fetchSessionList()
    // 如果删除的是当前会话，清空消息
    if (currentSessionId.value === sessionId) {
      currentSessionId.value = null
      messages.value = []
    }
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除失败')
    }
  }
}

// 发送消息
const handleSend = async () => {
  const question = inputMessage.value.trim()
  if (!question) {
    ElMessage.warning('请输入问题')
    return
  }
  if (sending.value) return

  // 添加用户消息
  const userMessage = {
    role: 'user' as const,
    content: question,
    time: formatTime(new Date())
  }
  messages.value.push(userMessage)
  inputMessage.value = ''
  scrollToBottom()

  // 添加AI回复占位符
  const aiMessage = {
    role: 'assistant' as const,
    content: '',
    time: formatTime(new Date()),
    streaming: true,
    sources: [] as any[]
  }
  messages.value.push(aiMessage)
  const aiMessageRef = toRef(messages.value, messages.value.length-1)

  sending.value = true
  currentTaskId.value = null // 重置taskId
  // console.log(messages)

  try {
    const response = await sendQuestion({
      knowledgeBaseId: kbId.value,
      question: question,
      sessionId: currentSessionId.value?.toString()
    })
    // console.log(response)
    // 处理流式响应（后端返回每行一个ChatResponseVO JSON）
    const reader = response.body.getReader()
    // console.log(reader)
    const decoder = new TextDecoder('utf-8')
    let done = false
    let fullContent = ''
    let sources: any[] = []

    while (!done) {
      const { value, done: readerDone } = await reader.read()
      done = readerDone

      if (value) {
        const chunk = decoder.decode(value)
        // 按行分割，处理SSE格式
        const lines = chunk.split('\n').filter(line => line.trim() !== '')

        for (const line of lines) {
          let jsonStr = line.trim()
          // console.log(jsonStr)
          // 处理SSE标准的data:前缀（如果后端返回的是标准SSE格式）
          if (jsonStr.startsWith('data:')) {
            jsonStr = jsonStr.substring(5) // 注意是5个字符：'data: ' + 空格
          }
          // 跳过SSE结束标记
          if (jsonStr === '[DONE]') continue
          if (jsonStr === '') continue;
          try {
            const parsed = JSON.parse(jsonStr)
            // 第一个事件：taskId
            if (parsed.taskId && !parsed.finished && !parsed.content) {
              currentTaskId.value = parsed.taskId
              continue
            }
            if (parsed.finished) {
              sources = parsed.references || []
              aiMessageRef.value.sources = sources
              aiMessageRef.value.content = fullContent + (parsed.content || '')
              // aiMessage.sources = sources
              // aiMessage.content = fullContent + (parsed.content || '')
            } else {
              fullContent += parsed.content || ''
              // aiMessage.content = fullContent
              aiMessageRef.value.content = fullContent
            }
            scrollToBottom()
            // 关键：让出事件循环，给浏览器时间渲染DOM
            await new Promise(resolve => setTimeout(resolve, 0))
          } catch (e) {
            // console.warn('解析流式数据失败:', line, e)
            // 分片JSON不完整的话先缓存，下次拼接
            fullContent += jsonStr
            aiMessageRef.value.content = fullContent
            scrollToBottom()
            await new Promise(resolve => setTimeout(resolve, 0))
          }
        }
      }
    }

    aiMessage.streaming = false
    sending.value = false
    currentTaskId.value = null
    scrollToBottom()

    // 刷新会话列表（新会话会出现在列表中）
    await fetchSessionList()
    // 如果是新会话，自动选中
    if (!currentSessionId.value && sessionList.value.length > 0) {
      currentSessionId.value = sessionList.value[0].id
    }
  } catch (error: any) {
    sending.value = false
    currentTaskId.value = null
    aiMessage.streaming = false
    aiMessage.content = '抱歉，回答生成失败，请稍后重试。'
    ElMessage.error(error.message || '发送失败')
  }
}

// 停止生成
const handleStop = async () => {
  if (!currentTaskId.value) {
    ElMessage.warning('当前没有正在生成的回答')
    return
  }
  try {
    await stopQuestion(currentTaskId.value)
    sending.value = false
    currentTaskId.value = null
  } catch (error) {
    ElMessage.error('停止失败')
  }
}

// 格式化消息内容（简单的markdown支持）
const formatMessage = (content: string) => {
  if (!content) return ''

  // 转义HTML
  let html = content
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')

  // 加粗
  html = html.replace(/\*\*(.*?)\*\*/g, '<strong>$1</strong>')
  // 斜体
  html = html.replace(/\*(.*?)\*/g, '<em>$1</em>')
  // 代码
  html = html.replace(/`(.*?)`/g, '<code>$1</code>')
  // 换行
  html = html.replace(/\n/g, '<br>')

  return html
}

// 格式化时间
const formatTime = (time: Date | string) => {
  const date = new Date(time)
  const hours = date.getHours().toString().padStart(2, '0')
  const minutes = date.getMinutes().toString().padStart(2, '0')
  return `${hours}:${minutes}`
}

// 滚动到底部
const scrollToBottom = async () => {
  await nextTick()
  if (messageListRef.value) {
    messageListRef.value.scrollTop = messageListRef.value.scrollHeight
  }
}

// 跳转到文档管理
const goToDocument = () => {
  router.push(`/document/${kbId.value}`)
}

onMounted(() => {
  fetchKbDetail()
  fetchSessionList()
})
</script>

<style scoped>
.chat-page {
  height: calc(100vh - 60px);
  display: flex;
  flex-direction: column;
  padding: 20px;
}

.chat-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
  flex-shrink: 0;
}

.header-actions {
  display: flex;
  gap: 10px;
}

.chat-main {
  flex: 1;
  display: flex;
  gap: 20px;
  overflow: hidden;
}

/* 会话侧边栏 */
.session-sidebar {
  width: 260px;
  background-color: var(--el-bg-color-page);
  border-radius: 8px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.sidebar-header {
  padding: 15px 20px;
  font-weight: 600;
  border-bottom: 1px solid var(--el-border-color);
  flex-shrink: 0;
}

.session-list {
  flex: 1;
  overflow-y: auto;
  padding: 10px;
}

.session-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 12px;
  margin-bottom: 8px;
  border-radius: 6px;
  cursor: pointer;
  transition: all 0.2s;
}

.session-item:hover {
  background-color: var(--el-fill-color-light);
}

.session-item.active {
  background-color: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
}

.session-title {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
}

.session-actions {
  display: flex;
  gap: 6px;
  opacity: 0;
  transition: opacity 0.2s;
}

.session-item:hover .session-actions {
  opacity: 1;
}

.action-icon {
  font-size: 14px;
  color: var(--el-text-color-secondary);
  padding: 2px;
  border-radius: 4px;
}

.action-icon:hover {
  background-color: var(--el-fill-color);
}

.delete-icon:hover {
  color: var(--el-color-danger);
}

.empty-session {
  text-align: center;
  padding: 40px 20px;
  color: var(--el-text-color-placeholder);
  font-size: 13px;
}

/* 聊天容器 */
.chat-container {
  flex: 1;
  display: flex;
  flex-direction: column;
  background-color: var(--el-bg-color-page);
  border-radius: 8px;
  overflow: hidden;
}

.message-list {
  flex: 1;
  padding: 20px;
  overflow-y: auto;
}

.empty-state {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100%;
}

.message-item {
  display: flex;
  gap: 12px;
  margin-bottom: 20px;
}

.user-message {
  flex-direction: row-reverse;
}

.message-avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background-color: var(--el-fill-color-light);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.message-content {
  max-width: 70%;
}

.user-message .message-content {
  text-align: right;
}

.message-role {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-bottom: 5px;
}

.message-time {
  margin-left: 10px;
  font-size: 12px;
}

.user-message .message-time {
  margin-left: 0;
  margin-right: 10px;
}

.message-text {
  background-color: var(--el-bg-color);
  padding: 12px 16px;
  border-radius: 8px;
  line-height: 1.6;
  word-break: break-word;
  display: inline-block;
  text-align: left;
}

.user-message .message-text {
  background-color: var(--el-color-primary-light-9);
}

.message-text.streaming {
  position: relative;
}

.typing-indicator {
  display: inline-block;
  width: 8px;
  height: 16px;
  background-color: var(--el-text-color-regular);
  margin-left: 4px;
  animation: blink 1s infinite;
  vertical-align: text-bottom;
}

@keyframes blink {
  0%, 50% { opacity: 1; }
  51%, 100% { opacity: 0; }
}

.message-sources {
  margin-top: 8px;
  font-size: 12px;
}

.input-area {
  padding: 20px;
  background-color: var(--el-bg-color);
  border-top: 1px solid var(--el-border-color);
  flex-shrink: 0;
}

.input-actions {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 10px;
}

.tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
