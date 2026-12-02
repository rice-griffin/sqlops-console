import axios from 'axios'

const http = axios.create({
  baseURL: '/api',
  timeout: 15000,
  headers: { 'Content-Type': 'application/json' }
})

http.interceptors.response.use(
  response => {
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code !== 0) {
        return Promise.reject(new Error(body.message || '请求失败'))
      }
      return body.data
    }
    return body
  },
  error => Promise.reject(new Error(error.message || '网络异常'))
)

export const listDataSources = () => http.get('/datasources')
export const registerDataSource = payload => http.post('/datasources', payload)
export const probeDataSource = name => http.post(`/datasources/${encodeURIComponent(name)}/probe`)

export const previewAudit = payload => http.post('/audit/preview', payload)
export const listRules = () => http.get('/audit/rules')

export const listTickets = () => http.get('/tickets')
export const submitTicket = payload => http.post('/tickets', payload)
export const executeTicket = id => http.post(`/tickets/${id}/execute`)
export const rollbackTicket = id => http.post(`/tickets/${id}/rollback`)

export const listMetrics = (limit = 60) => http.get('/metrics', { params: { limit } })
export const sampleMetrics = () => http.post('/metrics/sample')
export const slowQueryTopN = (limit = 10) => http.get('/observability/slow-queries', { params: { limit } })
export const parseSlowLog = (content, limit = 10) =>
  http.post('/observability/slow-queries/parse', content, {
    headers: { 'Content-Type': 'text/plain' },
    params: { limit }
  })

export const inspection = datasource => http.get('/health/inspection', { params: { datasource } })
export const inspectionReport = datasource =>
  http.get('/health/report', { params: { datasource }, transformResponse: [data => data] })
export const pausedSources = () => http.get('/alerts/paused')
export const alertThresholds = () => http.get('/alerts/rules')

export default http
