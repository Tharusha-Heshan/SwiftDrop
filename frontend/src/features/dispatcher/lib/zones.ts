import type { CourierZone, DeliveryZone } from '../api/adminTypes';

/** Couriers' zones by auth id (CourierZone.userId). */
export function zonesByCourier(rows: readonly CourierZone[] | undefined): Map<string, CourierZone> {
  return new Map((rows ?? []).map((row) => [row.userId, row]));
}

/**
 * A courier's zone row: by auth id, else (the development preview's sample couriers, which may have no auth id) by
 * sample-{courierId}, the key sampleAdminApi.ts uses. Undefined when the courier has no courier profile.
 */
export function findCourierZone(
  zones: ReadonlyMap<string, CourierZone>,
  courier: { userId?: string; courierId: number },
): CourierZone | undefined {
  return (courier.userId ? zones.get(courier.userId) : undefined) ?? zones.get(`sample-${courier.courierId}`);
}

/** The zone holding this district (each district is in one zone at most), if any. */
export function zoneOfDistrict(zones: readonly DeliveryZone[] | undefined, district: string): DeliveryZone | undefined {
  const wanted = district.trim().toLowerCase();
  return zones?.find((z) => z.districts.some((d) => d.toLowerCase() === wanted));
}

/** "Western Metro (WP)", or "Unassigned". */
export function courierZoneLabel(zone: CourierZone | undefined): string {
  if (!zone) return 'No courier profile';
  return zone.zoneId === null ? 'Unassigned' : `${zone.zoneName} (${zone.zoneCode})`;
}
