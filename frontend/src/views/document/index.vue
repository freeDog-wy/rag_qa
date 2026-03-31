<template>
  <div class="document-page">
    <div class="header">
      <el-breadcrumb separator="/">
        <el-breadcrumb-item :to="{ path: '/knowledge' }">知识库管理</el-breadcrumb-item>
        <el-breadcrumb-item>文档管理</el-breadcrumb-item>
      </el-breadcrumb>
      <div class="header-actions">
        <el-upload
          ref="uploadRef"
          :auto-upload="false"
          :multiple="true"
          :show-file-list="true"
          accept=".pdf,.doc,.docx,.xls,.xlsx,.txt,.md"
          @change="handleFileChange"
        >
          <el-button type="primary">
            <el-icon><Upload /></el-icon>
            上传文档
          </el-button>
          <template #tip>
            <div class="el-upload__tip">
              支持 PDF、Word、Excel、TXT、Markdown 格式，单个文件不超过 50MB
            </div>
          </template>
        </el-upload>
        <el-button type="success" @click="goToChat">
          <el-icon><ChatDotRound /></el-icon>
          开始问答
        </el-button>
      </div>
    </div>

    <el-card class="document-card">
      <div class="search-bar">
        <el-input
          v-model="searchKeyword"
          placeholder="搜索文档名称"
          style="width: 300px"
          @keyup.enter="fetchDocumentList"
        >
          <template #prefix>
            <el-icon><Search /></el-icon>
          </template>
        </el-input>
        <el-button type="primary" @click="fetchDocumentList" style="margin-left: 10px">
          搜索
        </el-button>
      </div>

      <el-table :data="documentList" v-loading="loading" border>
        <el-table-column prop="name" label="文档名称" min-width="200" />
        <el-table-column prop="size" label="大小" width="100" :formatter="formatFileSize" />
        <el-table-column prop="type" label="类型" width="100">
          <template #default="{ row }">
            <el-tag :type="getTagType(row.fileType)" size="small">{{ row.fileType.toUpperCase() }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="解析状态" width="120">
          <template #default="{ row }">
            <el-tag :type="getStatusType(row.status)" size="small">
              {{ getStatusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="上传时间" width="180" />
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button
              size="small"
              @click="handleReparse(row)"
              :disabled="row.status === 'processing'"
              :loading="reparseLoadingIds.includes(row.id)"
            >
              重新解析
            </el-button>
            <el-button
              size="small"
              type="danger"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination">
        <el-pagination
          v-model:current-page="pagination.page"
          v-model:page-size="pagination.size"
          :total="pagination.total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="fetchDocumentList"
          @current-change="fetchDocumentList"
        />
      </div>
    </el-card>

    <!-- 上传进度对话框 -->
    <el-dialog v-model="uploadDialogVisible" title="上传进度" width="500px" :close-on-click-modal="false">
      <div v-for="(file, index) in uploadFiles" :key="index" class="upload-item">
        <div class="file-name">{{ file.name }}</div>
        <el-progress :percentage="file.progress" :status="file.status" />
        <div class="file-error" v-if="file.error">{{ file.error }}</div>
      </div>
      <template #footer>
        <el-button @click="handleCancelUpload" v-if="uploading" type="danger">取消上传</el-button>
        <el-button @click="uploadDialogVisible = false" :disabled="uploading">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox, type UploadInstance, type UploadFile } from 'element-plus'
import { Upload, Search, ChatDotRound } from '@element-plus/icons-vue'
import { getDocumentList, uploadDocument, deleteDocument, reparseDocument } from '@/api/document'
import { getKnowledgeBaseDetail } from '@/api/knowledge'

const route = useRoute()
const router = useRouter()
const uploadRef = ref<UploadInstance>()
const kbId = ref(route.params.kbId)
const kbName = ref('')
const loading = ref(false)
const uploading = ref(false)
const cancelUpload = ref(false)
const uploadDialogVisible = ref(false)
const searchKeyword = ref('')
const reparseLoadingIds = ref<number[]>([])

const documentList = ref<any[]>([])
const pagination = ref({
  page: 1,
  size: 10,
  total: 0
})

const uploadFiles = ref<Array<{
  name: string
  file: File
  progress: number
  status: '' | 'success' | 'exception' | 'warning'
  error?: string
}>>([])

// 获取知识库信息
const fetchKbDetail = async () => {
  try {
    const kb = await getKnowledgeBaseDetail(kbId.value)
    kbName.value = kb.name
  } catch (error) {
    ElMessage.error('获取知识库信息失败')
  }
}

// 获取文档列表
const fetchDocumentList = async () => {
  loading.value = true
  try {
    const res = await getDocumentList(kbId.value, {
      page: pagination.value.page,
      size: pagination.value.size,
      keyword: searchKeyword.value
    })
    console.log(res)
    documentList.value = res.records || res.list || []
    console.log(documentList.value)
    pagination.value.total = res.total || documentList.value.length
  } catch (error) {
    ElMessage.error('获取文档列表失败')
  } finally {
    loading.value = false
  }
}

// 文件选择变化
const handleFileChange = (_: UploadFile, fileList: UploadFile[]) => {
  if (fileList.length === 0) {
    uploadFiles.value = []
    return
  }
  uploadFiles.value = fileList.map(item => ({
    name: item.name,
    file: item.raw!,
    progress: 0,
    status: ''
  }))

  startUpload()
}

// 开始上传
const startUpload = async () => {
  uploadDialogVisible.value = true
  uploading.value = true
  cancelUpload.value = false

  for (let i = 0; i < uploadFiles.value.length; i++) {
    if (cancelUpload.value) break

    const item = uploadFiles.value[i]
    try {
      await uploadDocument(kbId.value, item.file, (progressEvent) => {
        if (progressEvent.total) {
          item.progress = Math.round((progressEvent.loaded * 100) / progressEvent.total)
        }
      })
      item.status = 'success'
      item.progress = 100
    } catch (error: any) {
      if (cancelUpload.value) {
        item.status = 'warning'
        item.error = '已取消上传'
      } else {
        item.status = 'exception'
        item.error = error.message || '上传失败'
      }
    }
  }

  uploading.value = false
  if (cancelUpload.value) {
    ElMessage.info('上传已取消')
  } else {
    ElMessage.success('文件上传处理完成')
  }
  uploadRef.value?.clearFiles()
  uploadFiles.value = []
  fetchDocumentList()
}

// 取消上传
const handleCancelUpload = () => {
  cancelUpload.value = true
}

// 重新解析文档
const handleReparse = async (row: any) => {
  try {
    reparseLoadingIds.value.push(row.id)
    await reparseDocument(row.id)
    ElMessage.success('重新解析任务已提交，解析完成后将自动更新状态')
    // 3秒后刷新列表
    setTimeout(() => {
      fetchDocumentList()
    }, 3000)
  } catch (error) {
    // 错误已处理
  } finally {
    const index = reparseLoadingIds.value.indexOf(row.id)
    if (index > -1) {
      reparseLoadingIds.value.splice(index, 1)
    }
  }
}

// 删除文档
const handleDelete = async (row: any) => {
  try {
    await ElMessageBox.confirm(
      `确定要删除文档「${row.name}」吗？删除后无法恢复。`,
      '确认删除',
      {
        confirmButtonText: '删除',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )

    await deleteDocument(row.id)
    ElMessage.success('删除成功')
    fetchDocumentList()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除失败')
    }
  }
}

// 格式化文件大小
const formatFileSize = (row: any) => {
  const size = row.fileSize
  if (!size) return '-'
  if (size < 1024) return size + ' B'
  if (size < 1024 * 1024) return (size / 1024).toFixed(1) + ' KB'
  return (size / (1024 * 1024)).toFixed(1) + ' MB'
}

// 获取标签类型
const getTagType = (type: string) => {
  // console.log(type)
  const typeMap: Record<string, any> = {
    pdf: 'danger',
    doc: 'primary',
    docx: 'primary',
    xls: 'success',
    xlsx: 'success',
    txt: 'info',
    md: 'warning'
  }
  return typeMap[type.toLowerCase()] || 'info'
}

// 获取状态类型
const getStatusType = (status: string) => {
  const statusMap: Record<string, any> = {
    pending: 'info',
    processing: 'warning',
    success: 'success',
    failed: 'danger'
  }
  return statusMap[status] || 'info'
}

// 获取状态文本
const getStatusText = (status: string) => {
  const statusMap: Record<string, string> = {
    0: '待解析',
    1: '解析中',
    2: '解析成功',
    3: '解析失败'
  }
  return statusMap[status] || status
}

// 跳转到问答页面
const goToChat = () => {
  router.push(`/chat/${kbId.value}`)
}

onMounted(() => {
  fetchKbDetail()
  fetchDocumentList()
})
</script>

<style scoped>
.document-page {
  padding: 20px;
}

.header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.header-actions {
  display: flex;
  gap: 10px;
  align-items: center;
}

.document-card {
  margin-top: 20px;
}

.search-bar {
  margin-bottom: 20px;
  display: flex;
  align-items: center;
}

.pagination {
  margin-top: 20px;
  text-align: right;
}

.upload-item {
  margin-bottom: 20px;
}

.file-name {
  margin-bottom: 5px;
  font-size: 14px;
}

.file-error {
  color: var(--el-color-danger);
  font-size: 12px;
  margin-top: 5px;
}
</style>
