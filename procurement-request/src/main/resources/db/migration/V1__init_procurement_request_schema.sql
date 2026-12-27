CREATE TABLE purchase_request (
  id BIGINT NOT NULL,
  request_no VARCHAR(32) NOT NULL,
  applicant_id BIGINT NOT NULL,
  applicant_name VARCHAR(64) NOT NULL,
  department_id BIGINT NOT NULL,
  department_name VARCHAR(128) NOT NULL,
  reason VARCHAR(500) NULL,
  status VARCHAR(32) NOT NULL,
  submitted_at DATETIME NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  version INT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_pr_request_no (request_no),
  KEY idx_pr_applicant_created (applicant_id, created_at),
  KEY idx_pr_department_created (department_id, created_at),
  KEY idx_pr_status_submitted (status, submitted_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE purchase_request_item (
  id BIGINT NOT NULL,
  purchase_request_id BIGINT NOT NULL,
  item_name VARCHAR(128) NOT NULL,
  specification VARCHAR(255) NULL,
  quantity DECIMAL(18,3) NOT NULL,
  unit VARCHAR(32) NOT NULL,
  created_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  KEY idx_pri_request (purchase_request_id),
  CONSTRAINT fk_pri_request FOREIGN KEY (purchase_request_id)
    REFERENCES purchase_request(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_pri_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE approval_record (
  id BIGINT NOT NULL,
  purchase_request_id BIGINT NOT NULL,
  approver_id BIGINT NOT NULL,
  approver_name VARCHAR(64) NOT NULL,
  result VARCHAR(32) NOT NULL,
  comment VARCHAR(500) NULL,
  approved_at DATETIME NOT NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  KEY idx_ar_request (purchase_request_id),
  KEY idx_ar_approver_approved (approver_id, approved_at),
  CONSTRAINT fk_ar_request FOREIGN KEY (purchase_request_id)
    REFERENCES purchase_request(id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE supplement_request (
  id BIGINT NOT NULL,
  purchase_request_id BIGINT NOT NULL,
  procurement_task_id BIGINT NOT NULL,
  source_event_id VARCHAR(64) NOT NULL,
  reason VARCHAR(500) NOT NULL,
  missing_items JSON NOT NULL COMMENT 'JSON array of missing information names',
  status VARCHAR(32) NOT NULL,
  completed_at DATETIME NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_sr_source_event (source_event_id),
  KEY idx_sr_request_status (purchase_request_id, status),
  KEY idx_sr_task (procurement_task_id),
  CONSTRAINT fk_sr_request FOREIGN KEY (purchase_request_id)
    REFERENCES purchase_request(id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
