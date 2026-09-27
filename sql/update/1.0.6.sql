
create table call_info_profile(
    id              bigint                               not null comment 'ID'
      primary key,
    call_info_id           bigint                          not null comment '通话记录ID',
    name           varchar(50)                          default null comment '用户姓名',
    profile_info      text                          default null comment '用户画像信息',

    create_org      bigint                               null comment '创建部门',
    create_user     bigint       default 1               not null comment '创建人',
    create_time     datetime     default CURRENT_TIMESTAMP not null comment '创建时间',
    update_user     int          default 1               not null comment '更新人',
    update_time     datetime     default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    delete_time     bigint       default 0               not null comment '删除时间',
    tenant_code     varchar(6)   default '000000'        null comment '所属租户'
) comment '用户画像' row_format = DYNAMIC;



create table call_agent_profile
(
    id              bigint                               not null comment 'ID'
        primary key,
    title        varchar(150)                               not null comment '标题',
    template      text                          default null comment '用户画像模版',
    enabled              boolean default true               not null comment '是否启用',
    name      varchar(150)               default null comment '姓名占位符',

    create_org      bigint                               null comment '创建部门',
    create_user     bigint       default 1               not null comment '创建人',
    create_time     datetime     default CURRENT_TIMESTAMP not null comment '创建时间',
    update_user     int          default 1               not null comment '更新人',
    update_time     datetime     default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    delete_time     bigint       default 0               not null comment '删除时间',
    tenant_code     varchar(6)   default '000000'        null comment '所属租户'
)
    comment '用户画像模版' row_format = DYNAMIC;

INSERT INTO tb_ai_prompt (id, context_key, content, note, create_user, create_time, update_user, update_time, delete_time, create_org) VALUES (7, 'PROFILE_NAME_SYSTEM_PROMPT', '你是用户画像模板占位符分析器。模板中所有占位符均以 ${xxx} 形式包裹，请从模板中挑选出用于表示“人名/姓名/称呼”（例如客户的名字、先生的姓氏等）的占位符，只输出 JSON：{"name":"${xxx}"}；若模板中不存在姓名类占位符，输出 {"name":""}，不要输出其他内容。', null, -1, now(), -1, now(), 0, null);

alter table call_agent
    modify api_key varchar(299) null comment 'APP KEY';

alter table call_agent
    modify url varchar(599) null comment '自定义服务地址 为空走厂商默认';

alter table call_agent
    modify greeting varchar(1999) null comment '开场语 为空则由模型先开口';

alter table call_variable
    modify url varchar(599) not null comment '接口地址';


INSERT INTO tb_core_function (id, client_id, function_name, alias, code, parent_id, url, route, function_type, is_hide, icon, target, sort, remark, moude_summary, operate_instruction, function_level, create_user, create_time, update_user, update_time, delete_time, create_org, ancestor_id) VALUES (110088427921000152, 1728752347702018048, '聊天记录', '聊天记录', 'CALL_RECORDS_MESSAGE', 103378024683000175, '/msg/messages/{id}', null, 2, 0, null, '_self', 0, null, null, null, null, 1, '2026-09-27 17:08:08', 1, '2026-09-27 17:08:08', 0, null, '103378024683000175,99194083084000127,99193919725000125,-1');
INSERT INTO tb_core_function (id, client_id, function_name, alias, code, parent_id, url, route, function_type, is_hide, icon, target, sort, remark, moude_summary, operate_instruction, function_level, create_user, create_time, update_user, update_time, delete_time, create_org, ancestor_id)
VALUES (110088427921000153, 1728752347702018048, '实时聊天记录', '实时聊天记录', 'CALL_RECORDS_MESSAGE_STREAM', 103378024683000175, '/msg/messages/{id}/stream', null, 2, 0, null, '_self', 0, null, null, null, null, 1, '2026-09-27 17:08:08', 1, '2026-09-27 17:08:08', 0, null, '103378024683000175,99194083084000127,99193919725000125,-1');
INSERT INTO tb_core_function (id, client_id, function_name, alias, code, parent_id, url, route, function_type, is_hide, icon, target, sort, remark, moude_summary, operate_instruction, function_level, create_user, create_time, update_user, update_time, delete_time, create_org, ancestor_id)
VALUES (110088427921000154, 1728752347702018048, '通话详情', '通话详情', 'CALL_RECORDS_DETAIL', 103378024683000175, '/cdr/callInfo/{id}', null, 2, 0, null, '_self', 0, null, null, null, null, 1, '2026-09-27 17:08:08', 1, '2026-09-27 17:08:08', 0, null, '103378024683000175,99194083084000127,99193919725000125,-1');
INSERT INTO tb_core_function (id, client_id, function_name, alias, code, parent_id, url, route, function_type, is_hide, icon, target, sort, remark, moude_summary, operate_instruction, function_level, create_user, create_time, update_user, update_time, delete_time, create_org, ancestor_id)
VALUES (103378024683000176, 1728752347702018048, '对话信息', '对话信息', 'ROBOT_NUM_MSG', 99480857546000159, '/msg/list', null, 0, 0, null, '_self', 4, null, null, null, null, 1, '2026-07-12 01:08:04', 1, '2026-07-12 01:08:04', 0, null, '99480857546000159,-1');
INSERT INTO tb_core_function (id, client_id, function_name, alias, code, parent_id, url, route, function_type, is_hide, icon, target, sort, remark, moude_summary, operate_instruction, function_level, create_user, create_time, update_user, update_time, delete_time, create_org, ancestor_id)
VALUES (110088427921000157, 1728752347702018048, '实时聊天记录', '实时聊天记录', 'ROBOT_NUM_MESSAGE_STREAM', 103378024683000176, '/msg/messages/{id}/stream', null, 2, 0, null, '_self', 0, null, null, null, null, 1, '2026-09-27 17:08:08', 1, '2026-09-27 17:08:08', 0, null, '103378024683000176,99480857546000159,-1');
INSERT INTO tb_core_function (id, client_id, function_name, alias, code, parent_id, url, route, function_type, is_hide, icon, target, sort, remark, moude_summary, operate_instruction, function_level, create_user, create_time, update_user, update_time, delete_time, create_org, ancestor_id)
VALUES (110088427921000158, 1728752347702018048, '通话详情', '通话详情', 'ROBOT_NUM_DETAIL', 103378024683000176, '/cdr/callInfo/{id}', null, 2, 0, null, '_self', 0, null, null, null, null, 1, '2026-09-27 17:08:08', 1, '2026-09-27 17:08:08', 0, null, '103378024683000176,99480857546000159,-1');
