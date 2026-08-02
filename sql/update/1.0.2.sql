alter table tb_resource_oss
    modify code varchar(8) null comment '编号';

alter table tb_resource_oss
    add is_system tinyint(1) default 0 not null comment '是否内置数据';

alter table tb_resource_oss
    add is_default tinyint(1) default 0 not null comment '是否默认配置';

INSERT INTO tb_resource_oss (id, category, name, code, is_system, is_default, access_key, secret_key, internal_address, external_address, bucket_name, region, create_user, create_time, update_user, update_time, delete_time, create_org) VALUES (1, '服务器', '服务器', 'SERVER', 1, 1, '', '', null, null, '/data/file', null, 1, '2026-07-10 00:05:23', 1, '2026-07-11 18:34:23', 0, null);
INSERT INTO tb_resource_oss (id, category, name, code, is_system, is_default, access_key, secret_key, internal_address, external_address, bucket_name, region, create_user, create_time, update_user, update_time, delete_time, create_org) VALUES (2, '数据库', '数据库', 'DATABASE', 1, 0, null, null, null, null, null, null, 1, '2026-07-10 00:05:23', 1, '2026-07-11 18:34:08', 0, null);
INSERT INTO tb_resource_oss (id, category, name, code, is_system, is_default, access_key, secret_key, internal_address, external_address, bucket_name, region, create_user, create_time, update_user, update_time, delete_time, create_org) VALUES (3, 'fastdfs', 'fastdfs', 'FASTDFS', 1, 0, null, null, null, null, null, null, 1, '2026-07-10 00:05:23', 1, '2026-07-10 00:18:47', 0, null);

create table call_info_detail
(
    id          bigint                               not null comment '消息ID'
        primary key,
    call_id     bigint                               not null comment '通话记录ID',
    transfer_id bigint                               null comment '转接ID',
    type        tinyint(1)                           not null comment '消息类型 （0：用户消息 1：客服消息 2：转接客服）',
    file_id     bigint                               null comment '录音文件',
    message     varchar(1199)                        null comment '消息内容',
    create_org  bigint                               null comment '创建部门',
    create_user bigint     default 1                 not null comment '创建人',
    create_time datetime   default CURRENT_TIMESTAMP not null comment '创建时间',
    update_user int        default 1                 not null comment '更新人',
    update_time datetime   default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    delete_time bigint     default 0                 not null comment '删除时间',
    tenant_code varchar(6) default '000000'          null comment '所属租户'
)
    comment '通话聊天记录' row_format = DYNAMIC;


alter table ivr_out_task
    modify line_id varchar(100) not null comment '线路ID';

alter table ps_endpoints
    add ownership varchar(100) null comment '线路归属地' after prefix;

create table ivr_answer_no_interrupt
(
    id          bigint                               not null comment 'ID'
        primary key,
    name        varchar(100)                         not null comment '名称',
    word        text                                 not null comment '词组',
    precise     tinyint(1) default 0                 not null comment '是否精确匹配',
    enabled     tinyint(1) default 1                 not null comment '是否启用',
    create_org  bigint                               null comment '创建部门',
    create_user bigint     default 1                 not null comment '创建人',
    create_time datetime   default CURRENT_TIMESTAMP not null comment '创建时间',
    update_user int        default 1                 not null comment '更新人',
    update_time datetime   default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    delete_time bigint     default 0                 not null comment '删除时间',
    tenant_code varchar(6) default '000000'          null comment '所属租户'
)
    comment '免打断词组' row_format = DYNAMIC;