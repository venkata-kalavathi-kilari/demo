package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "approvals")
public class Approval {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long requisitionId;

    @Column(nullable = false, length = 32)
    private String decision;

    @Column(nullable = false, length = 80)
    private String approver;

    @Column(length = 1000)
    private String comment;

    @Column(nullable = false, updatable = false)
    private LocalDateTime decidedAt = LocalDateTime.now();

    protected Approval() {}

    public Approval(Long requisitionId, String decision, String approver, String comment) {
        this.requisitionId = requisitionId;
        this.decision = decision;
        this.approver = approver;
        this.comment = comment;
    }

    public Long getId() { return id; }
    public Long getRequisitionId() { return requisitionId; }
    public String getDecision() { return decision; }
    public String getApprover() { return approver; }
    public String getComment() { return comment; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
}
