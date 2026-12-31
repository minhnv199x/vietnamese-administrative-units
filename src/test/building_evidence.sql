SELECT b.ward_code, HEX(b.name), HEX(ba.alias_raw), '', '', 0
FROM building b JOIN building_alias ba ON ba.building_id=b.id
UNION ALL
SELECT a.ward_code, HEX(c.value), '', HEX(COALESCE(h.value,'')), HEX(s.value), COUNT(DISTINCT a.id)
FROM address_component c
JOIN address a ON a.id=c.address_id AND a.ward_code=c.ward_code
JOIN address_component s ON s.address_id=a.id AND s.component_type='STREET'
LEFT JOIN address_component h ON h.address_id=a.id AND h.component_type='HOUSE_NUMBER'
WHERE c.component_type IN ('BUILDING','COMPLEX','PROJECT') AND c.value IS NOT NULL AND s.value IS NOT NULL
GROUP BY a.ward_code,c.value,h.value,s.value;
