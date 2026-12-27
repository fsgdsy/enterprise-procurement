CREATE TABLE request_local_message (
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
