package cn.chenxiky.finance.domain.repository;

import cn.chenxiky.finance.domain.model.Payment;
import cn.chenxiky.finance.domain.model.PaymentStatus;
import cn.chenxiky.finance.domain.model.Reconciliation;

import java.util.List;
import java.util.Optional;

/** 财务仓储（对账单 + 付款单）。 */
public interface FinanceRepository {

    // ===== 对账单 =====
    Reconciliation saveRecon(Reconciliation recon);

    Optional<Reconciliation> findReconByScOrderNo(String scOrderNo, String platform);

    List<Reconciliation> findReconPage(int offset, int limit, Integer reconStatus,
                                       String platform, String keyword);

    long countRecon(Integer reconStatus, String platform, String keyword);

    // ===== 付款单 =====
    Payment savePayment(Payment payment);

    Optional<Payment> findPaymentById(String paymentId);

    Optional<Payment> findPaymentByRef(String refType, String refNo);

    List<Payment> findPaymentPage(int offset, int limit, PaymentStatus status, String payeeType);

    long countPayment(PaymentStatus status, String payeeType);
}
