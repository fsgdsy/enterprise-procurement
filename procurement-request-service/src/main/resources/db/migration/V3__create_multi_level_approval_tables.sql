CREATE TABLE approval_process_instance (
  id BIGINT NOT NULL,
  purchase_request_id BIGINT NOT NULL,
  round_no INT NOT NULL COMMENT '审批轮次，每次提交递增',
  status VARCHAR(32) NOT NULL COMMENT 'IN_PROGRESS、APPROVED、REJECTED',
  started_at DATETIME NOT NULL,
  ended_at DATETIME NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_api_request_round (purchase_request_id, round_no),
  CONSTRAINT fk_api_request FOREIGN KEY (purchase_request_id)
    REFERENCES purchase_request(id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE approval_task (
  id BIGINT NOT NULL,
  process_instance_id BIGINT NOT NULL,
  node_order INT NOT NULL COMMENT '节点顺序，从 1 开始',
  node_code VARCHAR(32) NOT NULL COMMENT '节点编码：DEPT_MANAGER、DEPT_HEAD、COMPANY_HEAD',
  node_name VARCHAR(64) NOT NULL,
  approver_id BIGINT NOT NULL,
  approver_name VARCHAR(64) NOT NULL,
  status VARCHAR(32) NOT NULL COMMENT 'WAITING、ACTIVE、APPROVED、REJECTED、CANCELLED',
  activated_at DATETIME NULL,
  completed_at DATETIME NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_at_instance_order (process_instance_id, node_order),
  KEY idx_at_approver_status (approver_id, status),
  CONSTRAINT fk_at_instance FOREIGN KEY (process_instance_id)
    REFERENCES approval_process_instance(id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE approval_record
  ADD COLUMN approval_task_id BIGINT NOT NULL AFTER purchase_request_id,
  ADD KEY idx_ar_task (approval_task_id),
  ADD CONSTRAINT fk_ar_task FOREIGN KEY (approval_task_id)
    REFERENCES approval_task(id) ON DELETE RESTRICT ON UPDATE RESTRICT;
