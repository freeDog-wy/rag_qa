import request from '@/utils/request'

// 分页类型定义（如果项目已有全局Page类型可直接导入）
interface Page<T> {
  records: T[]
  total: number
  size: number
  current: number
  pages: number
}

// 文档VO类型
export interface DocumentVO {
  id: string
  name: string
  size: number
  type: string
  status: number
  tags: string
  description: string
  createTime: string
  updateTime: string
}

/**
 * 获取知识库下的文档列表
 */
export function getDocumentList(kbId: string, params?: {
  page?: number
  size?: number
  keyword?: string
}) {
  return request.get<Page<DocumentVO>>(`/document/list/${kbId}`, { params })
}

/**
 * 上传文档
 */
export function uploadDocument(kbId: string, file: File, onProgress?: (progressEvent: any) => void) {
  const formData = new FormData()
  formData.append('knowledgeBaseId', kbId)
  formData.append('file', file)

  return request.post(`/document/upload`, formData, {
    headers: {
      'Content-Type': 'multipart/form-data'
    },
    onUploadProgress: onProgress
  })
}

/**
 * 删除文档
 */
export function deleteDocument(id: string) {
  return request.delete(`/document/${id}`)
}

/**
 * 重新解析文档
 */
export function reparseDocument(id: string) {
  return request.post(`/document/reprocess/${id}`)
}

/**
 * 获取文档解析状态
 */
export function getDocumentStatus(ids: string[]) {
  return request.get('/document/status', {
    params: { ids: ids.join(',') }
  })
}