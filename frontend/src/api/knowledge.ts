import request from '@/utils/request'

/**
 * 获取知识库列表
 */
export function getKnowledgeBaseList() {
  return request.get('/knowledge-base/my')
}

/**
 * 创建知识库
 */
export function createKnowledgeBase(data: {
  name: string
  description?: string
  isPublic: boolean
}) {
  return request.post('/knowledge-base', data)
}

/**
 * 更新知识库
 */
export function updateKnowledgeBase(data: {
  id?: string
  name?: string
  description?: string
  isPublic?: boolean
}) {
  return request.put(`/knowledge-base`, data)
}

/**
 * 删除知识库
 */
export function deleteKnowledgeBase(id: string) {
  return request.delete(`/knowledge-base/${id}`)
}

/**
 * 获取知识库详情
 */
export function getKnowledgeBaseDetail(id: string) {
  return request.get(`/knowledge-base/${id}`)
}