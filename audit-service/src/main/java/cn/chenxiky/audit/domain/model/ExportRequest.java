package cn.chenxiky.audit.domain.model;

/**
 * ExportRequest 受控导出聚合根：导出必须审批通过才可执行（脱敏+水印）。
 * 状态机：PENDING→APPROVED→EXECUTED / REJECTED。
 */
public class ExportRequest {

    private final String exportId;
    private final String exportNo;
    private final String requesterId;
    private final String domain;
    private final String entityScope;
    private final String reason;      // 导出事由（强制）
    private ExportStatus status;
    private String approvedBy;
    private java.time.Instant approvedAt;
    private java.time.Instant executedAt;
    private Integer rowCount;
    private String watermark;
    private final java.time.Instant createdAt;

    public ExportRequest(String exportId, String exportNo, String requesterId,
                         String domain, String entityScope, String reason) {
        if (exportNo == null || exportNo.isBlank()) throw new IllegalArgumentException("导出单号必填");
        if (requesterId == null || requesterId.isBlank()) throw new IllegalArgumentException("申请人必填");
        if (domain == null || domain.isBlank()) throw new IllegalArgumentException("域必填");
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("导出事由必填");
        this.exportId = exportId;
        this.exportNo = exportNo;
        this.requesterId = requesterId;
        this.domain = domain;
        this.entityScope = entityScope;
        this.reason = reason;
        this.status = ExportStatus.PENDING;
        this.createdAt = java.time.Instant.now();
    }

    /** 审批通过。 */
    public void approve(String approver) {
        if (status != ExportStatus.PENDING) throw notAllowed("审批", ExportStatus.PENDING);
        this.approvedBy = approver;
        this.approvedAt = java.time.Instant.now();
        this.status = ExportStatus.APPROVED;
    }

    /** 审批驳回（终态）。 */
    public void reject(String approver) {
        if (status != ExportStatus.PENDING) throw notAllowed("驳回", ExportStatus.PENDING);
        this.approvedBy = approver;
        this.approvedAt = java.time.Instant.now();
        this.status = ExportStatus.REJECTED;
    }

    /** 执行导出（落行数与水印）。 */
    public void execute(int rowCount) {
        if (status != ExportStatus.APPROVED) throw notAllowed("执行", ExportStatus.APPROVED);
        this.rowCount = rowCount;
        this.executedAt = java.time.Instant.now();
        this.watermark = "WM-" + requesterId + "-" + System.currentTimeMillis();
        this.status = ExportStatus.EXECUTED;
    }

    private IllegalStateException notAllowed(String action, ExportStatus expected) {
        return new IllegalStateException(
                String.format("当前状态 %s 不允许「%s」（需 %s）", status, action, expected));
    }

    public String getExportId() { return exportId; }
    public String getExportNo() { return exportNo; }
    public String getRequesterId() { return requesterId; }
    public String getDomain() { return domain; }
    public String getEntityScope() { return entityScope; }
    public String getReason() { return reason; }
    public ExportStatus getStatus() { return status; }
    public String getApprovedBy() { return approvedBy; }
    public java.time.Instant getApprovedAt() { return approvedAt; }
    public java.time.Instant getExecutedAt() { return executedAt; }
    public Integer getRowCount() { return rowCount; }
    public String getWatermark() { return watermark; }
    public java.time.Instant getCreatedAt() { return createdAt; }

    public void loadStatus(ExportStatus s) { this.status = s; }
    public void loadApproval(String by, java.time.Instant at) { this.approvedBy = by; this.approvedAt = at; }
    public void loadExecution(java.time.Instant at, int rows, String wm) {
        this.executedAt = at; this.rowCount = rows; this.watermark = wm;
    }
}
