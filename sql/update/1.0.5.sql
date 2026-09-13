-- smart库执行

create table call_agent_skill
(
    id              bigint                               not null comment 'ID'
        primary key,
    agent_id        bigint                               not null comment '所属智能体ID（call_agent.id）',
    skill_name      varchar(50)                          not null comment '技能名称',
    skill_code      varchar(50)                          default null comment '技能编码；工具型为模型路由键，同一智能体内须唯一且蛇形命名（如 query_order）',
    description     varchar(999)                         null comment '技能描述',
    skill_type      varchar(20)                          not null comment '技能类型 字典：SKILL_TYPE（INTERCEPTOR：拦截/守护型；FUNCTION：工具型）',
    hook_point      varchar(30)                          null comment '钩子挂载点 字典：SKILL_HOOK_POINT（onSessionStart/interceptUserText/beforeTurn/afterTurn/onSessionEnd）；工具型为 NULL',
    condition_json  json                                 null comment '触发条件',
    action_json     json                                 null comment '动作配置',
    order_no        int          default 0               not null comment '链内执行顺序，越小越先执行（拦截器链按此升序）；工具型恒为 0',
    enabled         boolean default true               not null comment '是否启用',

    create_org      bigint                               null comment '创建部门',
    create_user     bigint       default 1               not null comment '创建人',
    create_time     datetime     default CURRENT_TIMESTAMP not null comment '创建时间',
    update_user     int          default 1               not null comment '更新人',
    update_time     datetime     default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    delete_time     bigint       default 0               not null comment '删除时间',
    tenant_code     varchar(6)   default '000000'        null comment '所属租户'
)
    comment '智能体技能' engine = InnoDB default charset = utf8mb4 collate = utf8mb4_general_ci row_format = DYNAMIC;

create index idx_agent_skill_agent on call_agent_skill (agent_id, delete_time);
create index idx_agent_skill_tenant on call_agent_skill (tenant_code);


-- asterisk库执行

alter table ps_endpoints
    add wait_answer_seconds int default 60 null comment '等待接听时长（秒）' after ownership;

