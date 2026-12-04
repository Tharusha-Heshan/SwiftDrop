import { useEffect, useRef, useState } from 'react';
import {
  getNotificationCount,
  getNotifications,
  markNotificationsSeen,
  NOTIFICATIONS_READ_EVENT,
  type NotificationItem,
} from '../api/notificationApi';
import styles from './NotificationDropdown.module.css';

interface NotificationBellProps {
  onViewAll?: () => void;
}

export function NotificationBell({ onViewAll }: NotificationBellProps) {
  const [isOpen, setIsOpen] = useState(false);
  const [count, setCount] = useState<number>(0);
  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [loading, setLoading] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);
  // "Now" for the "5m ago" labels: read once, then updated by the poll timer (reading the clock while rendering
  // would give a different answer on every render)
  const [now, setNow] = useState(() => Date.now());

  // Load count on mount and periodically
  const refreshCount = async () => {
    try {
      const data = await getNotificationCount();
      setCount(data.count);
    } catch {
      // Ignore count fetch errors if server is restarting
    }
  };

  useEffect(() => {
    // refreshCount() only sets state after an await (a data fetch), which is what effects are for
    // eslint-disable-next-line react-hooks/set-state-in-effect
    void refreshCount();
    const interval = setInterval(() => {
      setNow(Date.now());
      void refreshCount();
    }, 20000); // 20s poll for updates
    // Read somewhere else (the notifications page, another bell): update the badge now, not at the next poll
    const onRead = () => void refreshCount();
    window.addEventListener(NOTIFICATIONS_READ_EVENT, onRead);
    return () => {
      clearInterval(interval);
      window.removeEventListener(NOTIFICATIONS_READ_EVENT, onRead);
    };
  }, []);

  // Close dropdown when clicking outside
  useEffect(() => {
    function handleClickOutside(event: MouseEvent) {
      if (containerRef.current && !containerRef.current.contains(event.target as Node)) {
        setIsOpen(false);
      }
    }
    if (isOpen) {
      document.addEventListener('mousedown', handleClickOutside);
    }
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, [isOpen]);

  // Load items when dropdown is opened
  const toggleDropdown = async () => {
    if (!isOpen) {
      setLoading(true);
      setIsOpen(true);
      try {
        const data = await getNotifications(0, 5);
        setNotifications(data.content);
        // Opening the bell reads everything up to the newest message shown; the items keep their "unread" look
        // until the dropdown is opened again
        const newest = data.content[0];
        if (newest && !newest.read) {
          setCount(0);
          await markNotificationsSeen(newest.id).catch(() => refreshCount());
        }
      } catch {
        // error handling
      } finally {
        setLoading(false);
      }
    } else {
      setIsOpen(false);
    }
  };

  const formatRelativeTime = (isoString: string) => {
    try {
      const date = new Date(isoString);
      const diffMs = now - date.getTime();
      const diffMin = Math.floor(diffMs / 60000);
      if (diffMin < 1) return 'Just now';
      if (diffMin < 60) return `${diffMin}m ago`;
      const diffHours = Math.floor(diffMin / 60);
      if (diffHours < 24) return `${diffHours}h ago`;
      return date.toLocaleDateString(undefined, { month: 'short', day: 'numeric' });
    } catch {
      return '';
    }
  };

  return (
    <div className={styles.container} ref={containerRef}>
      <button
        type="button"
        className={`${styles.bellButton} ${isOpen ? styles.bellButtonActive : ''}`}
        aria-label="Notifications"
        aria-expanded={isOpen}
        onClick={() => void toggleDropdown()}
        title={count > 0 ? `${count} unread notifications` : 'Notifications'}
      >
        <svg
          width="20"
          height="20"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
          aria-hidden="true"
        >
          <path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9" />
          <path d="M10.3 21a1.94 1.94 0 0 0 3.4 0" />
        </svg>

        {count > 0 && <span className={styles.badge}>{count > 99 ? '99+' : count}</span>}
      </button>

      {isOpen && (
        <div className={styles.dropdown}>
          <div className={styles.header}>
            <h3>Notifications</h3>
          </div>

          <div className={styles.list}>
            {loading ? (
              <div className={styles.empty}>Loading notifications...</div>
            ) : notifications.length === 0 ? (
              <div className={styles.empty}>No notifications yet.</div>
            ) : (
              notifications.map((n) => (
                <div key={n.id} className={`${styles.item} ${n.read ? '' : styles.unread}`}>
                  <div className={styles.itemTop}>
                    <span className={styles.subject}>
                      {!n.read && <span className={styles.unreadDot} aria-label="Unread" />}
                      {n.title}
                    </span>
                    <span className={styles.time}>{formatRelativeTime(n.createdAt)}</span>
                  </div>
                  <div className={styles.content}>{n.message}</div>
                </div>
              ))
            )}
          </div>

          {onViewAll && (
            <div className={styles.footer}>
              <button
                type="button"
                className={styles.footerButton}
                onClick={() => {
                  setIsOpen(false);
                  onViewAll();
                }}
              >
                View all notifications
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
}

