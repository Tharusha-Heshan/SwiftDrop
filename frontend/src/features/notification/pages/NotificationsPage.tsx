import { useEffect, useState } from 'react';
import { getNotifications, markNotificationsSeen, type NotificationItem, type PageResponse } from '../api/notificationApi';
import { Icon } from '../../../shared/ui/Icon';
import styles from './NotificationsPage.module.css';

/** The signed-in user's in-app notifications (any role). Email and SMS copies are not shown in the app. */
export function NotificationsPage({ embedded = false }: { embedded?: boolean }) {
  // "Show older": page 0 first, then each next page of 10 is added under the list (same backend paging)
  const [data, setData] = useState<PageResponse<NotificationItem> | null>(null);
  const [items, setItems] = useState<NotificationItem[]>([]);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState('');

  const loadPage = async (pageNumber: number) => {
    if (pageNumber === 0) setLoading(true); else setLoadingMore(true);
    setError('');
    try {
      const res = await getNotifications(pageNumber, 10);
      setData(res);
      // keep earlier pages; skip any item already shown (a new alert can shift the pages)
      setItems((old) => pageNumber === 0 ? res.content : [...old, ...res.content.filter((n) => !old.some((o) => o.id === n.id))]);
      // Viewing the list reads it: up to the newest message on screen (unread ones stay highlighted on this visit)
      const newest = res.content[0];
      if (pageNumber === 0 && newest && !newest.read) {
        void markNotificationsSeen(newest.id).catch(() => undefined);
      }
    } catch {
      setError('Could not load notifications. Please try again.');
    } finally {
      setLoading(false);
      setLoadingMore(false);
    }
  };

  useEffect(() => {
    // Data fetch when the page number changes; state is set by the request (the first loading flag is already true)
    // eslint-disable-next-line react-hooks/set-state-in-effect
    void loadPage(page);
  }, [page]);

  const hasMore = data !== null && data.page < data.totalPages - 1;

  const formatDate = (isoString: string) => {
    try {
      const d = new Date(isoString);
      return d.toLocaleString(undefined, {
        month: 'short',
        day: 'numeric',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
      });
    } catch {
      return isoString;
    }
  };


  return (
    <div className={styles.container}>
      <main className={styles.mainContent}>
        {!embedded && (
          <div className={styles.header}>
            <div className={styles.titleArea}>
              <h2>Notifications</h2>
              <p className={styles.subtitle}>Updates about your deliveries, newest first.</p>
            </div>
          </div>
        )}

        <div className={styles.card}>
          {loading ? (
            <div className={styles.skeleton} role="status"><span className={styles.srOnly}>Loading…</span><i /><i /><i /></div>
          ) : error && items.length === 0 ? (
            <div className={styles.emptyState} role="alert"><strong>Something went wrong</strong><p>{error}</p></div>
          ) : items.length === 0 ? (
            <div className={styles.emptyState}>
              <span className={styles.emptyIcon}><Icon name="bell" size={26} /></span>
              <strong>No notifications yet</strong>
              <p>You will see an update here whenever one of your deliveries changes.</p>
            </div>
          ) : (
            <ul className={styles.feed}>
              {items.map((item) => (
                <li key={item.id} className={`${styles.item} ${item.read ? '' : styles.unread}`}>
                  <span className={styles.channelIcon}>
                    <Icon name="bell" size={18} />
                  </span>
                  <div className={styles.itemBody}>
                    <div className={styles.itemTop}>
                      <strong className={styles.subjectText}>
                        {item.title}
                        {!item.read && <span className={styles.newPill}>New</span>}
                      </strong>
                      <time className={styles.dateCol} dateTime={item.createdAt}>{formatDate(item.createdAt)}</time>
                    </div>
                    <p className={styles.bodyText}>{item.message}</p>
                    {item.trackingNumber && (
                      <div className={styles.itemMeta}>
                        <span className={styles.trackingNumber}>{item.trackingNumber}</span>
                      </div>
                    )}
                  </div>
                </li>
              ))}
            </ul>
          )}

          {items.length > 0 && (
            <div className={styles.pagination}>
              <span className={styles.pageInfo} aria-live="polite">
                Showing {items.length} of {data?.totalElements ?? items.length}
              </span>
              {hasMore ? (
                <button type="button" className={styles.pageBtn} disabled={loadingMore} onClick={() => setPage((p) => p + 1)}>
                  {loadingMore ? 'Loading…' : 'Show older'}
                </button>
              ) : (
                <span className={styles.pageInfo}>That's everything</span>
              )}
            </div>
          )}
          {error && items.length > 0 && <p className={styles.inlineError} role="alert">{error}</p>}
        </div>
      </main>
    </div>
  );
}

