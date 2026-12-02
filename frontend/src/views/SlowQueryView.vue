<template>
  <div>
    <div class="card">
      <div class="card-title">
        服务端慢日志 TopN
        <el-button size="small" style="float: right" @click="loadServer" :loading="loading">读取并聚合</el-button>
      </div>
      <el-table :data="stats" size="small" empty-text="未读取到慢日志文件，可在下方粘贴日志文本">
        <el-table-column prop="fingerprint" label="SQL 指纹" show-overflow-tooltip />
        <el-table-column prop="count" label="次数" width="90" />
        <el-table-column label="总耗时(ms)" width="130">
          <template #default="{ row }">{{ row.totalTimeMs.toFixed(2) }}</template>
        </el-table-column>
        <el-table-column label="平均耗时(ms)" width="140">
          <template #default="{ row }">{{ row.avgTimeMs.toFixed(2) }}</template>
        </el-table-column>
        <el-table-column prop="maxRowsExamined" label="最大扫描行数" width="140" />
      </el-table>
    </div>

    <div class="card">
      <div class="card-title">粘贴日志文本即时解析</div>
      <el-input v-model="logText" type="textarea" :rows="9" placeholder="# Time: ...&#10;# Query_time: 2.345678  Lock_time: 0.000123 Rows_sent: 1  Rows_examined: 1200000&#10;SELECT * FROM t_order WHERE user_id = 1001;" />
      <div style="margin-top: 12px">
        <el-button type="primary" size="small" @click="doParse" :loading="parsing">解析</el-button>
        <el-button size="small" @click="fillSample">填入示例</el-button>
        <span class="tip">字面量会归一化成占位符，同一模板的多条记录合并统计。</span>
      </div>
      <el-table :data="parsed" size="small" style="margin-top: 14px" v-if="parsed.length">
        <el-table-column prop="fingerprint" label="SQL 指纹" show-overflow-tooltip />
        <el-table-column prop="count" label="次数" width="90" />
        <el-table-column label="总耗时(ms)" width="130">
          <template #default="{ row }">{{ row.totalTimeMs.toFixed(2) }}</template>
        </el-table-column>
        <el-table-column prop="sampleSql" label="样例 SQL" show-overflow-tooltip />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { parseSlowLog, slowQueryTopN } from '../api'

const stats = ref([])
const parsed = ref([])
const logText = ref('')
const loading = ref(false)
const parsing = ref(false)

const SAMPLE = `# Time: 2026-11-20T10:15:03.123456Z
# User@Host: sqlops[sqlops] @ localhost []  Id:    42
# Query_time: 2.345678  Lock_time: 0.000123 Rows_sent: 1  Rows_examined: 1200000
SET timestamp=1732097703;
SELECT * FROM t_order WHERE user_id = 1001;
# Time: 2026-11-20T10:16:11.000000Z
# User@Host: sqlops[sqlops] @ localhost []  Id:    43
# Query_time: 1.100000  Lock_time: 0.000100 Rows_sent: 1  Rows_examined: 900000
SET timestamp=1732097771;
SELECT * FROM t_order WHERE user_id = 2002;`

function fillSample() {
  logText.value = SAMPLE
}

async function loadServer() {
  loading.value = true
  try {
    stats.value = await slowQueryTopN(10) || []
    if (!stats.value.length) ElMessage.info('服务端慢日志文件不存在或为空')
  } catch (e) {
    ElMessage.warning(e.message)
  } finally {
    loading.value = false
  }
}

async function doParse() {
  if (!logText.value.trim()) {
    ElMessage.warning('请先粘贴日志文本')
    return
  }
  parsing.value = true
  try {
    parsed.value = await parseSlowLog(logText.value, 10) || []
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    parsing.value = false
  }
}
</script>

<style scoped>
.tip { margin-left: 12px; font-size: 12px; color: #8a97a8; }
</style>
