CREATE TABLE identity_user (
  id BIGINT NOT NULL,
  account VARCHAR(64) NOT NULL COMMENT '登录账号',
  password VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码哈希',
  username VARCHAR(64) NOT NULL COMMENT '用户姓名',
  role_code VARCHAR(32) NOT NULL COMMENT '角色编码，每个用户只有一个角色',
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_identity_user_account (account),
  CONSTRAINT ck_identity_user_role_code CHECK (role_code IN (
    'EMPLOYEE', 'APPROVER', 'PROCUREMENT_STAFF', 'RECEIVING_STAFF',
    'ACCEPTANCE_STAFF', 'FINANCE_STAFF', 'SUPPLIER_MANAGER'
  ))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
