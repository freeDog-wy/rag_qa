import request, { streamPost } from '@/utils/request'

/**
 * 会话列表
 */
export function getSessionList(kbId?: string) {
  const params = kbId ? { knowledgeBaseId: kbId } : {}
  return request.get('/chat/session/list', { params })
}

/**
 * 获取会话历史
 */
export function getSessionHistory(sessionId: string) {
  return request.get(`/chat/session/${sessionId}/history`)
}

/**
 * 更新会话标题
 */
export function updateSessionTitle(sessionId: string, title: string) {
  return request.put('/chat/session', { sessionId, title })
}

/**
 * 删除会话
 */
export function deleteSession(sessionId: string) {
  return request.delete(`/chat/session/${sessionId}`)
}

/**
 * 发送问题（流式响应）
 */
export function sendQuestion(params: {
  knowledgeBaseId: string
  question: string
  sessionId?: string
  model?: string
  stream?: boolean
}) {
  return streamPost('/chat/stream', params)
}

/**
 * 发送问题（非流式）
 */
export function sendQuestionNonStream(params: {
  knowledgeBaseId: string
  question: string
  sessionId?: string
  model?: string
}) {
  return request.post('/chat', params)
}

/**
 * 停止流式响应
 */
export function stopQuestion(taskId: string) {
  return request.post('/chat/stop', { taskId })
}