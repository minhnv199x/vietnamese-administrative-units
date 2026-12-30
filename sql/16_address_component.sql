-- Normalized address components for autocomplete.
-- Safe to re-run. Does not drop address / building libraries.

CREATE TABLE IF NOT EXISTS address_component (
    id INT NOT NULL AUTO_INCREMENT,
    address_id INT NOT NULL,
    ward_code VARCHAR(20) NOT NULL,
    component_type VARCHAR(40) NOT NULL,
    seq INT NOT NULL,
    label VARCHAR(80) NULL,
    value VARCHAR(255) NULL,
    text VARCHAR(500) NOT NULL,
    text_as_ci VARCHAR(500) COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (text) VIRTUAL,
    value_as_ci VARCHAR(255) COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (value) VIRTUAL,
    text_compact_as_ci VARCHAR(500) COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (REPLACE(text, ' ', '')) VIRTUAL,
    value_compact_as_ci VARCHAR(255) COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (REPLACE(value, ' ', '')) VIRTUAL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_address_component_seq (address_id, seq),
    KEY idx_address_component_address (address_id),
    KEY idx_address_component_type_text (component_type, text_as_ci),
    KEY idx_address_component_type_value (component_type, value_as_ci),
    KEY idx_address_component_type_text_compact (component_type, text_compact_as_ci),
    KEY idx_address_component_type_value_compact (component_type, value_compact_as_ci),
    KEY idx_address_component_ward_type (ward_code, component_type),
    CONSTRAINT fk_address_component_address FOREIGN KEY (address_id) REFERENCES address (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
