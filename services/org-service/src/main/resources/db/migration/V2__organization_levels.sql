CREATE TABLE IF NOT EXISTS org_levels (
    id BIGSERIAL PRIMARY KEY,
    level_name VARCHAR(100) NOT NULL UNIQUE,
    level_order INT NOT NULL CHECK (level_order BETWEEN 1 AND 5),
    description TEXT,
    CONSTRAINT uq_org_levels_order UNIQUE (level_order) DEFERRABLE INITIALLY DEFERRED
);

INSERT INTO org_levels (level_name, level_order)
SELECT seed.level_name, seed.level_order
FROM (VALUES ('Công ty', 1), ('Phòng ban', 2), ('Nhóm', 3))
    AS seed(level_name, level_order)
WHERE NOT EXISTS (
    SELECT 1
    FROM org_levels existing
    WHERE existing.level_order = seed.level_order
);

INSERT INTO org_levels (level_name, level_order)
SELECT 'Cấp ' || level_order, level_order
FROM generate_series(4, (SELECT greatest(coalesce(max(level), 3), 3) FROM departments)) AS levels(level_order)
WHERE level_order <= 5
  AND NOT EXISTS (
      SELECT 1
      FROM org_levels existing
      WHERE existing.level_order = levels.level_order
  );

ALTER TABLE departments ADD COLUMN IF NOT EXISTS level_id BIGINT;
ALTER TABLE departments ADD COLUMN IF NOT EXISTS deputy_manager_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE departments ADD COLUMN IF NOT EXISTS description TEXT;
UPDATE departments d SET level_id = l.id FROM org_levels l WHERE l.level_order = d.level AND d.level_id IS NULL;
ALTER TABLE departments ADD CONSTRAINT fk_departments_level
    FOREIGN KEY (level_id) REFERENCES org_levels(id) ON DELETE RESTRICT;
CREATE INDEX IF NOT EXISTS idx_departments_level_id ON departments(level_id);
