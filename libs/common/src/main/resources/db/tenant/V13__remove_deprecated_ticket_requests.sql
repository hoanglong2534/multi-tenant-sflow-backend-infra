DO $$
BEGIN
    IF to_regclass('notifications') IS NOT NULL THEN
        DELETE FROM notifications
        WHERE type IN ('TRANSFER_REQUESTED', 'CANCEL_REQUESTED');
    END IF;

    IF to_regclass('role_permissions') IS NOT NULL THEN
        DELETE FROM role_permissions
        WHERE permission_code = 'TICKET_CANCEL';
    END IF;
END
$$;

DROP TABLE IF EXISTS transfer_requests;
DROP TABLE IF EXISTS cancel_requests;
