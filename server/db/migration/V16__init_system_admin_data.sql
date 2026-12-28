INSERT INTO sys_user (username, password_hash, display_name, phone, email, status)
VALUES ('admin', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', '系统管理员', NULL, 'admin@example.com', 1)
ON DUPLICATE KEY UPDATE
    password_hash = VALUES(password_hash),
    display_name = VALUES(display_name),
    status = VALUES(status);

INSERT INTO sys_role (role_code, role_name, status, remark)
VALUES ('ADMIN', '系统管理员', 1, '课程演示默认管理员角色')
ON DUPLICATE KEY UPDATE
    role_name = VALUES(role_name),
    status = VALUES(status),
    remark = VALUES(remark);

INSERT INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id
FROM sys_user u
JOIN sys_role r ON r.role_code = 'ADMIN'
WHERE u.username = 'admin'
ON DUPLICATE KEY UPDATE user_id = VALUES(user_id);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, sort_no, status)
VALUES
    (NULL, '首页看板', 'DASHBOARD', '/dashboard', 'dashboard/index', 'DataLine', 1, 1),
    (NULL, '系统管理', 'SYSTEM', '/system', 'Layout', 'Setting', 90, 1),
    (NULL, '基金研究', 'FUND', '/fund', 'Layout', 'TrendCharts', 10, 1),
    (NULL, '策略管理', 'STRATEGY', '/strategy', 'Layout', 'Connection', 30, 1),
    (NULL, '组合产品', 'PORTFOLIO', '/portfolio', 'Layout', 'Wallet', 40, 1),
    (NULL, '交易管理', 'TRADE', '/trade', 'Layout', 'Tickets', 50, 1),
    (NULL, '客户与账户', 'CUSTOMER', '/customer', 'Layout', 'User', 60, 1)
ON DUPLICATE KEY UPDATE
    menu_name = VALUES(menu_name),
    path = VALUES(path),
    component = VALUES(component),
    icon = VALUES(icon),
    sort_no = VALUES(sort_no),
    status = VALUES(status);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, sort_no, status)
SELECT p.id, '用户管理', 'SYSTEM_USER', '/system/users', 'system/user/index', 'UserFilled', 1, 1
FROM sys_menu p WHERE p.menu_code = 'SYSTEM'
ON DUPLICATE KEY UPDATE parent_id = VALUES(parent_id), menu_name = VALUES(menu_name), path = VALUES(path), component = VALUES(component), icon = VALUES(icon), sort_no = VALUES(sort_no), status = VALUES(status);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, sort_no, status)
SELECT p.id, '角色管理', 'SYSTEM_ROLE', '/system/roles', 'system/role/index', 'Avatar', 2, 1
FROM sys_menu p WHERE p.menu_code = 'SYSTEM'
ON DUPLICATE KEY UPDATE parent_id = VALUES(parent_id), menu_name = VALUES(menu_name), path = VALUES(path), component = VALUES(component), icon = VALUES(icon), sort_no = VALUES(sort_no), status = VALUES(status);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, sort_no, status)
SELECT p.id, '菜单管理', 'SYSTEM_MENU', '/system/menus', 'system/menu/index', 'Menu', 3, 1
FROM sys_menu p WHERE p.menu_code = 'SYSTEM'
ON DUPLICATE KEY UPDATE parent_id = VALUES(parent_id), menu_name = VALUES(menu_name), path = VALUES(path), component = VALUES(component), icon = VALUES(icon), sort_no = VALUES(sort_no), status = VALUES(status);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, sort_no, status)
SELECT p.id, '权限管理', 'SYSTEM_PERMISSION', '/system/permissions', 'system/permission/index', 'Lock', 4, 1
FROM sys_menu p WHERE p.menu_code = 'SYSTEM'
ON DUPLICATE KEY UPDATE parent_id = VALUES(parent_id), menu_name = VALUES(menu_name), path = VALUES(path), component = VALUES(component), icon = VALUES(icon), sort_no = VALUES(sort_no), status = VALUES(status);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, sort_no, status)
SELECT p.id, '数据字典', 'SYSTEM_DICT', '/system/dicts', 'system/dict/index', 'Document', 5, 1
FROM sys_menu p WHERE p.menu_code = 'SYSTEM'
ON DUPLICATE KEY UPDATE parent_id = VALUES(parent_id), menu_name = VALUES(menu_name), path = VALUES(path), component = VALUES(component), icon = VALUES(icon), sort_no = VALUES(sort_no), status = VALUES(status);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, sort_no, status)
SELECT p.id, '操作日志', 'SYSTEM_LOG', '/system/operation-logs', 'system/log/index', 'Clock', 6, 1
FROM sys_menu p WHERE p.menu_code = 'SYSTEM'
ON DUPLICATE KEY UPDATE parent_id = VALUES(parent_id), menu_name = VALUES(menu_name), path = VALUES(path), component = VALUES(component), icon = VALUES(icon), sort_no = VALUES(sort_no), status = VALUES(status);

INSERT INTO sys_permission (permission_code, permission_name, permission_type, path, request_method, status)
VALUES
    ('system:user:list', '用户列表', 'API', '/api/system/users', 'GET', 1),
    ('system:user:write', '用户写操作', 'API', '/api/system/users/**', 'POST,PUT', 1),
    ('system:role:list', '角色列表', 'API', '/api/system/roles', 'GET', 1),
    ('system:role:write', '角色写操作', 'API', '/api/system/roles/**', 'POST,PUT', 1),
    ('system:menu:list', '菜单列表', 'API', '/api/system/menus/**', 'GET', 1),
    ('system:menu:write', '菜单写操作', 'API', '/api/system/menus/**', 'POST,PUT', 1),
    ('system:permission:write', '权限维护', 'API', '/api/system/permissions/**', 'POST,PUT', 1),
    ('system:dict:write', '数据字典维护', 'API', '/api/system/dicts/**', 'POST,PUT', 1),
    ('dashboard:view', '主看板查看', 'API', '/api/dashboard/**', 'GET', 1)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    path = VALUES(path),
    request_method = VALUES(request_method),
    status = VALUES(status);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id
FROM sys_role r
JOIN sys_menu m
WHERE r.role_code = 'ADMIN'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p
WHERE r.role_code = 'ADMIN'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO sys_dict (dict_type, dict_label, dict_value, sort_no, status, remark)
VALUES
    ('risk_level', '低风险', 'LOW', 1, 1, '风险等级'),
    ('risk_level', '中风险', 'MEDIUM', 2, 1, '风险等级'),
    ('risk_level', '高风险', 'HIGH', 3, 1, '风险等级'),
    ('product_status', '草稿', 'DRAFT', 1, 1, '组合产品状态'),
    ('product_status', '待审核', 'PENDING_APPROVAL', 2, 1, '组合产品状态'),
    ('product_status', '已审核', 'APPROVED', 3, 1, '组合产品状态'),
    ('product_status', '已上架', 'LISTED', 4, 1, '组合产品状态'),
    ('product_status', '已暂停', 'SUSPENDED', 5, 1, '组合产品状态'),
    ('strategy_status', '草稿', 'DRAFT', 1, 1, '策略状态'),
    ('strategy_status', '启用', 'ACTIVE', 2, 1, '策略状态'),
    ('trade_order_status', '已创建', 'CREATED', 1, 1, '交易单状态'),
    ('trade_order_status', '已提交', 'SUBMITTED', 2, 1, '交易单状态'),
    ('trade_order_status', '已确认', 'CONFIRMED', 3, 1, '交易单状态'),
    ('trade_order_status', '失败', 'FAILED', 4, 1, '交易单状态'),
    ('delivery_result', '成功', 'SUCCESS', 1, 1, '交割结果'),
    ('delivery_result', '失败', 'FAILED', 2, 1, '交割结果'),
    ('approval_status', '待审批', 'PENDING', 1, 1, '审核状态'),
    ('approval_status', '通过', 'APPROVED', 2, 1, '审核状态'),
    ('approval_status', '驳回', 'REJECTED', 3, 1, '审核状态'),
    ('customer_status', '正常', 'ACTIVE', 1, 1, '客户状态'),
    ('customer_status', '停用', 'DISABLED', 2, 1, '客户状态'),
    ('order_type', '买入', 'BUY', 1, 1, '订单类型'),
    ('order_type', '赎回', 'REDEEM', 2, 1, '订单类型'),
    ('order_type', '调仓', 'REBALANCE', 3, 1, '订单类型'),
    ('fee_type', '服务费', 'SERVICE_FEE', 1, 1, '费用类型'),
    ('fee_type', '交易费', 'TRADE_FEE', 2, 1, '费用类型'),
    ('flow_type', '入金', 'DEPOSIT', 1, 1, '流水类型'),
    ('flow_type', '买入冻结', 'BUY_FREEZE', 2, 1, '流水类型'),
    ('flow_type', '买入确认', 'BUY_CONFIRM', 3, 1, '流水类型'),
    ('flow_type', '赎回确认', 'REDEEM_CONFIRM', 4, 1, '流水类型'),
    ('flow_type', '费用扣收', 'FEE', 5, 1, '流水类型')
ON DUPLICATE KEY UPDATE
    dict_label = VALUES(dict_label),
    sort_no = VALUES(sort_no),
    status = VALUES(status),
    remark = VALUES(remark);
