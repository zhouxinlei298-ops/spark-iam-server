delete from cns_competent_unit_inspection_record where project_code IN ({{pre.project_code}});
delete from cns_completion_acceptance where project_code IN ({{pre.project_code}});
delete from cns_completion_application where project_code IN ({{pre.project_code}});
delete from cns_construction_unit_check_record where project_code IN ({{pre.project_code}});
delete from cns_construction_unit_safe_record where project_code IN ({{pre.project_code}});
delete from cns_construction_week_report where project_code IN ({{pre.project_code}});
delete from cns_discipline_inspection_record where project_code IN ({{pre.project_code}});
delete from cns_project_commencement_record where project_code IN ({{pre.project_code}});
delete from cns_proprietor_record where project_code IN ({{pre.project_code}});
delete from cns_proprietor_supervise_record where project_code IN ({{pre.project_code}});
delete from cns_rectification where project_code IN ({{pre.project_code}});
delete from cns_rectification_record where project_code IN ({{pre.project_code}});
delete from cns_rectification_verify_record where project_code IN ({{pre.project_code}});
delete from cns_supervisor_unit_record where project_code IN ({{pre.project_code}});

-- 保证金
delete from margin_guarantee where project_code IN ({{pre.project_code}});
delete from margin_guarantee_payment_record where project_code IN ({{pre.project_code}});
delete from project_order_payment_record where project_code IN ({{pre.project_code}});
delete from project_performance_appraise where project_code IN ({{pre.project_code}});
delete from margin_cancellation_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));

-- PT 招标项目
delete from pt_contract_unit where project_code IN ({{pre.project_code}});
delete from pt_project where project_code IN ({{pre.project_code}});
delete from pt_project_approval_enter where project_code IN ({{pre.project_code}});
delete from pt_project_change_info where project_code IN ({{pre.project_code}});
delete from pt_project_comment where project_code IN ({{pre.project_code}});
delete from pt_project_complain where project_code IN ({{pre.project_code}});
delete from pt_project_completion_settlement where project_code IN ({{pre.project_code}});
delete from pt_project_contract where project_code IN ({{pre.project_code}});
delete from pt_project_contract_payment_plan where contract_no IN (SELECT contract_no FROM pt_project_contract where project_code IN ({{pre.project_code}}));
delete from pt_project_contract_unit_member where contract_no IN (SELECT contract_no FROM pt_project_contract where project_code IN ({{pre.project_code}}));
delete from pt_project_enterprise where project_code IN ({{pre.project_code}});
delete from pt_project_file where project_code IN ({{pre.project_code}});
delete from pt_project_investment where project_code IN ({{pre.project_code}});
delete from pt_project_invitation where project_code IN ({{pre.project_code}});
delete from pt_project_invitation_enterprise where project_code IN ({{pre.project_code}});
delete from pt_project_manager_entry_record where project_code IN ({{pre.project_code}});
delete from pt_project_member where project_code IN ({{pre.project_code}});
delete from pt_project_order where project_code IN ({{pre.project_code}});
delete from pt_project_section where project_code IN ({{pre.project_code}});
delete from pt_project_state_flow where project_code IN ({{pre.project_code}});
delete from pt_project_trader_info where project_code IN ({{pre.project_code}});
delete from pt_section_tender_enterprise where project_code IN ({{pre.project_code}});
delete from pt_project_additional_file where project_code IN ({{pre.project_code}});

-- PUR 采购项目
delete from pur_project where project_code IN ({{pre.project_code}});
delete from pur_project_acceptance where project_code IN ({{pre.project_code}});
delete from pur_project_change_info where project_code IN ({{pre.project_code}});
delete from pur_project_contract where project_code IN ({{pre.project_code}});
delete from pur_project_contract_party where contract_id IN (SELECT id FROM pur_project_contract where project_code IN ({{pre.project_code}}));
delete from pur_project_contract_payment_plan where contract_id IN (SELECT id FROM pur_project_contract where project_code IN ({{pre.project_code}}));
delete from pur_project_enterprise where project_code IN ({{pre.project_code}});
delete from pur_project_file where project_code IN ({{pre.project_code}});
delete from pur_project_member where project_code IN ({{pre.project_code}});
delete from pur_project_order where project_code IN ({{pre.project_code}});
delete from pur_project_section where project_code IN ({{pre.project_code}});
delete from pur_project_selected_in where project_code IN ({{pre.project_code}});
delete from pur_project_settlement where project_code IN ({{pre.project_code}});
delete from pur_project_state_flow where project_code IN ({{pre.project_code}});
delete from pur_project_trader_info where project_code IN ({{pre.project_code}});
delete from pur_project_additional_file where project_code IN ({{pre.project_code}});

-- SYS 系统表
delete from sys_todo_item_user where todo_item_id IN (SELECT id FROM sys_todo_item where project_code IN ({{pre.project_code}}));
delete from sys_todo_item where project_code IN ({{pre.project_code}});
delete from sys_warning_close WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));
delete from sys_warning_enterprise_check WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));
delete from sys_warning_personnel_check WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));
delete from sys_warning_reply WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));
delete from sys_warning_subject_data WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));
delete from sys_warning_subject WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));
delete from sys_warning_supervision WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));
delete from sys_warning_opt_record_attribute WHERE opt_record_id IN (SELECT id FROM sys_warning_opt_record WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}})));
delete from sys_warning_opt_record WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));
delete from sys_warning_info where project_code IN ({{pre.project_code}});

-- TR 交易相关
delete from tr_project_invitation_letter where project_code IN ({{pre.project_code}});
delete from tr_project_review_consult_meeting where project_code IN ({{pre.project_code}});
delete from tr_project_review_member where project_code IN ({{pre.project_code}});
delete from tr_project_review_result where project_code IN ({{pre.project_code}});
delete from tr_project_review_result_detail where project_code IN ({{pre.project_code}});
delete from tr_project_section_bid_opening_detail where project_code IN ({{pre.project_code}});
delete from tr_project_section_bid_respondent where project_code IN ({{pre.project_code}});
delete from tr_project_section_trading_task where project_code IN ({{pre.project_code}});
delete from tr_project_trader_info where project_code IN ({{pre.project_code}});
delete from tr_project_transaction_exception where project_code IN ({{pre.project_code}});
delete from tr_project_transaction_file where project_code IN ({{pre.project_code}});
delete from tr_trading_announcement where project_code IN ({{pre.project_code}});

-- 施工考勤
delete from pt_project_construction_attendance_month where project_code IN ({{pre.project_code}});
delete from pt_project_construction_member where project_code IN ({{pre.project_code}});
delete from pt_project_construction_member_attendance where project_code IN ({{pre.project_code}});
delete from pt_project_supervisor_member where project_code IN ({{pre.project_code}});

-- 文件模板配置
delete from pt_project_file_template_config where project_code IN ({{pre.project_code}});
delete from pur_project_file_template_config where project_code IN ({{pre.project_code}});

-- 代理企业申请
delete from sys_agency_enterprise_apply where project_code IN ({{pre.project_code}});

-- 停工
delete from pt_project_discontinuation where project_code IN ({{pre.project_code}});
delete from pur_project_discontinuation where project_code IN ({{pre.project_code}});

-- 会议室预约
delete from sys_room_reservation_file where room_reservation_id IN (SELECT id FROM sys_room_reservation where project_code IN ({{pre.project_code}}));
delete from sys_room_reservation_file_config where room_reservation_id IN (SELECT id FROM sys_room_reservation where project_code IN ({{pre.project_code}}));
delete from sys_room_reservation_snapshot where room_reservation_id IN (SELECT id FROM sys_room_reservation where project_code IN ({{pre.project_code}}));
delete from sys_room_reservation_time_slot where room_reservation_id IN (SELECT id FROM sys_room_reservation where project_code IN ({{pre.project_code}}));
delete from sys_room_reservation where project_code IN ({{pre.project_code}});

-- 统计
delete from stat_project_contract where project_code IN ({{pre.project_code}});

-- 数据权限
delete from pt_project_data_scope where project_code IN ({{pre.project_code}});
delete from pur_project_data_scope where project_code IN ({{pre.project_code}});
delete from pr_project_data_scope where project_code IN ({{pre.project_code}});

-- 快照
delete from pt_project_change_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));
delete from pt_project_contract_report_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));
delete from pt_project_payment_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));
delete from pt_project_register_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));
delete from pur_project_change_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));
delete from pur_project_contract_report_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));
delete from pur_project_order_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));
delete from pur_project_register_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));
delete from pt_project_discontinuation_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));
delete from pur_project_discontinuation_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));

-- 工作流
delete from workflow_apply_record_task_config where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));
delete from workflow_apply_record_task_user where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));
delete from workflow_apply_record where project_code IN ({{pre.project_code}});
