import type {
  Notification,
  NotificationPageResponse,
  NotificationPreference,
  NotificationUnreadCount,
} from '../types/notification'
import { apiRequest } from './apiClient'

export const notificationApi = {
  getNotifications(unreadOnly = false, page = 0, size = 10) {
    const parameters = new URLSearchParams({
      unreadOnly: String(unreadOnly),
      page: String(page),
      size: String(size),
    })

    return apiRequest<NotificationPageResponse>(
      `/api/v1/notifications?${parameters.toString()}`,
    )
  },

  getUnreadCount() {
    return apiRequest<NotificationUnreadCount>(
      '/api/v1/notifications/unread-count',
    )
  },

  markRead(notificationId: number) {
    return apiRequest<Notification>(
      `/api/v1/notifications/${notificationId}/read`,
      {
        method: 'PATCH',
      },
    )
  },

  markAllRead() {
    return apiRequest<{ markedCount: number }>(
      '/api/v1/notifications/read-all',
      {
        method: 'PATCH',
      },
    )
  },

  getPreferences() {
    return apiRequest<NotificationPreference>(
      '/api/v1/notifications/preferences',
    )
  },

  updatePreferences(request: NotificationPreference) {
    return apiRequest<NotificationPreference>(
      '/api/v1/notifications/preferences',
      {
        method: 'PUT',
        body: JSON.stringify(request),
      },
    )
  },
}