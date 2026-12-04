-- Read state for the notification bell: per user, the newest in-app notification they have seen.
-- Unread = visible notifications with a larger id. One row per user also covers staff-wide messages,
-- which every admin/dispatcher shares but each reads on their own.
CREATE TABLE in_app_notification_seen (
    user_id      UUID PRIMARY KEY,
    last_seen_id BIGINT NOT NULL,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL
);
