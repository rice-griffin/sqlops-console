<template>
  <div>
    <div class="card">
      <div class="card-title">
        纳管实例
        <el-button type="primary" size="small" style="float: right" @click="dialogVisible = true">注册数据源</el-button>
        <el-button size="small" style="float: right; margin-right: 8px" @click="load">刷新</el-button>
      </div>
      <el-table :data="sources" size="small" v-loading="loading">
        <el-table-column prop="name" label="名称" width="160" />
        <el-table-column prop="type" label="类型" width="120" />
        <el-table-column prop="jdbcUrl" label="JDBC 地址" show-overflow-tooltip />
        <el-table-column prop="username" label="账号" width="120" />
        <el-table-column label="网络状态" width="140">
          <template #default="{ row }">
            <el-tag :type="row.status === 'TCP_REACHABLE' ? 'success' : 'danger'" size="small" effect="plain">
              {{ row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="doProbe(row.name)">探活</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="tip">三类实例都通过 MySQL 协议端口接入，端口留空时自动使用各类型默认值。</div>
    </div>

    <el-dialog v-model="dialogVisible" title="注册数据源" width="520px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="名称"><el-input v-model="form.name" placeholder="例如 report-mysql" /></el-form-item>
        <el-form-item label="类型">
          <el-select v-model="form.type" style="width: 100%">
            <el-option label="MySQL" value="MYSQL" />
            <el-option label="StarRocks" value="STARROCKS" />
            <el-option label="ClickHouse" value="CLICKHOUSE" />
          </el-select>
        </el-form-item>
        <el-form-item label="主机"><el-input v-model="form.host" placeholder="127.0.0.1" /></el-form-item>
        <el-form-item label="端口"><el-input v-model.number="form.port" placeholder="留空使用默认端口" /></el-form-item>
        <el-form-item label="库名"><el-input v-model="form.schemaName" /></el-form-item>
        <el-form-item label="账号"><el-input v-model="form.username" /></el-form-item>
        <el-form-item label="口令"><el-input v-model="form.password" type="password" show-password /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="doRegister" :loading="submitting">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listDataSources, probeDataSource, registerDataSource } from '../api'

const sources = ref([])
const loading = ref(false)
const submitting = ref(false)
const dialogVisible = ref(false)
const form = reactive({
  name: '', type: 'MYSQL', host: '127.0.0.1', port: null,
  schemaName: '', username: '', password: ''
})

async function load() {
  loading.value = true
  try {
    sources.value = await listDataSources() || []
  } catch (e) {
    ElMessage.warning(e.message)
  } finally {
    loading.value = false
  }
}

async function doProbe(name) {
  try {
    const result = await probeDataSource(name)
    ElMessage[result.online ? 'success' : 'error'](`${name} 探活${result.online ? '成功' : '失败'}`)
  } catch (e) {
    ElMessage.warning(e.message)
  }
}

async function doRegister() {
  submitting.value = true
  try {
    await registerDataSource({ ...form, port: form.port || null })
    ElMessage.success('注册成功')
    dialogVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.tip { margin-top: 12px; font-size: 12px; color: #8a97a8; }
</style>
