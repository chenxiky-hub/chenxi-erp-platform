package cn.chenxiky.finance.infrastructure.persistence;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.finance.domain.event.ReconciliationDoneEvent;
import cn.chenxiky.finance.domain.model.Payment;
import cn.chenxiky.finance.domain.model.PaymentStatus;
import cn.chenxiky.finance.domain.model.Reconciliation;
import cn.chenxiky.finance.domain.repository.FinanceRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 财务仓储实现：对账单 + 付款单 + outbox 同事务。 */
@Repository
public class FinanceRepositoryImpl implements FinanceRepository {

    private final ReconciliationMapper reconMapper;
    private final PaymentMapper paymentMapper;
    private final FinanceOutboxMapper outboxMapper;

    public FinanceRepositoryImpl(ReconciliationMapper reconMapper, PaymentMapper paymentMapper,
                                 FinanceOutboxMapper outboxMapper) {
        this.reconMapper = reconMapper;
        this.paymentMapper = paymentMapper;
        this.outboxMapper = outboxMapper;
    }

    // ===== 对账单 =====

    @Override
    @Transactional
    public Reconciliation saveRecon(Reconciliation recon) {
        ReconciliationEntity row = toReconEntity(recon);
        if (reconMapper.selectById(recon.id()) == null) {
            row.setCreatedAt(now());
            reconMapper.insert(row);
        } else {
            reconMapper.updateById(row);
        }
        for (DomainEvent event : recon.pullEvents()) {
            FinanceOutboxEntity e = new FinanceOutboxEntity();
            e.setEventId(event.eventId());
            e.setAggregateId(recon.id());
            e.setPayload(toPayload(event));
            e.setOccurredAt(now());
            outboxMapper.insert(e);
        }
        return recon;
    }

    @Override
    public Optional<Reconciliation> findReconByScOrderNo(String scOrderNo, String platform) {
        return Optional.ofNullable(reconMapper.selectOne(Wrappers.<ReconciliationEntity>lambdaQuery()
                        .eq(ReconciliationEntity::getScOrderNo, scOrderNo)
                        .eq(ReconciliationEntity::getPlatform, platform)))
                .map(this::toReconAggregate);
    }

    @Override
    public List<Reconciliation> findReconPage(int offset, int limit, Integer reconStatus,
                                              String platform, String keyword) {
        return reconMapper.selectList(Wrappers.<ReconciliationEntity>lambdaQuery()
                        .eq(reconStatus != null, ReconciliationEntity::getReconStatus, reconStatus)
                        .eq(platform != null && !platform.isBlank(), ReconciliationEntity::getPlatform, platform)
                        .and(keyword != null && !keyword.isBlank(), w -> w
                                .like(ReconciliationEntity::getScOrderNo, keyword))
                        .orderByDesc(ReconciliationEntity::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset)))
                .stream().map(this::toReconAggregate).toList();
    }

    @Override
    public long countRecon(Integer reconStatus, String platform, String keyword) {
        return reconMapper.selectCount(Wrappers.<ReconciliationEntity>lambdaQuery()
                .eq(reconStatus != null, ReconciliationEntity::getReconStatus, reconStatus)
                .eq(platform != null && !platform.isBlank(), ReconciliationEntity::getPlatform, platform)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(ReconciliationEntity::getScOrderNo, keyword)));
    }

    // ===== 付款单 =====

    @Override
    @Transactional
    public Payment savePayment(Payment payment) {
        PaymentEntity row = toPayEntity(payment);
        if (paymentMapper.selectById(payment.id()) == null) {
            row.setCreatedAt(now());
            paymentMapper.insert(row);
        } else {
            row.setUpdatedAt(now());
            paymentMapper.updateById(row);
        }
        return payment;
    }

    @Override
    public Optional<Payment> findPaymentById(String paymentId) {
        return Optional.ofNullable(paymentMapper.selectById(paymentId)).map(this::toPayAggregate);
    }

    @Override
    public Optional<Payment> findPaymentByRef(String refType, String refNo) {
        return Optional.ofNullable(paymentMapper.selectOne(Wrappers.<PaymentEntity>lambdaQuery()
                        .eq(refType != null && !refType.isBlank(), PaymentEntity::getRefType, refType)
                        .eq(refNo != null && !refNo.isBlank(), PaymentEntity::getRefNo, refNo)))
                .map(this::toPayAggregate);
    }

    @Override
    public List<Payment> findPaymentPage(int offset, int limit, PaymentStatus status, String payeeType) {
        return paymentMapper.selectList(Wrappers.<PaymentEntity>lambdaQuery()
                        .eq(status != null, PaymentEntity::getStatus, status == null ? null : status.name())
                        .eq(payeeType != null && !payeeType.isBlank(), PaymentEntity::getPayeeType, payeeType)
                        .orderByDesc(PaymentEntity::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset)))
                .stream().map(this::toPayAggregate).toList();
    }

    @Override
    public long countPayment(PaymentStatus status, String payeeType) {
        return paymentMapper.selectCount(Wrappers.<PaymentEntity>lambdaQuery()
                .eq(status != null, PaymentEntity::getStatus, status == null ? null : status.name())
                .eq(payeeType != null && !payeeType.isBlank(), PaymentEntity::getPayeeType, payeeType));
    }

    private String toPayload(DomainEvent event) {
        try {
            if (event instanceof ReconciliationDoneEvent ev) {
                return String.format(
                        "{\"topic\":\"finance.reconciliation-done\",\"scOrderNo\":\"%s\",\"platform\":\"%s\"," +
                                "\"reconStatus\":%d,\"diffType\":\"%s\",\"grossProfit\":%s}",
                        ev.scOrderNo(), ev.platform(), ev.reconStatusCode(),
                        ev.diffType() == null ? "" : ev.diffType(),
                        ev.grossProfit() == null ? "null" : ev.grossProfit().toPlainString());
            }
        } catch (Exception ignored) { }
        return "{}";
    }

    private ReconciliationEntity toReconEntity(Reconciliation r) {
        ReconciliationEntity e = new ReconciliationEntity();
        e.setReconId(r.getReconId());
        e.setScOrderNo(r.getScOrderNo());
        e.setPlatform(r.getPlatform());
        e.setOrderAmount(r.getOrderAmount());
        e.setBillNet(r.getBillNet());
        e.setLogisticsFee(r.getLogisticsFee());
        e.setCurrency(r.getCurrency());
        e.setGrossProfit(r.getGrossProfit());
        e.setReconStatus(r.getReconStatus() == null ? null : r.getReconStatus().code());
        e.setDiffType(r.getDiffType() == null ? null : r.getDiffType().name());
        e.setDiffAmount(r.getDiffAmount());
        e.setDiffDetail(r.getDiffDetail());
        e.setReconAt(r.getReconAt() == null ? null : LocalDateTime.ofInstant(r.getReconAt(), ZoneOffset.UTC));
        return e;
    }

    private Reconciliation toReconAggregate(ReconciliationEntity e) {
        Reconciliation r = new Reconciliation(e.getReconId(), e.getScOrderNo(), e.getPlatform(),
                e.getOrderAmount(), e.getBillNet(), e.getLogisticsFee(), e.getCurrency(), null);
        r.loadResult(
                e.getReconStatus() == null ? null : cn.chenxiky.finance.domain.model.ReconStatus.of(e.getReconStatus()),
                e.getDiffType() == null ? null : cn.chenxiky.finance.domain.model.DiffType.valueOf(e.getDiffType()),
                e.getDiffAmount(), e.getDiffDetail(), e.getGrossProfit(),
                e.getReconAt() == null ? null : e.getReconAt().toInstant(ZoneOffset.UTC));
        return r;
    }

    private PaymentEntity toPayEntity(Payment p) {
        PaymentEntity e = new PaymentEntity();
        e.setPaymentId(p.getPaymentId());
        e.setPaymentNo(p.getPaymentNo());
        e.setPayeeType(p.getPayeeType());
        e.setPayeeCode(p.getPayeeCode());
        e.setRefType(p.getRefType());
        e.setRefNo(p.getRefNo());
        e.setAmount(p.getAmount());
        e.setCurrency(p.getCurrency());
        e.setStatus(p.getStatus().name());
        e.setPaidAt(p.getPaidAt() == null ? null : LocalDateTime.ofInstant(p.getPaidAt(), ZoneOffset.UTC));
        e.setRemark(p.getRemark());
        return e;
    }

    private Payment toPayAggregate(PaymentEntity e) {
        Payment p = new Payment(e.getPaymentId(), e.getPaymentNo(), e.getPayeeType(), e.getPayeeCode(),
                e.getRefType(), e.getRefNo(), e.getAmount(), e.getCurrency(), null);
        p.loadStatus(PaymentStatus.of(e.getStatus()));
        p.loadPaidAt(e.getPaidAt() == null ? null : e.getPaidAt().toInstant(ZoneOffset.UTC));
        p.loadRemark(e.getRemark());
        return p;
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
}
