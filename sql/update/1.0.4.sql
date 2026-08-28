create table call_agent
(
    id                       bigint                               not null comment 'ID'
        primary key,
    name                     varchar(30)                          not null comment '名称',
    provider                 varchar(30)                          not null comment '厂商 字典：MODEL_PROVIDER',
    description              varchar(999)                         null comment '描述',
    model                    varchar(50)                          not null comment '模型名称',
    voice                    varchar(64)                          null comment '音色',
    api_key                  varchar(50)                          null comment 'APP KEY',
    url                      varchar(299)                         null comment '自定义服务地址 为空走厂商默认',
    greeting                 varchar(100)                         null comment '开场语 为空则由模型先开口',
    instructions             text                                 null comment '系统提示词',
    turn_detection_threshold double       default 0.5             null comment 'VAD 检测阈值 [-1.0, 1.0] 值越低越灵敏 嘈杂环境建议调高；smart_turn模式下无效',
    silence_duration_ms      int          default 800             null comment 'VAD 断句静音时长(ms) [200, 6000] 超时触发响应；smart_turn模式下无效',
    idle_timeout_ms          int          default null             null comment '静默提示， null代表不提示',
    idle_hangup_count          int          default null             null comment '静默提示几次挂机,null代表不挂机',
    idle_hangup_text         varchar(999)                         null comment '静默挂机结束语 为空由模型自动生成',
    model_params             json                                 null comment '模型特异性参数(JSON) Omni:turnDetectionType(server_vad/semantic_vad); Audio:enableSpeechEmotion/maxHistoryTurns/turnDetectionType(server_vad/smart_turn)',
    status                   tinyint      default 0               not null comment '状态 （0：未启用 1：启用）',
    create_org               bigint                               null comment '创建部门',
    create_user              bigint       default 1               not null comment '创建人',
    create_time              datetime     default CURRENT_TIMESTAMP not null comment '创建时间',
    update_user              int          default 1               not null comment '更新人',
    update_time              datetime     default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    delete_time              bigint       default 0               not null comment '删除时间',
    tenant_code              varchar(6)   default '000000'        null comment '所属租户'
)
    comment '智能体对话机器人' row_format = DYNAMIC;


alter table ivr_out_task
    change route_id agent_route_id bigint null comment '呼出路由ID';





create table call_variable
(
    id                       bigint                               not null comment 'ID'
        primary key,
    name                     varchar(30)                          not null comment '名称',
    url                 varchar(50)                          not null comment '接口地址',
    method              varchar(10)                         not null comment '请求方式 字典：REQUEST_METHODE',
    headers             json                                null comment  '请求头',
    forms              json                                null comment  '请求参数',
    variable_info                    json                          null comment '变量信息',
    status                   tinyint    default 0                 not null comment '状态 （0：未启用 1：启用）',
    create_org               bigint                               null comment '创建部门',
    create_user              bigint     default 1                 not null comment '创建人',
    create_time              datetime   default CURRENT_TIMESTAMP not null comment '创建时间',
    update_user              int        default 1                 not null comment '更新人',
    update_time              datetime   default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    delete_time              bigint     default 0                 not null comment '删除时间',
    tenant_code              varchar(6) default '000000'          null comment '所属租户'
)
    comment '智能体变量' row_format = DYNAMIC;
