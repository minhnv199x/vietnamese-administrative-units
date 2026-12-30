-- Canonical house-number label: Số nhà → Số
-- Recompute normalized_hash after rewriting normalized_address.
-- Safe to re-run.

UPDATE address
SET
    normalized_address = REPLACE(REPLACE(REPLACE(REPLACE(normalized_address,
        'Số Nhà : ', 'Số '),
        'Số nhà : ', 'Số '),
        'Số nhà ', 'Số '),
        'Số Nhà ', 'Số '),
    normalized_hash = SHA2(CONCAT(
        IFNULL(ward_code, ''),
        CHAR(10),
        TRIM(REPLACE(REPLACE(REPLACE(REPLACE(normalized_address,
            'Số Nhà : ', 'Số '),
            'Số nhà : ', 'Số '),
            'Số nhà ', 'Số '),
            'Số Nhà ', 'Số '))
    ), 256)
WHERE normalized_address IS NOT NULL
  AND (
        normalized_address LIKE '%Số nhà %'
     OR normalized_address LIKE '%Số Nhà %'
     OR normalized_address LIKE '%Số nhà : %'
     OR normalized_address LIKE '%Số Nhà : %'
  );
