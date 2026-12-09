import { request } from './client'

export const calendarApi = {
  events(from, to, types = []) {
    const params = new URLSearchParams({ from, to })
    if (types.length) params.set('types', types.join(','))
    return request(`/api/calendar/events?${params.toString()}`)
  },
}
