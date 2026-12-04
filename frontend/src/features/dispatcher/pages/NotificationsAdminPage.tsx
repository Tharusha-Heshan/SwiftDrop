import { NotificationsPage } from '../../notification/pages/NotificationsPage';
import { PageHeader } from '../components/DispatcherLayout';

/** Admin/dispatcher in-app notifications: their own messages plus staff-wide ones (parcels to assign, failures). */
export function NotificationsAdminPage({ preview }: { preview: boolean }) {
  return (
    <>
      <PageHeader title="Notifications" subtitle="New parcels to assign, failed deliveries and other updates." />
      {preview
        ? <p>Sign in to see notifications. The development preview has no account.</p>
        : <NotificationsPage embedded />}
    </>
  );
}
