package com.example.demo.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "requisition_items")
public class RequisitionItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long requisitionId;

    @Column(nullable = false, length = 255)
    private String itemName;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal unitPrice;

    private LocalDate requiredDate;

    protected RequisitionItem() {}

    public RequisitionItem(Long requisitionId, String itemName, String description, Integer quantity,
                           BigDecimal unitPrice, LocalDate requiredDate) {
        this.requisitionId = requisitionId;
        this.itemName = itemName;
        this.description = description;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.requiredDate = requiredDate;
    }

    public Long getId() { return id; }
    public Long getRequisitionId() { return requisitionId; }
    public String getItemName() { return itemName; }
    public String getDescription() { return description; }
    public Integer getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public LocalDate getRequiredDate() { return requiredDate; }
}
