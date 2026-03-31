<template>
  <div class="knowledge-page">
    <div class="header">
      <h1>知识库管理</h1>
      <el-button type="primary" @click="openCreateDialog">
        <el-icon><Plus /></el-icon>
        新建知识库
      </el-button>
    </div>

    <el-card class="kb-list">
      <el-row gutter=20>
        <el-col :xs="24" :sm="12" :md="8" :lg="6" v-for="kb in knowledgeList" :key="kb.id">
          <el-card class="kb-item" shadow="hover">
            <template #header>
              <div class="kb-header">
                <span class="kb-name">{{ kb.name }}</span>
                <el-dropdown @command="(command) => handleKbAction(command, kb)">
                  <el-icon class="more-icon"><MoreFilled /></el-icon>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item command="edit">编辑</el-dropdown-item>
                      <el-dropdown-item command="document">管理文档</el-dropdown-item>
                      <el-dropdown-item command="chat">开始问答</el-dropdown-item>
                      <el-dropdown-item command="delete" divided style="color: var(--el-color-danger)">删除</el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </div>
            </template>
            <p class="kb-description">{{ kb.description || '暂无描述' }}</p>
            <div class="kb-meta">
              <span class="meta-item">文档数: {{ kb.documentCount || 0 }}</span>
              <span class="meta-item">
                <el-tag :type="kb.isPublic ? 'success' : 'info'" size="small">
                  {{ kb.isPublic ? '公开' : '私有' }}
                </el-tag>
              </span>
            </div>
            <div class="kb-actions">
              <el-button type="primary" size="small" @click="goToDocument(kb.id)">
                管理文档
              </el-button>
              <el-button type="success" size="small" @click="goToChat(kb.id)">
                开始问答
              </el-button>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </el-card>

    <!-- 创建/编辑知识库对话框 -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑知识库' : '新建知识库'" width="500px">
      <el-form :model="kbForm" label-width="80px">
        <el-form-item label="名称" prop="name" :rules="[
          { required: true, message: '请输入知识库名称', trigger: 'blur' }
        ]">
          <el-input v-model="kbForm.name" placeholder="请输入知识库名称" />
        </el-form-item>
        <el-form-item label="描述" prop="description">
          <el-input type="textarea" v-model="kbForm.description" placeholder="请输入知识库描述" :rows="3" />
        </el-form-item>
        <el-form-item label="是否公开">
          <el-switch v-model="kbForm.isPublic" active-text="公开" inactive-text="私有" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveKnowledgeBase" :loading="saving">确定</el-button>
      </template>
    </el-dialog>

    <!-- 删除确认对话框 -->
    <el-dialog v-model="deleteDialogVisible" title="确认删除" width="400px">
      <p>确定要删除知识库「{{ currentKb?.name }}」吗？删除后无法恢复，关联的所有文档和数据也将被删除。</p>
      <template #footer>
        <el-button @click="deleteDialogVisible = false">取消</el-button>
        <el-button type="danger" @click="confirmDelete" :loading="deleting">删除</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, MoreFilled } from '@element-plus/icons-vue'
import {
  getKnowledgeBaseList,
  createKnowledgeBase,
  updateKnowledgeBase,
  deleteKnowledgeBase
} from '@/api/knowledge'

const router = useRouter()
const knowledgeList = ref<any[]>([])
const dialogVisible = ref(false)
const deleteDialogVisible = ref(false)
const isEdit = ref(false)
const saving = ref(false)
const deleting = ref(false)
const currentKb = ref<any>(null)

const kbForm = ref({
  name: '',
  description: '',
  isPublic: false
})

// 获取知识库列表
const fetchKnowledgeList = async () => {
  try {
    knowledgeList.value = await getKnowledgeBaseList()
    // console.log(knowledgeList.value)
    // console.log(knowledgeList.value[0].id)
  } catch (error) {
    ElMessage.error('获取知识库列表失败')
  }
}

// 打开创建对话框
const openCreateDialog = () => {
  isEdit.value = false
  kbForm.value = {
    name: '',
    description: '',
    isPublic: false
  }
  dialogVisible.value = true
}

// 打开编辑对话框
const openEditDialog = (kb: any) => {
  isEdit.value = true
  currentKb.value = kb
  kbForm.value = {
    name: kb.name,
    description: kb.description || '',
    isPublic: kb.isPublic
  }
  dialogVisible.value = true
}

// 保存知识库
const saveKnowledgeBase = async () => {
  if (!kbForm.value.name.trim()) {
    ElMessage.error('请输入知识库名称')
    return
  }

  saving.value = true
  try {
    if (isEdit.value) {
      await updateKnowledgeBase(currentKb.value.id, kbForm.value)
      ElMessage.success('知识库更新成功')
    } else {
      await createKnowledgeBase(kbForm.value)
      ElMessage.success('知识库创建成功')
    }
    dialogVisible.value = false
    fetchKnowledgeList()
  } catch (error) {
    // 错误已在拦截器处理
  } finally {
    saving.value = false
  }
}

// 处理知识库操作
const handleKbAction = (command: string, kb: any) => {
  currentKb.value = kb
  switch (command) {
    case 'edit':
      openEditDialog(kb)
      break
    case 'document':
      goToDocument(kb.id)
      break
    case 'chat':
      goToChat(kb.id)
      break
    case 'delete':
      deleteDialogVisible.value = true
      break
  }
}

// 确认删除
const confirmDelete = async () => {
  if (!currentKb.value) return

  deleting.value = true
  try {
    await deleteKnowledgeBase(currentKb.value.id)
    ElMessage.success('知识库删除成功')
    deleteDialogVisible.value = false
    fetchKnowledgeList()
  } catch (error) {
    // 错误已在拦截器处理
  } finally {
    deleting.value = false
  }
}

// 跳转到文档管理
const goToDocument = (kbId: string) => {
  // console.log('doc manage' + kbId)
  router.push(`/document/${kbId}`)
}

// 跳转到问答页面
const goToChat = (kbId: string) => {
  router.push(`/chat/${kbId}`)
}

onMounted(() => {
  fetchKnowledgeList()
})
</script>

<style scoped>
.knowledge-page {
  padding: 20px;
}

.header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.kb-list {
  margin-top: 20px;
}

.kb-item {
  height: 100%;
  display: flex;
  flex-direction: column;
}

.kb-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.kb-name {
  font-weight: bold;
  font-size: 16px;
}

.more-icon {
  cursor: pointer;
  font-size: 18px;
  color: var(--el-text-color-regular);
}

.kb-description {
  color: var(--el-text-color-regular);
  margin-bottom: 15px;
  min-height: 40px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.kb-meta {
  display: flex;
  justify-content: space-between;
  margin-bottom: 15px;
  font-size: 14px;
  color: var(--el-text-color-secondary);
}

.kb-actions {
  margin-top: auto;
  display: flex;
  gap: 10px;
}
</style>
