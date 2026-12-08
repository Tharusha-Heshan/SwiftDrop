-- Put assigned_zone back (V25 dropped it) so branches without V25 still start against the shared database: their
-- CourierProfile maps it (ddl-auto=validate). From V25 on, zone_id is the truth; assigned_zone is a read-only copy of
-- the zone's name ("Unassigned" without a zone) that CourierProfile keeps in step. Drop it once every branch has V25.

ALTER TABLE courier_profile ADD COLUMN assigned_zone VARCHAR(100) DEFAULT 'Unassigned' NOT NULL;

UPDATE courier_profile
SET assigned_zone = (SELECT z.name FROM delivery_zone z WHERE z.zone_id = courier_profile.zone_id)
WHERE zone_id IS NOT NULL;
