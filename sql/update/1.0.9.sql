-- smartaster数据库执行
-- 智能体知识库（KB-RAG）：call_agent_knowledge
create table call_agent_knowledge
(
    id             bigint                                 not null comment '智能体知识库ID' primary key,
    agent_id       bigint                                 not null comment '智能体ID',
    code           varchar(64)                            null comment '知识库编码；function 触发时为模型工具路由键',
    name           varchar(100)                           not null comment '知识库名称',
    description    varchar(999)                           not null comment '知识库描述；function 触发时作为模型判定“何时调用”的依据，须说清知识范围与作用',
    trigger_type   varchar(20)                            not null comment '触发通道：interceptor=拦截器门控 / function=模型工具调用',
    source         tinyint                                not null comment '知识库来源：0=系统 1=maxkb 99=自定义',
    search_config  json                                   null comment '检索配置（各来源通用）：maxkb 存 workspaceId/knowledgeId；自定义存 url/method/headers/请求模板/返回字段映射与拼接；',
    trigger_config json                                   null comment '门控规则（仅 trigger_type=interceptor 用）：logic/keywords/questionMarkers/stopwords/excludePatterns/minLength/turnRange',
    similarity     decimal(3, 2)                          not null comment '检索相似度阈值；',
    top_number     tinyint unsigned                       not null comment '检索返回片段数',
    search_mode    varchar(20)                            not null comment '检索方式',
    enabled        tinyint(1)   default 1                 not null comment '是否启用',

    create_user    bigint                                 null comment '创建者',
    create_time    datetime     default CURRENT_TIMESTAMP not null comment '创建时间',
    update_user    bigint                                 null comment '更新者',
    update_time    datetime     default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    delete_time    bigint       default 0                 not null comment '是否删除',
    tenant_code    varchar(6)   default '000000'          not null comment '租户编号',
    create_org     bigint                                 null comment '创建部门',

    index idx_agent (agent_id),
    index idx_agent_enabled (agent_id, enabled)
)
    comment '智能体知识库' row_format = DYNAMIC;
