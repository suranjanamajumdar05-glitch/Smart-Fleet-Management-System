-- Review and apply manually if Hibernate schema auto-update is disabled.
-- Dashboard readings remain the canonical analysis input; evidence also keeps
-- the exact hardcoded odometer/fuel values alongside the uploaded photo.
ALTER TABLE public.evidence
    ADD COLUMN IF NOT EXISTS odometer_km DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS fuel_level_percent DOUBLE PRECISION;
