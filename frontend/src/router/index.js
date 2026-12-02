import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/', redirect: '/dashboard' },
  {
    path: '/dashboard',
    name: 'dashboard',
    component: () => import('../views/DashboardView.vue'),
    meta: { title: '总览看板' }
  },
  {
    path: '/datasources',
    name: 'datasources',
    component: () => import('../views/DataSourceView.vue'),
    meta: { title: '数据源管理' }
  },
  {
    path: '/tickets',
    name: 'tickets',
    component: () => import('../views/TicketView.vue'),
    meta: { title: 'SQL 工单' }
  },
  {
    path: '/slow-queries',
    name: 'slowQueries',
    component: () => import('../views/SlowQueryView.vue'),
    meta: { title: '慢查询分析' }
  },
  {
    path: '/inspection',
    name: 'inspection',
    component: () => import('../views/InspectionView.vue'),
    meta: { title: '健康巡检' }
  }
]

export default createRouter({
  history: createWebHistory(),
  routes
})
