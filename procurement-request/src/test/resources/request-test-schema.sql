CREATE TABLE IF NOT EXISTS purchase_request (
 id BIGINT PRIMARY KEY, request_no VARCHAR(32) NOT NULL UNIQUE,
 applicant_id BIGINT NOT NULL, applicant_name VARCHAR(64) NOT NULL,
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
CREATE TABLE IF NOT EXISTS approval_process_instance (
 id BIGINT PRIMARY KEY, purchase_request_id BIGINT NOT NULL REFERENCES purchase_request(id),
 round_no INT NOT NULL, status VARCHAR(32) NOT NULL,
 started_at TIMESTAMP NOT NULL, ended_at TIMESTAMP,
 created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL,
 CONSTRAINT uk_api_request_round UNIQUE (purchase_request_id, round_no)
);
CREATE TABLE IF NOT EXISTS approval_task (
 id BIGINT PRIMARY KEY, process_instance_id BIGINT NOT NULL REFERENCES approval_process_instance(id),
 node_order INT NOT NULL, node_code VARCHAR(32) NOT NULL, node_name VARCHAR(64) NOT NULL,
 approver_id BIGINT NOT NULL, approver_name VARCHAR(64) NOT NULL, status VARCHAR(32) NOT NULL,
 activated_at TIMESTAMP, completed_at TIMESTAMP,
 created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL,
 CONSTRAINT uk_at_instance_order UNIQUE (process_instance_id, node_order)
);
CREATE TABLE IF NOT EXISTS approval_record (
 id BIGINT PRIMARY KEY, purchase_request_id BIGINT NOT NULL REFERENCES purchase_request(id),
 approval_task_id BIGINT NOT NULL REFERENCES approval_task(id),
 approver_id BIGINT NOT NULL, approver_name VARCHAR(64) NOT NULL, result VARCHAR(32) NOT NULL,
 comment VARCHAR(500), approved_at TIMESTAMP NOT NULL,
 created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS supplement_request (
 id BIGINT PRIMARY KEY, purchase_request_id BIGINT NOT NULL REFERENCES purchase_request(id),
 procurement_task_id BIGINT NOT NULL, source_event_id VARCHAR(64) NOT NULL UNIQUE,
 reason VARCHAR(500) NOT NULL, missing_items TEXT NOT NULL, status VARCHAR(32) NOT NULL,
 completed_at TIMESTAMP, created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS request_local_message (
 id BIGINT PRIMARY KEY, event_id VARCHAR(64) NOT NULL UNIQUE, event_type VARCHAR(64) NOT NULL,
 payload TEXT NOT NULL, send_status VARCHAR(32) NOT NULL, retry_count INT NOT NULL DEFAULT 0,
 next_retry_at TIMESTAMP, sent_at TIMESTAMP,
 created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS identity_user (
 id BIGINT PRIMARY KEY, account VARCHAR(64) NOT NULL UNIQUE, password VARCHAR(100) NOT NULL,
 username VARCHAR(64) NOT NULL, role_code VARCHAR(32) NOT NULL,
 created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL
);
MERGE INTO identity_user (id, account, password, username, role_code, created_at, updated_at) KEY(id) VALUES
 (2001, 'zhangsan', '$2a$10$I1o0lmXm9u/DW0/FoqBuHeKav2yaFL3kxzBleLnGWE30YunXIpPZK', '张三', 'EMPLOYEE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
 (2002, 'lisi', '$2a$10$I1o0lmXm9u/DW0/FoqBuHeKav2yaFL3kxzBleLnGWE30YunXIpPZK', '李主管', 'APPROVER', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
 (2003, 'wangwu', '$2a$10$I1o0lmXm9u/DW0/FoqBuHeKav2yaFL3kxzBleLnGWE30YunXIpPZK', '王部长', 'APPROVER', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
 (2004, 'zhaoliu', '$2a$10$I1o0lmXm9u/DW0/FoqBuHeKav2yaFL3kxzBleLnGWE30YunXIpPZK', '赵总', 'APPROVER', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
