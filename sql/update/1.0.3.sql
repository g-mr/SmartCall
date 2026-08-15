alter table ivr_out_task
    add is_weekend boolean default false not null comment '周六日是否单独设置时间' after weeks;

alter table ivr_out_task
    add weekend_times varchar(255) null comment '周六日拨打时间' after is_weekend;

alter table tb_log_error
    modify oper_ip varchar(50) null comment '操作IP地址';

