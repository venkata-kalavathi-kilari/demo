package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "purchase_orders", uniqueConstraints =
        @UniqueConstraint(name = "uk_purchase_order_number", columnNames = "po_number"))
public class PurchaseOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "po_number", nullable = false, length = 40)
    private String poNumber;

    @Column(nullable = false, unique = true)
    private Long requisitionId;

    @Column(nullable = false)
    private Long supplierId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalCost;

    @Column(nullable = false, length = 32)
    private String status = "ORDERED";

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime updatedAt = LocalDateTime.now();

    protected PurchaseOrder() {}

    public PurchaseOrder(String poNumber, Long requisitionId, Long supplierId, BigDecimal totalCost) {
        this.poNumber = poNumber;
        this.requisitionId = requisitionId;
        this.supplierId = supplierId;
        this.totalCost = totalCost;
    }

    public Long getId() { return id; }
    public String getPoNumber() { return poNumber; }
    public Long getRequisitionId() { return requisitionId; }
    public Long getSupplierId() { return supplierId; }
    public BigDecimal getTotalCost() { return totalCost; }
    public String getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public void setStatus(String status) {
        this.status = status;
        this.updatedAt = LocalDateTime.now();
    }
}
