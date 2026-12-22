-- Normalize building match keys: strip spaces so "gemek 2" ≡ "gemek2".
-- Run after 07_create_building_library.sql. Safe to re-run.

UPDATE building
SET match_key = REPLACE(match_key, ' ', '')
WHERE match_key LIKE '% %';

UPDATE building_alias
SET alias_normalized = REPLACE(alias_normalized, ' ', '')
WHERE alias_normalized LIKE '% %';

-- Merge duplicate PENDING rows that now share (ward, role, key): keep lowest id, mark others MERGED.
-- Review VERIFIED collisions manually before merging.

UPDATE building AS loser
INNER JOIN building AS keeper
  ON keeper.ward_code = loser.ward_code
 AND keeper.match_role = loser.match_role
 AND keeper.match_key = loser.match_key
 AND keeper.id < loser.id
 AND keeper.building_status IN ('PENDING', 'VERIFIED')
 AND loser.building_status = 'PENDING'
 AND loser.merged_into_building_id IS NULL
SET loser.building_status = 'MERGED',
    loser.merged_into_building_id = keeper.id,
    loser.updated_at = CURRENT_TIMESTAMP(6);

-- Move aliases from merged losers onto the keeper (ignore raw collisions).
INSERT IGNORE INTO building_alias (building_id, alias_raw, alias_normalized, match_role, source, usage_count, created_at)
SELECT loser.merged_into_building_id, a.alias_raw, a.alias_normalized, a.match_role, a.source, a.usage_count, a.created_at
FROM building_alias a
INNER JOIN building loser ON loser.id = a.building_id
WHERE loser.building_status = 'MERGED'
  AND loser.merged_into_building_id IS NOT NULL;
