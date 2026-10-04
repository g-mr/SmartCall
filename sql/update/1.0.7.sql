create table call_model
(
    id           bigint                               not null comment 'ID'
        primary key,

    name varchar(299)                                not null comment '模型名称',
    provider varchar(50)                                not null comment '厂商 字典：MODEL_PROVIDER',
    type         tinyint(1)                          not null comment '模型类型 字典：MODEL_TYPE',
    model varchar(100)                               not  null comment '模型名',
    url varchar(299)                                 not null comment '模型地址',
    api_key varchar(299)                              not   null comment '模型KEY',

    create_org   bigint                               null comment '创建部门',
    create_user  bigint     default 1                 not null comment '创建人',
    create_time  datetime   default CURRENT_TIMESTAMP not null comment '创建时间',
    update_user  int        default 1                 not null comment '更新人',
    update_time  datetime   default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    delete_time  bigint     default 0                 not null comment '删除时间',
    tenant_code  varchar(6) default '000000'          null comment '所属租户'
)
    comment '模型' row_format = DYNAMIC;


UPDATE `tb_core_function` SET `client_id` = 1728752347702018048 , `function_name` = 'menu.call.model' , `alias` = '模型' , `code` = 'CALL_TRAN_MODEL' , `parent_id` = 99194714069000130 , `ancestor_id` = '99194714069000130,99193919725000125,-1' , `route` = '/call/model/model' , `url` = '/call/model/model' , `function_type` = 1 , `target` = '_self' , `icon` = 'carbon:model-alt' , `sort` = 4 , `create_org` = create_org, `create_time` = create_time, `create_user` = create_user WHERE `id` = 99195535494000117 AND `delete_time` = 0;
UPDATE `tb_core_function` SET `client_id` = 1728752347702018048 , `function_name` = 'menu.call.tool' , `alias` = '工具' , `code` = 'CALL_TRAN_TOOL' , `parent_id` = 99194714069000130 , `ancestor_id` = '99194714069000130,99193919725000125,-1' , `route` = '/call/model/tool' , `url` = '/call/model/tool' , `function_type` = 1 , `target` = '_self' , `icon` = 'carbon:tools' , `sort` = 3 , `create_org` = create_org, `create_time` = create_time, `create_user` = create_user WHERE `id` = 99195421405000157 AND `delete_time` = 0;
UPDATE `tb_core_function` SET `client_id` = 1728752347702018048 , `function_name` = 'menu.call.callModel' , `alias` = '呼叫模型' , `code` = 'MODEL_AGENT' , `parent_id` = 99193919725000125 , `ancestor_id` = '99193919725000125,-1' , `url` = '/agent' , `function_type` = 1 , `target` = '_self' , `icon` = 'carbon:bot' , `sort` = 0 , `create_org` = create_org, `create_time` = create_time, `create_user` = create_user WHERE `id` = 107530196640000133 AND `delete_time` = 0;


alter table call_agent
    add model_id bigint not null comment '模型' after provider;

alter table call_agent
    drop column model;

alter table call_agent
    drop column api_key;

alter table call_agent
    drop column url;

create table call_model_voice
(
    id           bigint                               not null comment 'ID'
        primary key,
    name varchar(299)                                not null comment '音色名称',
    description varchar(999)                                not null comment '音色描述',
    model_id bigint                                not null comment '模型ID',
    voice_file varchar(999)                                null comment '音色文件',
    voice_id varchar(100)                               not  null comment '音色ID，传递给模型得值',
    create_type tinyint(1)                               not  null comment '创建类型 字典：VOICE_CREATE_TYPE',

    create_org   bigint                               null comment '创建部门',
    create_user  bigint     default 1                 not null comment '创建人',
    create_time  datetime   default CURRENT_TIMESTAMP not null comment '创建时间',
    update_user  bigint        default 1                 not null comment '更新人',
    update_time  datetime   default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    delete_time  bigint     default 0                 not null comment '删除时间',
    tenant_code  varchar(6) default '000000'          null comment '所属租户'
) comment '音色' row_format = DYNAMIC;


alter table call_agent
    modify voice varchar(499) null comment '音色';

