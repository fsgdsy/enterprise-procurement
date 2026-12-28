INSERT INTO identity_user (id, account, password, username, role_code, created_at, updated_at) VALUES
(2001, 'zhangsan', '$2a$10$I1o0lmXm9u/DW0/FoqBuHeKav2yaFL3kxzBleLnGWE30YunXIpPZK', '张三', 'EMPLOYEE', NOW(), NOW()),
(2002, 'lisi', '$2a$10$I1o0lmXm9u/DW0/FoqBuHeKav2yaFL3kxzBleLnGWE30YunXIpPZK', '李主管', 'APPROVER', NOW(), NOW()),
(2003, 'wangwu', '$2a$10$I1o0lmXm9u/DW0/FoqBuHeKav2yaFL3kxzBleLnGWE30YunXIpPZK', '王部长', 'APPROVER', NOW(), NOW()),
(2004, 'zhaoliu', '$2a$10$I1o0lmXm9u/DW0/FoqBuHeKav2yaFL3kxzBleLnGWE30YunXIpPZK', '赵总', 'APPROVER', NOW(), NOW());
