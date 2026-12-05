import { useState } from 'react';
import { listCourierZones, listZones, setCourierZone } from '../api/adminApi';
import type { CourierZone, DeliveryZone } from '../api/adminTypes';
import { listCourierWorkloads } from '../api/dispatcherApi';
import type { CourierAvailability, CourierWorkload } from '../api/dispatcherTypes';
import { AvailabilityBadge } from '../components/Badges';
import { PageHeader } from '../components/DispatcherLayout';
import { Dropdown } from '../components/Dropdown';
import { FormDialog } from '../components/FormDialog';
import { findCourierZone, zonesByCourier } from '../lib/zones';
import { useToast } from '../lib/useToast';
import { availabilityLabels } from '../lib/format';
import { useDispatchData } from '../lib/useDispatchData';
import { EmptyState, LoadError } from '../components/States';
import { useUrlState } from '../lib/useUrlState';
import { SortHeader } from '../components/SortHeader';
import { useSort } from '../lib/useSort';
import { PersonName } from '../components/PersonName';
import { personName } from '../lib/names';
import styles from '../components/Dispatcher.module.css';

const AVAILABILITIES = Object.keys(availabilityLabels) as CourierAvailability[];

async function loadZoneData(): Promise<{ courierZones: CourierZone[]; zones: DeliveryZone[] }> {
  const [courierZones, zones] = await Promise.all([listCourierZones(), listZones()]);
  return { courierZones, zones };
}

/** Moves a courier to another active zone, or makes them Unassigned (then they can't be dispatched). */
function ChangeZoneDialog({ courier, current, zones, onClose, onSaved }: {
  courier: CourierWorkload;
  current: CourierZone;
  zones: readonly DeliveryZone[];
  onClose: () => void;
  onSaved: (message: string) => void;
}) {
  const [zoneId, setZoneId] = useState(current.zoneId === null ? '' : String(current.zoneId));
  const options = [
    { value: '', label: 'Unassigned (not dispatchable)' },
    // Inactive zones can't take couriers, but the current one stays listed so the dialog shows it
    ...zones.filter((z) => z.active || z.id === current.zoneId)
      .map((z) => ({ value: String(z.id), label: `${z.name} (${z.code})${z.active ? '' : ' · inactive'}` })),
  ];
  const name = personName(courier.name).display;
  return (
    <FormDialog title="Change delivery zone" subtitle={`${name} · now ${current.zoneName}`} submitLabel="Save zone"
      canSubmit={zoneId !== (current.zoneId === null ? '' : String(current.zoneId))}
      onClose={onClose}
      onSubmit={async () => {
        await setCourierZone(current.userId, zoneId ? Number(zoneId) : null);
        const picked = zones.find((z) => String(z.id) === zoneId);
        onSaved(picked ? `${name} now works in ${picked.name}.` : `${name} is now Unassigned.`);
      }}>
      <label className={styles.field}>
        <span>Delivery zone</span>
        <Dropdown value={zoneId} onChange={setZoneId} options={options} />
      </label>
    </FormDialog>
  );
}

export function CourierWorkloadsPage({ preview }: { preview: boolean }) {
  const [availability, setAvailability] = useUrlState<CourierAvailability | ''>('availability', '', ['', ...AVAILABILITIES]);
  const { data, error, loading, reload } = useDispatchData(() => listCourierWorkloads(availability || undefined), [availability]);
  const zoneData = useDispatchData(loadZoneData, []);
  const courierZones = zonesByCourier(zoneData.data?.courierZones);
  const [editing, setEditing] = useState<{ courier: CourierWorkload; current: CourierZone }>();
  const { showToast, toast } = useToast();
  const { rows, sort, toggle } = useSort(data, {
    courier: (c) => personName(c.name).display, vehicle: (c) => c.vehicleType,
    zone: (c) => findCourierZone(courierZones, c)?.zoneId == null ? '~' : findCourierZone(courierZones, c)?.zoneName ?? '~',
    availability: (c) => ({ AVAILABLE: 0, BUSY: 1, OFFLINE: 2 })[c.availability], active: (c) => c.activeDeliveries,
  });

  return (
    <>
      <PageHeader breadcrumb preview={preview} title="Courier Workloads"
        subtitle="Active deliveries per courier. Only Available couriers can be given new parcels." />

      <div className={styles.toolbar}>
        <label className={styles.select}>
          <span className={styles.visuallyHidden}>Availability</span>
          <Dropdown value={availability} onChange={(v) => setAvailability(v as CourierAvailability | '')}
            options={[{ value: '', label: 'All couriers' }, ...AVAILABILITIES.map((a) => ({ value: a, label: availabilityLabels[a] }))]} />
        </label>
      </div>

      {error && <LoadError message={error} onRetry={reload} />}
      {zoneData.error && <LoadError message={`Couriers' zones could not be loaded: ${zoneData.error}`} onRetry={zoneData.reload} />}

      <div className={styles.tableCard} aria-busy={loading}>
        <div className={styles.tableScroll}>
          <table className={styles.table}>
            <thead>
              <tr>
                <SortHeader label="Courier" column="courier" sort={sort} onSort={toggle} />
                <SortHeader label="Vehicle" column="vehicle" sort={sort} onSort={toggle} />
                <SortHeader label="Zone" column="zone" sort={sort} onSort={toggle} />
                <SortHeader label="Availability" column="availability" sort={sort} onSort={toggle} />
                <SortHeader label="Active" column="active" sort={sort} onSort={toggle} numeric />
                <th scope="col">Current parcels</th>
              </tr>
            </thead>
            <tbody>
              {rows?.map((c) => (
                <tr key={c.courierId}>
                  <td>
                    <PersonName name={c.name} id={c.userId ?? String(c.courierId)}>
                      <a className={styles.cellSub} href={`tel:${c.phoneNumber}`}>{c.phoneNumber}</a>
                    </PersonName>
                  </td>
                  <td>
                    {c.vehicleType ?? <span className={styles.muted}>—</span>}
                    {c.vehicleNumber && <small className={styles.cellSub}>{c.vehicleNumber}</small>}
                  </td>
                  <td>
                    {(() => {
                      const zone = findCourierZone(courierZones, c);
                      if (!zone) {
                        return zoneData.data
                          ? <span className={styles.muted} title="This courier has no courier profile yet, so no zone can be set.">No profile</span>
                          : <span className={styles.muted}>…</span>;
                      }
                      return <>
                        {zone.zoneId === null
                          ? <span className={styles.muted}>Unassigned</span>
                          : <>{zone.zoneName}<small className={styles.cellSub}>{zone.zoneCode}</small></>}
                        <button className={styles.linkButton} type="button"
                          onClick={() => setEditing({ courier: c, current: zone })}>Change zone</button>
                      </>;
                    })()}
                  </td>
                  <td><AvailabilityBadge availability={c.availability} /></td>
                  <td className={`${styles.numeric} ${styles.strongNumber}`}>{c.activeDeliveries}</td>
                  <td className={styles.trackingList}>
                    {c.currentTrackingNumbers.length ? c.currentTrackingNumbers.join(', ') : <span className={styles.muted}>—</span>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {data?.length === 0 && (
          <EmptyState icon="truck" title={availability ? 'No couriers with this availability' : 'No couriers yet'}
            action={availability && <button className={styles.secondaryButton} type="button" onClick={() => setAvailability('')}>Show all couriers</button>}>
            {availability ? 'Pick another availability to see more couriers.' : 'Approve couriers on the Courier Approvals page.'}
          </EmptyState>
        )}
      </div>

      {editing && zoneData.data && (
        <ChangeZoneDialog courier={editing.courier} current={editing.current} zones={zoneData.data.zones}
          onClose={() => setEditing(undefined)}
          onSaved={(message) => {
            setEditing(undefined);
            showToast(message);
          }} />
      )}
      {toast}
    </>
  );
}
