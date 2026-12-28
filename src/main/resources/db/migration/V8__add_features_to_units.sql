ALTER TABLE units
    ADD COLUMN furnished        BOOLEAN NOT NULL DEFAULT FALSE AFTER floor_area,
    ADD COLUMN parking          BOOLEAN NOT NULL DEFAULT FALSE AFTER furnished,
    ADD COLUMN air_conditioning BOOLEAN NOT NULL DEFAULT FALSE AFTER parking,
    ADD COLUMN hot_water        BOOLEAN NOT NULL DEFAULT FALSE AFTER air_conditioning,
    ADD COLUMN pets_allowed     BOOLEAN NOT NULL DEFAULT FALSE AFTER hot_water;
