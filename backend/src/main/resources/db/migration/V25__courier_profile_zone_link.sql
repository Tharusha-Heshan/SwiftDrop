-- Courier module: tie each courier to a real delivery zone (V17) instead of a free-text zone name.
-- zone_id NULL means "Unassigned": such couriers are left out of the eligible pool for dispatch.

ALTER TABLE courier_profile ADD COLUMN zone_id BIGINT;
ALTER TABLE courier_profile
    ADD CONSTRAINT fk_courier_profile_zone FOREIGN KEY (zone_id) REFERENCES delivery_zone (zone_id);

-- Carry over the old text where it names a zone: by zone name first, then by zone code (any letter case).
-- Text that names no zone (e.g. "Unassigned", "Colombo Central" with no such zone) becomes Unassigned.
UPDATE courier_profile
SET zone_id = (SELECT MIN(z.zone_id) FROM delivery_zone z
               WHERE LOWER(z.name) = LOWER(TRIM(courier_profile.assigned_zone)));
UPDATE courier_profile
SET zone_id = (SELECT MIN(z.zone_id) FROM delivery_zone z
               WHERE z.code = UPPER(TRIM(courier_profile.assigned_zone)))
WHERE zone_id IS NULL;

DROP INDEX idx_courier_profile_zone;
ALTER TABLE courier_profile DROP COLUMN assigned_zone;
CREATE INDEX idx_courier_profile_zone ON courier_profile (zone_id);
