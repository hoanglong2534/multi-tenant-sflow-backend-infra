package com.doan.sflow.domain.master;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Giao dịch thanh toán của hoá đơn trong DB master. */
@Entity
@Table(name = "payment_transactions", schema = "public")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentTransaction {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "invoice_id", nullable = false)
  private Long invoiceId;

  @Column(name = "txn_ref", nullable = false, length = 100)
  private String txnRef;

  @Column(name = "gateway_txn_no", length = 100)
  private String gatewayTxnNo;

  @Column(nullable = false, precision = 15, scale = 2)
  private BigDecimal amount;

  @Column(name = "bank_code", length = 30)
  private String bankCode;

  @Column(name = "response_code", length = 10)
  private String responseCode;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "raw_response")
  private String rawResponse;

  @Column(name = "pay_date")
  private OffsetDateTime payDate;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private OffsetDateTime updatedAt;
}
