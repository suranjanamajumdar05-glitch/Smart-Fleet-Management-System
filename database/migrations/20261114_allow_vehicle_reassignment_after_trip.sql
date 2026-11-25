-- Apply manually after deploying the assignment lifecycle backend change.
-- Keep assignment history while allowing only one ACTIVE assignment per driver
-- and per vehicle at a time.
BEGIN;

ALTER TABLE public.driver_vehicle_assignments
    DROP CONSTRAINT IF EXISTS uk_assignment_driver_day,
    DROP CONSTRAINT IF EXISTS uk_assignment_vehicle_day;

-- In some databases these were created as standalone unique indexes rather
-- than table constraints, so dropping constraints alone does not remove them.
DROP INDEX IF EXISTS public.uk_assignment_driver_day;
DROP INDEX IF EXISTS public.uk_assignment_vehicle_day;

-- Close stale ACTIVE assignments whose trips are all already completed.
UPDATE public.driver_vehicle_assignments a
SET status = 'COMPLETED',
    end_time = COALESCE(
        a.end_time,
        (
            SELECT MAX(t.end_time)
            FROM public.trips t
            WHERE t.assignment_id = a.assignment_id
              AND UPPER(t.status) = 'COMPLETED'
        ),
        CURRENT_TIMESTAMP
    )
WHERE UPPER(a.status) = 'ACTIVE'
  AND EXISTS (
      SELECT 1
      FROM public.trips t
      WHERE t.assignment_id = a.assignment_id
        AND UPPER(t.status) = 'COMPLETED'
  )
  AND NOT EXISTS (
      SELECT 1
      FROM public.trips t
      WHERE t.assignment_id = a.assignment_id
        AND COALESCE(UPPER(t.status), '') <> 'COMPLETED'
  );

UPDATE public.driver_vehicle_assignments
SET status = 'ACTIVE'
WHERE UPPER(status) = 'ACTIVE';

CREATE UNIQUE INDEX IF NOT EXISTS uq_assignment_active_driver
    ON public.driver_vehicle_assignments (driver_id)
    WHERE UPPER(status) = 'ACTIVE';

CREATE UNIQUE INDEX IF NOT EXISTS uq_assignment_active_vehicle
    ON public.driver_vehicle_assignments (vehicle_id)
    WHERE UPPER(status) = 'ACTIVE';

COMMIT;
