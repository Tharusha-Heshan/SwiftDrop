-- In-app notifications: the messages shown in each user's notification bell and notification page.
-- Kept apart from notification_log (the email/SMS delivery audit), so the app only ever lists in-app messages.
-- A row goes either to one user (recipient_user_id, the auth user id) or to every staff user (audience = 'STAFF').
CREATE TABLE in_app_notification (
    in_app_notification_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    recipient_user_id      UUID,
    audience               VARCHAR(20) CHECK (audience IN ('STAFF')),
    delivery_id            BIGINT REFERENCES delivery (delivery_id) ON DELETE SET NULL,
    tracking_number        VARCHAR(30),
    event_type             VARCHAR(50)  NOT NULL,
    title                  VARCHAR(255) NOT NULL,
    message                TEXT         NOT NULL,
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_in_app_notification_target CHECK (recipient_user_id IS NOT NULL OR audience IS NOT NULL)
);

CREATE INDEX idx_in_app_notification_recipient ON in_app_notification (recipient_user_id, created_at);
CREATE INDEX idx_in_app_notification_audience ON in_app_notification (audience, created_at);
