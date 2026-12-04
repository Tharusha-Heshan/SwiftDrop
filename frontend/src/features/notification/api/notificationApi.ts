import { env } from '../../../config/env';
import { authorizedFetch } from '../../auth/api/authApi';
import { ApiError } from '../../customer/api/customerApi';

/** An in-app notification (the bell and the notifications page). Email and SMS messages are not listed in the app. */
export interface NotificationItem {
  id: number;
  deliveryId: number | null;
  trackingNumber: string | null;
  eventType: string;
  title: string;
  message: string;
  createdAt: string;
  /** False when it arrived after the user last opened the bell or the notifications page. */
  read: boolean;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  let response: Response;
  try {
    response = await authorizedFetch(`${env.apiUrl}${path}`, {
      ...init,
      headers: { 'Content-Type': 'application/json', ...init.headers },
    });
  } catch {
    throw new ApiError(0, `Cannot reach the SwiftDrop server at ${env.apiUrl}. Is the backend running?`);
  }
  if (!response.ok) {
    const problem = await response.json().catch(() => null);
    throw new ApiError(response.status, problem?.detail ?? 'Something went wrong. Please try again.', problem?.errors);
  }
  return (response.status === 204 ? undefined : await response.json()) as T;
}

/** The signed-in user's in-app notifications, newest first (works for every role). */
export function getNotifications(page = 0, size = 10): Promise<PageResponse<NotificationItem>> {
  return request<PageResponse<NotificationItem>>(`/api/me/notifications?page=${page}&size=${size}`);
}

/** UNREAD notification count for the bell badge. */
export function getNotificationCount(): Promise<{ count: number }> {
  return request<{ count: number }>('/api/me/notifications/count');
}

/** Fired after notifications are marked read, so every bell on the page refreshes its badge at once. */
export const NOTIFICATIONS_READ_EVENT = 'swiftdrop:notifications-read';

/** Marks notifications read up to the newest one the user was shown (never further, never backwards). */
export async function markNotificationsSeen(upToId: number): Promise<void> {
  await request<void>('/api/me/notifications/seen', { method: 'POST', body: JSON.stringify({ upToId }) });
  window.dispatchEvent(new Event(NOTIFICATIONS_READ_EVENT));
}
