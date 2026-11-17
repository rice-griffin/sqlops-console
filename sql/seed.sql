USE sqlops;

INSERT INTO ds_instance (name, ds_type, host, port, schema_name, username, password_enc, enabled)
VALUES ('local-mysql', 'MYSQL', '127.0.0.1', 3306, 'sqlops', 'sqlops', 'sqlops123', 1);

INSERT INTO t_order (user_id, amount, status) VALUES
    (1001, 39.90, 1),
    (1002, 128.00, 1),
    (1003, 66.50, 0),
    (1001, 21.00, 2),
    (1004, 299.00, 1);
