<template>
  <el-container class="layout">
    <el-aside width="220px" class="side">
      <div class="brand">
        <span class="brand-mark">SO</span>
        <div>
          <div class="brand-name">SQLOps Console</div>
          <div class="brand-sub">数据库管控平台</div>
        </div>
      </div>
      <el-menu :default-active="$route.path" router class="menu" :collapse-transition="false">
        <el-menu-item v-for="item in menus" :key="item.path" :index="item.path">
          <span>{{ item.title }}</span>
        </el-menu-item>
      </el-menu>
      <div class="side-foot">MySQL · StarRocks · ClickHouse</div>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="header-title">{{ $route.meta.title }}</div>
        <div class="header-right">
          <el-tag :type="pausedCount ? 'danger' : 'success'" effect="plain" size="small">
            {{ pausedCount ? `${pausedCount} 个实例暂停执行` : '全部实例正常' }}
          </el-tag>
        </div>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { pausedSources } from './api'

const menus = [
  { path: '/dashboard', title: '总览看板' },
  { path: '/datasources', title: '数据源管理' },
  { path: '/tickets', title: 'SQL 工单' },
  { path: '/slow-queries', title: '慢查询分析' },
  { path: '/inspection', title: '健康巡检' }
]

const pausedCount = ref(0)

onMounted(async () => {
  try {
    const data = await pausedSources()
    pausedCount.value = Object.keys(data || {}).length
  } catch (e) {
    pausedCount.value = 0
  }
})
</script>

<style>
* { box-sizing: border-box; }
body { margin: 0; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif; }
.layout { min-height: 100vh; }
.side { background: #1d2735; color: #e6edf5; display: flex; flex-direction: column; }
.brand { display: flex; align-items: center; gap: 10px; padding: 20px 16px; border-bottom: 1px solid #2b3849; }
.brand-mark { width: 34px; height: 34px; border-radius: 8px; background: #2f7df1; display: flex; align-items: center; justify-content: center; font-weight: 700; font-size: 14px; }
.brand-name { font-size: 14px; font-weight: 600; letter-spacing: .2px; }
.brand-sub { font-size: 11px; color: #8ea0b8; margin-top: 2px; }
.menu { background: transparent; border-right: none; flex: 1; }
.menu .el-menu-item { color: #b8c6d8; }
.menu .el-menu-item.is-active { background: #26364c; color: #fff; }
.side-foot { padding: 16px; font-size: 11px; color: #6f829a; border-top: 1px solid #2b3849; }
.header { background: #fff; border-bottom: 1px solid #e8edf3; display: flex; align-items: center; justify-content: space-between; }
.header-title { font-size: 16px; font-weight: 600; color: #1f2d3d; }
.main { background: #f4f7fb; padding: 20px; }
.card { background: #fff; border-radius: 8px; padding: 16px; margin-bottom: 16px; border: 1px solid #e8edf3; }
.card-title { font-size: 14px; font-weight: 600; color: #1f2d3d; margin-bottom: 12px; }
</style>
