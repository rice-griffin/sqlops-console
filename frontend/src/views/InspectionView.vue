<template>
  <div>
    <div class="card">
      <div class="card-title">
        健康检查项
        <el-select v-model="datasource" size="small" style="width: 180px; margin-right: 8px; float: right">
          <el-option v-for="s in sources" :key="s.name" :label="s.name" :value="s.name" />
        </el-select>
        <el-button size="small" style="float: right; margin-right: 8px" @click="load" :loading="loading">重新巡检</el-button>
        <el-button size="small" style="float: right; margin-right: 8px" @click="loadReport">查看报告</el-button>
      </div>
      <el-table :data="items" size="small" v-loading="loading">
        <el-table-column prop="item" label="检查项" width="180" />
        <el-table-column prop="value" label="实测值" width="140" />
        <el-table-column prop="threshold" label="阈值" width="180" />
        <el-table-column label="结论" width="110">
          <template #default="{ row }">
            <el-tag :type="tagType(row.level)" size="small" effect="plain">{{ row.level }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="advice" label="处理建议" />
      </el-table>
      <div class="tip">连接数、慢查询数来自定时采样窗口；大表与无主键表通过 information_schema 实时查询。</div>
    </div>

    <div class="card" v-if="report">
      <div class="card-title">Markdown 巡检报告</div>
      <pre class="code">{{ report }}</pre>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { inspection, inspectionReport, listDataSources } from '../api'

const sources = ref([])
const items = ref([])
const report = ref('')
const datasource = ref('local-mysql')
const loading = ref(false)

function tagType(level) {
  if (level === 'PASS') return 'success'
  if (level === 'FAIL') return 'danger'
  if (level === 'WARN') return 'warning'
  return 'info'
}

async function load() {
  loading.value = true
  try {
    items.value = await inspection(datasource.value) || []
  } catch (e) {
    ElMessage.warning(e.message)
  } finally {
    loading.value = false
  }
}

async function loadReport() {
  try {
    report.value = await inspectionReport(datasource.value) || ''
  } catch (e) {
    ElMessage.warning(e.message)
  }
}

watch(datasource, load)

onMounted(async () => {
  try {
    sources.value = await listDataSources() || []
  } catch (e) {
    sources.value = []
  }
  await load()
})
</script>

<style scoped>
.tip { margin-top: 12px; font-size: 12px; color: #8a97a8; }
.code { background: #f6f8fb; padding: 14px; border-radius: 6px; white-space: pre-wrap; font-size: 12px; line-height: 1.6; }
</style>
