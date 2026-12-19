CREATE TABLE IF NOT EXISTS ds_source (
    id             bigint NOT NULL AUTO_INCREMENT,
    sort           int DEFAULT 0,
    ds_code        varchar(64) NOT NULL,
    ds_name        varchar(128) NOT NULL,
    db_type        varchar(32) DEFAULT 'MYSQL',
    host           varchar(255) NOT NULL,
    port           int DEFAULT 3306,
    database_name  varchar(128) NOT NULL,
    username       varchar(128) NOT NULL,
    password       varchar(512) NOT NULL,
    connect_params varchar(2000) DEFAULT '[]',
    readonly       tinyint DEFAULT 1,
    status         tinyint DEFAULT 1,
    create_time    timestamp DEFAULT CURRENT_TIMESTAMP,
    create_by      varchar(31) DEFAULT 'nobody',
    update_time    timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by      varchar(31) DEFAULT 'nobody',
    remark         varchar(255),
    version        int DEFAULT 0,
    deleted        bigint DEFAULT 0,
    PRIMARY KEY (id)
);

-- 路由验证表：主库与动态 H2 库各建一份，用于区分写入落在哪个库
CREATE TABLE IF NOT EXISTS t_item (
    id    bigint NOT NULL AUTO_INCREMENT,
    name  varchar(64),
    PRIMARY KEY (id)
);
