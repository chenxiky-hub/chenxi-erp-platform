package cn.chenxiky.approval;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * 审批域服务（第五个域服务，18083）——公共审批流。
 *
 * <p>定位（对齐设计文档 8.5 + 用户决策）：四类消费方共用——
 * 采购域（PO/需求金额分档审批）、计划域（备货需求多级审批）、
 * 财务域（付款审批）、AI 平台 HITL（Agent 写操作「参数指纹→审批单→人工放行→执行」）。
 *
 * <p>核心契约：ApprovalTicket(bizType + bizId 路由业务单据) +
 * 多级审批链（节点角色路由）+ 事件回写（approval.approved/rejected →
 * 业务域消费后推进自身状态机——审批留痕与业务解耦）。
 *
 * 扫描并入 erp-common（踩过的坑：不扫会让 BizException 409 被误报 401）。
 */
@SpringBootApplication
@ComponentScan(basePackages = {"cn.chenxiky.approval", "cn.chenxiky.common"})
public class ApprovalApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApprovalApplication.class, args);
    }
}
