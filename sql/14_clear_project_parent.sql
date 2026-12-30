-- KĐT / PROJECT is the top of the building tree and must not have a parent.
-- Safe to re-run.

UPDATE building
SET parent_building_id = NULL,
    updated_at = CURRENT_TIMESTAMP
WHERE building_type = 'PROJECT'
  AND parent_building_id IS NOT NULL;
