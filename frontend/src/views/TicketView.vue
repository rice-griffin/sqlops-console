<template>
  <div>
    <div class="card">
      <div class="card-title">提交变更工单</div>
      <el-form :model="form" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="目标实例">
              <el-select v-model="form.datasource" style="width: 100%">
                <el-option v-for="s in sources" :key="s.name" :label="s.name" :value="s.name" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="提交人"><el-input v-model="form.applicant" placeholder="工号或姓名" /></el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="SQL">
          <el-input v-model="form.sql" type="textarea" :rows="4"
                    placeholder="UPDATE t_order SET status = 1 WHERE id = 1001" />
        </el-form-item>
        <el-form-item>
          <el-button @click="doPreview" :loading="previewing">审核预览</el-button>
          <el-button type="primary" @click="doSubmit" :loading="submitting">提交工单</el-button>
          <span class="tip">一次只提交一条语句；被拦截的工单不会进入执行队列。</span>
        </el-form-item>
      </el-form>

      <div v-if="audit" class="audit">
        <el-tag :type="audit.approved ? 'success' : 'danger'" effect="dark" size="small">
          {{ audit.approved ? '允许执行' : '已拦截' }}
        </el-tag>
        <span class="audit-summary">{{ audit.summary }}</span>
        <el-table :data="audit.findings" size="small" style="margin-top: 10px">
          <el-table-column prop="code" label="规则" width="200" />
          <el-table-column prop="level" label="等级" width="90" />
          <el-table-column prop="message" label="结论" />
        </el-table>
      </div>
    </div>

    <div class="card">
      <div class="card-title">
        工单记录
        <el-button size="small" style="float: right" @click="load">刷新</el-button>
      </div>
      <el-table :data="tickets" size="small" v-loading="loading">
        <el-table-column prop="id" label="#" width="60" />
        <el-table-column prop="datasource" label="实例" width="130" />
        <el-table-column prop="sqlType" label="类型" width="90" />
        <el-table-column prop="sqlText" label="SQL" show-overflow-tooltip />
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small" effect="plain">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="riskLevel" label="风险" width="90" />
        <el-table-column prop="auditSummary" label="审核结论" show-overflow-tooltip />
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <el-button link type="primary" size="small" :disabled="row.status !== 'APPROVED'"
                       @click="doExecute(row.id)">执行</el-button>
            <el-button link type="warning" size="small" :disabled="!row.rollbackSql || row.rollbackSql.startsWith('--')"
                       @click="doRollback(row.id)">回滚</el-button>
            <el-button link size="small" @click="showRollback(row.rollbackSql)">查看语句</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="rollbackVisible" title="回滚语句" width="620px">
      <pre class="code">{{ rollbackText }}</pre>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  executeTicket, listDataSources, listTickets, previewAudit, rollbackTicket, submitTicket
} from '../api'

const sources = ref([])
const tickets = ref([])
const audit = ref(null)
const loading = ref(false)
const previewing = ref(false)
const submitting = ref(false)
const rollbackVisible = ref(false)
const rollbackText = ref('')
const form = reactive({ datasource: 'local-mysql', applicant: 'yuan', sql: '' })

function statusType(status) {
  if (['SUCCEEDED', 'APPROVED'].includes(status)) return 'success'
  if (['REJECTED', 'FAILED'].includes(status)) return 'danger'
  if (status === 'ROLLED_BACK') return 'warning'
  return 'info'
}

async function load() {
  loading.value = true
  try {
    tickets.value = await listTickets() || []
  } catch (e) {
    ElMessage.warning(e.message)
  } finally {
    loading.value = false
  }
  try {
    sources.value = await listDataSources() || []
  } catch (e) {
    sources.value = []
  }
}

async function doPreview() {
  previewing.value = true
  try {
    audit.value = await previewAudit({ ...form })
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    previewing.value = false
  }
}

async function doSubmit() {
  submitting.value = true
  try {
    const ticket = await submitTicket({ ...form })
    audit.value = null
    ElMessage.success(`工单 ${ticket.id} 已创建，状态 ${ticket.status}`)
    await load()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

function showRollback(text) {
  rollbackText.value = text || '暂无回滚语句'
  rollbackVisible.value = true
}

async function doExecute(id) {
  try {
    const result = await executeTicket(id)
    ElMessage[result.success ? 'success' : 'error'](result.message)
    await load()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function doRollback(id) {
  try {
    const result = await rollbackTicket(id)
    ElMessage[result.success ? 'success' : 'error'](result.message)
    await load()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

onMounted(load)
</script>

<style scoped>
.tip { margin-left: 12px; font-size: 12px; color: #8a97a8; }
.audit { border-top: 1px solid #e8edf3; padding-top: 14px; }
.audit-summary { margin-left: 10px; font-size: 13px; color: #4a5a6d; }
.code { background: #f6f8fb; padding: 12px; border-radius: 6px; white-space: pre-wrap; font-size: 12px; }
</style>
