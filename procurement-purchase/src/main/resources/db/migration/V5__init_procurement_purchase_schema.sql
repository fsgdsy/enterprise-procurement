CREATE TABLE purchase_task (
  id BIGINT NOT NULL,
  purchase_request_id BIGINT NOT NULL,
  approval_round INT NOT NULL,
  status VARCHAR(32) NOT NULL COMMENT 'PENDING_PROCESSING、SUPPLEMENT_REQUIRED、COMPLETED',
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  version INT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_pt_purchase_request_id (purchase_request_id),
  KEY idx_pt_status (status),
  CONSTRAINT ck_pt_approval_round CHECK (approval_round > 0),
  CONSTRAINT ck_pt_status CHECK (status IN ('PENDING_PROCESSING', 'SUPPLEMENT_REQUIRED', 'COMPLETED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE purchase_task_item (
  id BIGINT NOT NULL,
  purchase_task_id BIGINT NOT NULL,
  item_name VARCHAR(128) NOT NULL,
  specification VARCHAR(255) NULL,
  quantity DECIMAL(18,3) NOT NULL,
  unit VARCHAR(32) NOT NULL,
  created_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  KEY idx_pti_task_id (purchase_task_id),
  CONSTRAINT ck_pti_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE quotation (
  id BIGINT NOT NULL,
  purchase_task_id BIGINT NOT NULL,
  supplier_id BIGINT NOT NULL,
  quoted_at DATETIME NOT NULL,
  valid_until DATETIME NULL COMMENT '第一版不校验有效期规则',
  created_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  KEY idx_q_task_id (purchase_task_id),
  KEY idx_q_supplier_id (supplier_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE quotation_item (
  id BIGINT NOT NULL,
  quotation_id BIGINT NOT NULL,
  purchase_request_item_id BIGINT NOT NULL,
  quoted_quantity DECIMAL(18,3) NOT NULL,
  unit_price DECIMAL(18,2) NOT NULL,
  delivery_terms VARCHAR(255) NULL,
  created_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_qi_quotation_item (quotation_id, purchase_request_item_id),
  KEY idx_qi_purchase_request_item_id (purchase_request_item_id),
  CONSTRAINT ck_qi_quoted_quantity CHECK (quoted_quantity > 0),
  CONSTRAINT ck_qi_unit_price CHECK (unit_price > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE purchase_order (
  id BIGINT NOT NULL,
  purchase_task_id BIGINT NOT NULL,
  supplier_id BIGINT NOT NULL,
  order_no VARCHAR(64) NOT NULL,
  status VARCHAR(32) NOT NULL COMMENT 'PENDING_DELIVERY、DELIVERING、DELIVERY_COMPLETED',
  delivery_completed_at DATETIME NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  version INT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_po_order_no (order_no),
  UNIQUE KEY uk_po_task_supplier (purchase_task_id, supplier_id),
  KEY idx_po_status (status),
  CONSTRAINT ck_po_status CHECK (status IN ('PENDING_DELIVERY', 'DELIVERING', 'DELIVERY_COMPLETED')),
  CONSTRAINT ck_po_delivery_completed CHECK (
    (status = 'DELIVERY_COMPLETED' AND delivery_completed_at IS NOT NULL)
    OR (status IN ('PENDING_DELIVERY', 'DELIVERING') AND delivery_completed_at IS NULL)
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE purchase_order_item (
  id BIGINT NOT NULL,
  purchase_order_id BIGINT NOT NULL,
  purchase_request_item_id BIGINT NOT NULL,
  quotation_item_id BIGINT NOT NULL,
  ordered_quantity DECIMAL(18,3) NOT NULL,
  unit_price DECIMAL(18,2) NOT NULL,
  created_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_poi_purchase_request_item_id (purchase_request_item_id),
  KEY idx_poi_purchase_order_id (purchase_order_id),
  KEY idx_poi_quotation_item_id (quotation_item_id),
  CONSTRAINT ck_poi_ordered_quantity CHECK (ordered_quantity > 0),
  CONSTRAINT ck_poi_unit_price CHECK (unit_price > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE receipt_record (
  id BIGINT NOT NULL,
  purchase_order_id BIGINT NOT NULL,
  purchase_order_item_id BIGINT NOT NULL,
  received_quantity DECIMAL(18,3) NOT NULL,
  received_at DATETIME NOT NULL,
  received_by BIGINT NOT NULL,
  acceptance_status VARCHAR(32) NOT NULL COMMENT 'PENDING_ACCEPTANCE、ACCEPTED',
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  KEY idx_rr_purchase_order_id (purchase_order_id),
  KEY idx_rr_purchase_order_item_id (purchase_order_item_id),
  KEY idx_rr_acceptance_status (acceptance_status),
  CONSTRAINT ck_rr_received_quantity CHECK (received_quantity > 0),
  CONSTRAINT ck_rr_acceptance_status CHECK (acceptance_status IN ('PENDING_ACCEPTANCE', 'ACCEPTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE acceptance_record (
  id BIGINT NOT NULL,
  receipt_record_id BIGINT NOT NULL,
  qualified_quantity DECIMAL(18,3) NOT NULL,
  unqualified_quantity DECIMAL(18,3) NOT NULL,
  result VARCHAR(32) NOT NULL COMMENT 'QUALIFIED、PARTIALLY_QUALIFIED、UNQUALIFIED',
  reason VARCHAR(500) NULL,
  accepted_at DATETIME NOT NULL,
  accepted_by BIGINT NOT NULL,
  created_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_ar_receipt_record_id (receipt_record_id),
  CONSTRAINT ck_ar_quantities CHECK (qualified_quantity >= 0 AND unqualified_quantity >= 0),
  CONSTRAINT ck_ar_result CHECK (result IN ('QUALIFIED', 'PARTIALLY_QUALIFIED', 'UNQUALIFIED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE purchase_local_message (
  id BIGINT NOT NULL,
  event_id VARCHAR(64) NOT NULL,
  event_type VARCHAR(64) NOT NULL,
  payload JSON NOT NULL,
  send_status VARCHAR(32) NOT NULL COMMENT 'PENDING、SENT、FAILED',
  retry_count INT NOT NULL DEFAULT 0,
  next_retry_at DATETIME NULL,
  sent_at DATETIME NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_lm_event_id (event_id),
  KEY idx_lm_status_retry (send_status, next_retry_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
