package cn.chenxiky.audit.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.audit.domain.model.AuditLog;
import cn.chenxiky.audit.domain.model.ExportRequest;
import cn.chenxiky.audit.domain.model.ExportStatus;
import cn.chenxiky.audit.infrastructure.client.ReadonlyViewClient;
import cn.chenxiky.audit.infrastructure.persistence.AuditLogEntity;
import cn.chenxiky.audit.infrastructure.persistence.AuditLogMapper;
import cn.chenxiky.audit.infrastructure.persistence.ExportRequestEntity;
import cn.chenxiky.audit.infrastructure.persistence.ExportRequestMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 审计应用服务：只读视图（每次访问写留痕）+ 留痕查询 + 受控导出。
 * 红线：审计方跨租户可读一律不可写；留痕 append-only 本人不可删改。
 */
@Service
public class AuditApplicationService {

    private final ReadonlyViewClient viewClient;
    private final AuditLogMapper logMapper;
    private final ExportRequestMapper exportMapper;

    public AuditApplicationService(ReadonlyViewClient viewClient, AuditLogMapper logMapper,
                                   ExportRequestMapper exportMapper) {
        this.viewClient = viewClient;
        this.logMapper = logMapper;
        this.exportMapper = exportMapper;
    }

    // ===== 只读视图（访问即留痕）=====

    /**
     * 跨域只读视图：审计方看某域数据快照。
     * 每次访问强制写 append-only 留痕（方案红线：审计者自己的访问也要留痕）。
     */
    @Transactional
    public Map<String, Object> readView(String domain, String subView,
                                        String identityId, String identityType,
                                        String purpose, HttpServletRequest request) {
        if (purpose == null || purpose.isBlank()) {
            throw new BizException(400, "审计访问必须声明用途（留痕强制）");
        }
        Map<String, Object> data = viewClient.fetchView(domain, subView);
        int rows = 0;
        String state = "OK";
        if (data == null) {
            state = "UNREACHABLE";
        } else if (data.get("rows") instanceof List<?> l) {
            rows = l.size();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("domain", domain);
        result.put("state", state);
        result.put("total", data == null ? 0 : data.get("total"));
        result.put("rows", data == null ? List.of() : data.get("rows"));
        // 访问留痕（append-only）
        insertLog(identityId, identityType, "READ_VIEW", domain, null,
                purpose, rows, null, request);
        return result;
    }

    // ===== 留痕查询 =====

    public Map<String, Object> listLogs(int pageNum, int pageSize, String identityId,
                                        String domain, String action) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        List<AuditLogEntity> rows = logMapper.selectList(Wrappers.<AuditLogEntity>lambdaQuery()
                .eq(identityId != null && !identityId.isBlank(), AuditLogEntity::getIdentityId, identityId)
                .eq(domain != null && !domain.isBlank(), AuditLogEntity::getDomain, domain)
                .eq(action != null && !action.isBlank(), AuditLogEntity::getAction, action)
                .orderByDesc(AuditLogEntity::getOccurredAt)
                .last("LIMIT " + size + " OFFSET " + ((num - 1) * size)));
        long total = logMapper.selectCount(Wrappers.<AuditLogEntity>lambdaQuery()
                .eq(identityId != null && !identityId.isBlank(), AuditLogEntity::getIdentityId, identityId)
                .eq(domain != null && !domain.isBlank(), AuditLogEntity::getDomain, domain)
                .eq(action != null && !action.isBlank(), AuditLogEntity::getAction, action));
        return Map.of("rows", rows.stream().map(this::logView).toList(),
                "total", total, "pageNum", num, "pageSize", size);
    }

    // ===== 受控导出（PENDING→APPROVED→EXECUTED）=====

    @Transactional
    public Map<String, Object> createExport(String requesterId, String domain,
                                            String entityScope, String reason) {
        String exportId = "exp-" + UUID.randomUUID();
        ExportRequest exp = new ExportRequest(exportId, nextExportNo(), requesterId,
                domain, entityScope, reason);
        exportMapper.insert(toEntity(exp));
        return exportView(exp);
    }

    @Transactional
    public Map<String, Object> approveExport(String exportId, String approver, boolean approved) {
        ExportRequest exp = getExport(exportId);
        try {
            if (approved) exp.approve(approver); else exp.reject(approver);
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        exportMapper.updateById(toEntity(exp));
        return exportView(exp);
    }

    /**
     * 执行导出：审批通过后拉数据（水印 + 行数落单 + EXPORT 留痕）。
     */
    @Transactional
    public Map<String, Object> executeExport(String exportId, HttpServletRequest request) {
        ExportRequest exp = getExport(exportId);
        Map<String, Object> data = viewClient.fetchView(exp.getDomain(), null);
        int rows = 0;
        if (data != null && data.get("rows") instanceof List<?> l) {
            rows = l.size();
        }
        try {
            exp.execute(rows);
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        exportMapper.updateById(toEntity(exp));
        // EXPORT 留痕（append-only）
        insertLog(exp.getRequesterId(), "AUDITOR", "EXPORT", exp.getDomain(),
                exp.getEntityScope(), exp.getReason(), rows, exp.getExportNo(), request);
        Map<String, Object> result = exportView(exp);
        result.put("dataPreview", data == null ? List.of()
                : ((List<?>) data.get("rows")).stream().limit(5).toList());
        return result;
    }

    public Map<String, Object> listExports(int pageNum, int pageSize, String status) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        List<ExportRequestEntity> rows = exportMapper.selectList(Wrappers.<ExportRequestEntity>lambdaQuery()
                .eq(status != null && !status.isBlank(), ExportRequestEntity::getStatus, status)
                .orderByDesc(ExportRequestEntity::getCreatedAt)
                .last("LIMIT " + size + " OFFSET " + ((num - 1) * size)));
        long total = exportMapper.selectCount(Wrappers.<ExportRequestEntity>lambdaQuery()
                .eq(status != null && !status.isBlank(), ExportRequestEntity::getStatus, status));
        return Map.of("rows", rows.stream().map(this::entityView).toList(),
                "total", total, "pageNum", num, "pageSize", size);
    }

    private ExportRequest getExport(String exportId) {
        return Optional(exportMapper.selectById(exportId));
    }

    private ExportRequest Optional(ExportRequestEntity e) {
        if (e == null) throw new BizException(404, "导出单不存在");
        ExportRequest exp = new ExportRequest(e.getExportId(), e.getExportNo(), e.getRequesterId(),
                e.getDomain(), e.getEntityScope(), e.getReason());
        exp.loadStatus(ExportStatus.of(e.getStatus()));
        exp.loadApproval(e.getApprovedBy(), e.getApprovedAt() == null ? null : e.getApprovedAt().toInstant(ZoneOffset.UTC));
        exp.loadExecution(e.getExecutedAt() == null ? null : e.getExecutedAt().toInstant(ZoneOffset.UTC),
                e.getRowCount() == null ? 0 : e.getRowCount(), e.getWatermark());
        return exp;
    }

    private void insertLog(String identityId, String identityType, String action, String domain,
                           String entityRef, String purpose, Integer resultCount,
                           String exportRef, HttpServletRequest request) {
        AuditLog log = new AuditLog("log-" + UUID.randomUUID(), identityId, identityType,
                action, domain, entityRef, purpose, resultCount, exportRef,
                request != null ? request.getRemoteAddr() : null,
                request != null ? request.getHeader("User-Agent") : null,
                Instant.now());
        AuditLogEntity e = new AuditLogEntity();
        e.setLogId(log.getLogId());
        e.setIdentityId(log.getIdentityId());
        e.setIdentityType(log.getIdentityType());
        e.setAction(log.getAction());
        e.setDomain(log.getDomain());
        e.setEntityRef(log.getEntityRef());
        e.setPurpose(log.getPurpose());
        e.setResultCount(log.getResultCount());
        e.setExportRef(log.getExportRef());
        e.setIp(log.getIp());
        e.setUserAgent(log.getUserAgent());
        e.setOccurredAt(LocalDateTime.ofInstant(log.getOccurredAt(), ZoneOffset.UTC));
        logMapper.insert(e);   // 只 insert——append-only，无 update/delete 通道
    }

    private String nextExportNo() {
        return "EXP" + java.time.LocalDate.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"))
                + String.format("%06d", Math.abs(System.nanoTime() % 1_000_000));
    }

    public Map<String, Object> logView(AuditLogEntity e) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("logId", e.getLogId());
        v.put("identityId", e.getIdentityId());
        v.put("identityType", e.getIdentityType());
        v.put("action", e.getAction());
        v.put("domain", e.getDomain());
        v.put("entityRef", e.getEntityRef());
        v.put("purpose", e.getPurpose());
        v.put("resultCount", e.getResultCount());
        v.put("exportRef", e.getExportRef());
        v.put("occurredAt", e.getOccurredAt());
        return v;
    }

    public Map<String, Object> exportView(ExportRequest e) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("exportId", e.getExportId());
        v.put("exportNo", e.getExportNo());
        v.put("requesterId", e.getRequesterId());
        v.put("domain", e.getDomain());
        v.put("entityScope", e.getEntityScope());
        v.put("reason", e.getReason());
        v.put("status", e.getStatus().name());
        v.put("approvedBy", e.getApprovedBy());
        v.put("rowCount", e.getRowCount());
        v.put("watermark", e.getWatermark());
        return v;
    }

    private Map<String, Object> entityView(ExportRequestEntity e) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("exportId", e.getExportId());
        v.put("exportNo", e.getExportNo());
        v.put("requesterId", e.getRequesterId());
        v.put("domain", e.getDomain());
        v.put("entityScope", e.getEntityScope());
        v.put("reason", e.getReason());
        v.put("status", e.getStatus());
        v.put("approvedBy", e.getApprovedBy());
        v.put("rowCount", e.getRowCount());
        v.put("watermark", e.getWatermark());
        return v;
    }

    private ExportRequestEntity toEntity(ExportRequest exp) {
        ExportRequestEntity e = new ExportRequestEntity();
        e.setExportId(exp.getExportId());
        e.setExportNo(exp.getExportNo());
        e.setRequesterId(exp.getRequesterId());
        e.setDomain(exp.getDomain());
        e.setEntityScope(exp.getEntityScope());
        e.setReason(exp.getReason());
        e.setStatus(exp.getStatus().name());
        e.setApprovedBy(exp.getApprovedBy());
        e.setApprovedAt(exp.getApprovedAt() == null ? null
                : LocalDateTime.ofInstant(exp.getApprovedAt(), ZoneOffset.UTC));
        e.setExecutedAt(exp.getExecutedAt() == null ? null
                : LocalDateTime.ofInstant(exp.getExecutedAt(), ZoneOffset.UTC));
        e.setRowCount(exp.getRowCount());
        e.setWatermark(exp.getWatermark());
        e.setCreatedAt(exp.getCreatedAt() == null ? null
                : LocalDateTime.ofInstant(exp.getCreatedAt(), ZoneOffset.UTC));
        return e;
    }
}
