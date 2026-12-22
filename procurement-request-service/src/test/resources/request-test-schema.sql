CREATE TABLE IF NOT EXISTS purchase_request (
 id BIGINT PRIMARY KEY, request_no VARCHAR(32) NOT NULL UNIQUE,
 applicant_id BIGINT NOT NULL, applicant_name VARCHAR(64) NOT NULL,
 department_id BIGINT NOT NULL, department_name VARCHAR(128) NOT NULL,
 reason VARCHAR(500), status VARCHAR(32) NOT NULL, submitted_at TIMESTAMP,
 created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL, version INT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS purchase_request_item (
 id BIGINT PRIMARY KEY, purchase_request_id BIGINT NOT NULL REFERENCES purchase_request(id),
 item_name VARCHAR(128) NOT NULL CHECK (item_name <> 'FAIL'), specification VARCHAR(255),
 quantity DECIMAL(18,3) NOT NULL CHECK (quantity > 0), unit VARCHAR(32) NOT NULL,
 created_at TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS purchase_request_number_counter (
 number_date DATE PRIMARY KEY, current_value INT NOT NULL
);