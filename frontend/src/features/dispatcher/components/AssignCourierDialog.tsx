import { useState, type FormEvent } from 'react';
import { listCourierZones, listZones } from '../api/adminApi';
import type { CourierZone, DeliveryZone } from '../api/adminTypes';
import { assignCourier, listAssignableCouriers } from '../api/dispatcherApi';
import type { DispatchDelivery } from '../api/dispatcherTypes';
import { parcelSummary } from '../lib/format';
import { useDispatchData } from '../lib/useDispatchData';
import { courierZoneLabel, findCourierZone, zoneOfDistrict, zonesByCourier } from '../lib/zones';
import { ToneBadge } from './Badges';
import { Modal } from './Modal';
import { SkeletonLines } from './Skeleton';
import styles from './Dispatcher.module.css';

interface AssignCourierDialogProps {
  delivery: DispatchDelivery;
  onClose: () => void;
  /** Called after a successful (re)assignment with a message to show. */
  onAssigned: (message: string) => void;
}

async function loadZoneData(): Promise<{ courierZones: CourierZone[]; zones: DeliveryZone[] }> {
  const [courierZones, zones] = await Promise.all([listCourierZones(), listZones()]);
  return { courierZones, zones };
}

/**
 * Assign a courier, or reassign one. Only AVAILABLE couriers can be chosen (CourierRepository.findAvailableForAssignment),
 * lightest workload first. Reassigning ends the current assignment, so it asks for the reason the backend stores.
 * Each courier shows their delivery zone; couriers whose zone holds the pickup district come first (then the drop-off
 * district's), keeping the lightest-workload order within each group. Without zone data the list is as before.
 */
export function AssignCourierDialog({ delivery, onClose, onAssigned }: AssignCourierDialogProps) {
  const reassigning = delivery.courier !== null;
  const { data: couriers, error: loadError, loading } = useDispatchData(listAssignableCouriers, []);
  const [courierId, setCourierId] = useState<number>();
  const [reason, setReason] = useState('');
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);

  const { data: zoneData } = useDispatchData(loadZoneData, []);
  const courierZones = zonesByCourier(zoneData?.courierZones);
  const pickupZone = zoneOfDistrict(zoneData?.zones, delivery.pickup.district);
  const dropOffZone = zoneOfDistrict(zoneData?.zones, delivery.destination.district);
  const zoneOf = (c: { userId?: string; courierId: number }) => findCourierZone(courierZones, c);
  const rank = (c: { userId?: string; courierId: number }) => {
    const zoneId = zoneOf(c)?.zoneId;
    if (zoneId != null && zoneId === pickupZone?.id) return 0;
    if (zoneId != null && zoneId === dropOffZone?.id) return 1;
    return 2;
  };

  const choices = (couriers?.filter((c) => c.courierId !== delivery.courier?.courierId) ?? [])
    .map((c, order) => ({ c, order }))
    .sort((a, b) => rank(a.c) - rank(b.c) || a.order - b.order)
    .map(({ c }) => c);
  const reasonMissing = reassigning && !reason.trim();

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (courierId === undefined || reasonMissing) return;
    setSaving(true);
    setError(undefined);
    try {
      await assignCourier(delivery.id, courierId, reassigning ? reason : undefined);
      const name = couriers?.find((c) => c.courierId === courierId)?.name ?? 'The courier';
      onAssigned(`${name} is now assigned to ${delivery.trackingNumber}.`);
    } catch (reasonError) {
      setError(reasonError instanceof Error ? reasonError.message : 'Could not save the assignment. Please try again.');
      setSaving(false);
    }
  }

  const formId = `assign-${delivery.id}`;

  return (
    <Modal
      title={reassigning ? 'Reassign courier' : 'Assign courier'}
      subtitle={<><span className={styles.mono}>{delivery.trackingNumber}</span> · {delivery.pickup.city} → {delivery.destination.city} · {parcelSummary(delivery.parcels)}</>}
      onClose={onClose}
      footer={<>
        <button className={styles.secondaryButton} type="button" onClick={onClose}>Cancel</button>
        <button className={styles.primaryButton} type="submit" form={formId}
          disabled={saving || courierId === undefined || reasonMissing}>
          {saving ? 'Saving…' : reassigning ? 'Reassign' : 'Assign'}
        </button>
      </>}>
      <form id={formId} onSubmit={submit} className={styles.assignForm}>
        {reassigning && (
          <p className={styles.infoBox}>
            Currently assigned to <strong>{delivery.courier?.name}</strong>. Their assignment ends and stays in the delivery's history.
          </p>
        )}

        {zoneData && (
          <p className={styles.infoBox}>
            Pickup in <strong>{delivery.pickup.district || delivery.pickup.city}</strong>:{' '}
            {pickupZone ? <>{pickupZone.name} ({pickupZone.code})</> : 'no delivery zone covers it'}.
            {' '}Drop-off in <strong>{delivery.destination.district || delivery.destination.city}</strong>:{' '}
            {dropOffZone ? <>{dropOffZone.name} ({dropOffZone.code})</> : 'no delivery zone covers it'}.
          </p>
        )}

        <fieldset className={styles.courierChoices}>
          <legend>Available couriers</legend>
          {loading && !couriers && <SkeletonLines lines={3} label="Loading couriers…" />}
          {loadError && <p className={styles.errorBox} role="alert">{loadError}</p>}
          {couriers && choices.length === 0 && (
            <p className={styles.muted}>No other courier is available right now. Couriers marked Busy or Offline can't be assigned.</p>
          )}
          {choices.map((c) => (
            <label key={c.courierId} className={styles.courierChoice}>
              <input type="radio" name="courier" value={c.courierId} checked={courierId === c.courierId}
                onChange={() => setCourierId(c.courierId)} />
              <span>
                <strong>{c.name}</strong>
                <small>{[c.vehicleType, c.vehicleNumber].filter(Boolean).join(' · ') || 'No vehicle recorded'}</small>
                {zoneData && (
                  <small>
                    Zone: {courierZoneLabel(zoneOf(c))}
                  </small>
                )}
              </span>
              <span className={styles.choiceLoad}>
                {rank(c) === 0 && <ToneBadge tone="green">Pickup zone</ToneBadge>}
                {rank(c) === 1 && <ToneBadge tone="blue">Drop-off zone</ToneBadge>}
                {' '}{c.activeDeliveries} active {c.activeDeliveries === 1 ? 'delivery' : 'deliveries'}
              </span>
            </label>
          ))}
        </fieldset>

        {reassigning && (
          <label className={styles.field}>
            <span>Reason for reassignment</span>
            <textarea value={reason} onChange={(e) => setReason(e.target.value)} maxLength={500} rows={3} required
              placeholder="e.g. Courier reported a vehicle breakdown" />
            <small>{reason.length}/500</small>
          </label>
        )}

        {error && <p className={styles.errorBox} role="alert">{error}</p>}
      </form>
    </Modal>
  );
}
