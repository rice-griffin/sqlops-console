<template>
  <div>
    <el-row :gutter="16">
      <el-col :span="6" v-for="card in cards" :key="card.label">
        <div class="card stat">
          <div class="stat-label">{{ card.label }}</div>
          <div class="stat-value">{{ card.value }}</div>
          <div class="stat-hint">{{ card.hint }}</div>
        </div>
      </el-col>
    </el-row>

    <div class="card">
      <div class="card-title">
        实例指标趋势
        <el-button size="small" style="float: right" @click="refresh" :loading="loading">立即采样</el-button>
      </div>
      <div ref="chartEl" style="height: 300px"></div>
      <el-empty v-if="!points.length" description="暂无采样数据，启动后端并等待一个采样周期" :image-size="60" />
    </div>

    <div class="card">
      <div class="card-title">巡检结论速览</div>
      <el-table :data="checks" size="small" empty-text="暂无巡检数据">
        <el-table-column prop="item" label="检查项" width="200" />
        <el-table-column prop="value" label="实测值" width="160" />
        <el-table-column prop="level" label="结论" width="120">
          <template #default="{ row }">
            <el-tag :type="tagType(row.level)" size="small" effect="plain">{{ row.level }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="advice" label="处理建议" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { ElMessage } from 'element-plus'
import { inspection, listMetrics, sampleMetrics } from '../api'

const points = ref([])
const checks = ref([])
const loading = ref(false)
const chartEl = ref(null)
let chart = null

const latest = computed(() => points.value.length ? points.value[points.value.length - 1] : null)
const cards = computed(() => [
  { label: '当前 QPS', value: latest.value ? latest.value.qps.toFixed(1) : '-', hint: '按 Questions 差值换算' },
  { label: '活跃连接', value: latest.value ? latest.value.threadsConnected : '-', hint: 'Threads_connected' },
  { label: '累计慢查询', value: latest.value ? latest.value.slowQueries : '-', hint: 'Slow_queries' },
  { label: '采样点', value: points.value.length, hint: '最近窗口内保留的点数' }
])

function tagType(level) {
  if (level === 'PASS') return 'success'
  if (level === 'FAIL') return 'danger'
  if (level === 'WARN') return 'warning'
  return 'info'
}

function renderChart() {
  if (!chartEl.value) return
  if (!chart) chart = echarts.init(chartEl.value)
  const labels = points.value.map(p => new Date(p.timestamp).toLocaleTimeString())
  chart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['QPS', '活跃连接'] },
    grid: { left: 50, right: 50, top: 40, bottom: 30 },
    xAxis: { type: 'category', data: labels, boundaryGap: false },
    yAxis: [
      { type: 'value', name: 'QPS' },
      { type: 'value', name: '连接数' }
    ],
    series: [
      { name: 'QPS', type: 'line', smooth: true, data: points.value.map(p => p.qps), areaStyle: { opacity: 0.08 } },
      { name: '活跃连接', type: 'line', yAxisIndex: 1, smooth: true, data: points.value.map(p => p.threadsConnected) }
    ]
  })
}

async function load() {
  try {
    points.value = await listMetrics(60) || []
  } catch (e) {
    points.value = []
  }
  try {
    checks.value = await inspection('local-mysql') || []
  } catch (e) {
    checks.value = []
  }
  await nextTick()
  renderChart()
}

async function refresh() {
  loading.value = true
  try {
    await sampleMetrics()
    await load()
    ElMessage.success('采样完成')
  } catch (e) {
    ElMessage.warning(e.message)
  } finally {
    loading.value = false
  }
}

function onResize() {
  if (chart) chart.resize()
}

onMounted(() => {
  load()
  window.addEventListener('resize', onResize)
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  if (chart) chart.dispose()
})
</script>

<style scoped>
.stat { min-height: 108px; }
.stat-label { font-size: 12px; color: #7a8899; }
.stat-value { font-size: 26px; font-weight: 600; color: #1f2d3d; margin: 8px 0 4px; }
.stat-hint { font-size: 11px; color: #9aa8b8; }
</style>
