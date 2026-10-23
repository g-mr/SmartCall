-- smartaster数据库执行
INSERT INTO tb_core_function (id, client_id, function_name, alias, code, parent_id, url, route, function_type, is_hide, icon, target, sort, remark, moude_summary, operate_instruction, function_level, create_user, create_time, update_user, update_time, delete_time, create_org, ancestor_id) VALUES (110775286409000151, 1728752347702018048, '切换坐席绑定的线路', '切换线路', 'SWITCH_LINE', 99629757717000156, '/attend/line/{memberName}', null, 2, 0, null, '_self', 0, null, null, null, null, 1, '2026-10-05 15:55:46', 1, '2026-10-05 15:55:46', 0, null, '99629757717000156,-1');

UPDATE `tb_core_function` SET `client_id` = 1728752347702018048 , `function_name` = '下拉列表' , `alias` = '下拉列表' , `code` = 'CALL_LINE_AGENT_SELECT' , `parent_id` = 99194344083000135 , `ancestor_id` = '99194344083000135,99193919725000125,-1' , `url` = '/agent/select' , `function_type` = 2 , `target` = '_self' , `sort` = 0 , `create_org` = create_org, `create_time` = create_time, `create_user` = create_user WHERE `id` = 107128129363000148 AND `delete_time` = 0;
UPDATE `tb_core_function` SET `client_id` = 1728752347702018048 , `function_name` = '坐席列表' , `alias` = '坐席列表' , `code` = 'CALL_ATTEND_SEAT_LIST' , `parent_id` = 99195149738000161 , `ancestor_id` = '99195149738000161,99194460728000180,99193919725000125,-1' , `url` = '/attend/page' , `function_type` = 2 , `target` = '_self' , `sort` = 0 , `create_org` = create_org, `create_time` = create_time, `create_user` = create_user WHERE `id` = 99667500674000109 AND `delete_time` = 0;
UPDATE `tb_core_function` SET `client_id` = 1728752347702018048 , `function_name` = '坐席更新' , `alias` = '坐席更新' , `code` = 'CALL_ATTEND_SEAT_UPDATE' , `parent_id` = 99195149738000161 , `ancestor_id` = '99195149738000161,99194460728000180,99193919725000125,-1' , `url` = '/attend/update' , `function_type` = 0 , `target` = '_self' , `sort` = 0 , `create_org` = create_org, `create_time` = create_time, `create_user` = create_user WHERE `id` = 99667500676000149 AND `delete_time` = 0;
UPDATE `tb_core_function` SET `client_id` = 1728752347702018048 , `function_name` = '坐席删除' , `alias` = '坐席删除' , `code` = 'CALL_ATTEND_SEAT_DETELE' , `parent_id` = 99195149738000161 , `ancestor_id` = '99195149738000161,99194460728000180,99193919725000125,-1' , `url` = '/attend/delete' , `function_type` = 0 , `target` = '_self' , `sort` = 0 , `create_org` = create_org, `create_time` = create_time, `create_user` = create_user WHERE `id` = 99667500677000110 AND `delete_time` = 0;
INSERT INTO `tb_core_function`(`id`, `client_id`, `function_name`, `alias`, `code`, `parent_id`, `ancestor_id`, `url`, `function_type`, `target`, `is_hide`, `sort`, `delete_time`) VALUES (110896185102000197, 1728752347702018048, '线路下拉', '线路下拉', 'CALL_ATTEND_SEAT_LINE_SELECT', 99195149738000161, '99195149738000161,99194460728000180,99193919725000125,-1', '/line/select', 2, '_self', false, 0, 0);
INSERT INTO `tb_core_function`(`id`, `client_id`, `function_name`, `alias`, `code`, `parent_id`, `ancestor_id`, `url`, `function_type`, `target`, `is_hide`, `sort`, `delete_time`) VALUES (110896358787000154, 1728752347702018048, '线路下拉', '线路下拉', 'CALL_GROUP_SEAT_LINE_SELECT', 99746581297010170, '99746581297010170,99194460728000180,99193919725000125,-1,99195082500000111', '/line/select', 2, '_self', false, 0, 0);
INSERT INTO `tb_core_function`(`id`, `client_id`, `function_name`, `alias`, `code`, `parent_id`, `ancestor_id`, `url`, `function_type`, `target`, `is_hide`, `sort`, `delete_time`) VALUES (110956550868000191, 1728752347702018048, '切换模式', '切换模式', 'SWITCH_MODE', 99629757717000156, '99629757717000156,-1', '/attend/mode/{memberName}', 2, '_self', false, 0, 0);

alter table call_transfer_info
    modify extension varchar(50) null comment '转接分机号';
alter table call_info
    modify extension varchar(50) null comment '当分机呼出时分机号、内部通话的主叫、呼入转人工时的最后一个坐席';


INSERT INTO tb_core_function (id, client_id, function_name, alias, code, parent_id, url, route, function_type, is_hide, icon, target, sort, remark, moude_summary, operate_instruction, function_level, create_user, create_time, update_user, update_time, delete_time, create_org, ancestor_id) VALUES (111246992008000169, 1728752347702018048, '录音上传', '录音上传', 'RECORD_UPLOAD', -1, '/record/upload', null, 2, 0, null, '_self', 108, null, null, null, null, 1, '2026-10-11 02:57:32', 1, '2026-10-11 02:57:44', 0, null, '-1');


alter table call_info
    change file_path file_id varchar(100) null comment '录音文件ID';

alter table call_transfer_info
    change file_path file_id varchar(100) null comment '录音文件ID';



ALTER TABLE `call_info_detail` CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
ALTER TABLE `call_transfer_info` CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
ALTER TABLE `ivr_answer_no_interrupt` CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
ALTER TABLE `ivr_call_route` CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
ALTER TABLE `ivr_out_calls` CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
ALTER TABLE `phone_place` CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
ALTER TABLE `call_variable` CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
ALTER TABLE `call_agent` CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
ALTER TABLE `call_model_voice` CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;


-- asterisk数据库执行
alter table ps_endpoints
    add column mobile_phone varchar(20) null comment '坐席绑定手机号（纯手机坐席/分机坐席手机接听模式）' after wait_answer_seconds;

update queue_members set state_interface = interface;


