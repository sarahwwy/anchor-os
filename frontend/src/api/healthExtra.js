import { request } from './client'

export const healthExtraApi = {
  adjustMedicationStock(planId, data) {
    return request(`/api/health/medications/${planId}/stock`, {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  listMedicationStockLogs(planId) {
    return request(`/api/health/medications/${planId}/stock-logs`)
  },
}
