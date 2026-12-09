package com.example.demo.service;

import com.example.demo.model.AuditLog;
import com.example.demo.model.Approval;
import com.example.demo.model.Notification;
import com.example.demo.model.ProcurementOrder;
import com.example.demo.model.PurchaseOrder;
import com.example.demo.model.RequisitionItem;
import com.example.demo.model.Supplier;
import com.example.demo.repository.AuditLogRepository;
import com.example.demo.repository.ApprovalRepository;
import com.example.demo.repository.AppUserRepository;
import com.example.demo.repository.NotificationRepository;
import com.example.demo.repository.OrderRepository;
import com.example.demo.repository.PurchaseOrderRepository;
import com.example.demo.repository.RequisitionItemRepository;
import com.example.demo.repository.SupplierRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
public class ProcurementService {
    private static final Set<String> ORDER_STATUSES =
            Set.of("PENDING", "APPROVED", "REJECTED", "ORDERED", "FULFILLED");

    private final SupplierRepository supplierRepository;
    private final OrderRepository orderRepository;
    private final AuditLogRepository auditLogRepository;
    private final ApprovalRepository approvalRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final RequisitionItemRepository requisitionItemRepository;
    private final NotificationRepository notificationRepository;
    private final AppUserRepository appUserRepository;

    public ProcurementService(SupplierRepository supplierRepository,
                              OrderRepository orderRepository,
                              AuditLogRepository auditLogRepository,
                              ApprovalRepository approvalRepository,
                              PurchaseOrderRepository purchaseOrderRepository,
                              RequisitionItemRepository requisitionItemRepository,
                              NotificationRepository notificationRepository,
                              AppUserRepository appUserRepository) {
        this.supplierRepository = supplierRepository;
        this.orderRepository = orderRepository;
        this.auditLogRepository = auditLogRepository;
        this.approvalRepository = approvalRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.requisitionItemRepository = requisitionItemRepository;
        this.notificationRepository = notificationRepository;
        this.appUserRepository = appUserRepository;
    }

    @Transactional
    public Supplier createSupplier(Supplier supplier, String actor) {
        supplier.setStatus(normalizeSupplierStatus(supplier.getStatus()));
        if (supplierRepository.existsByCompanyNameIgnoreCase(supplier.getCompanyName().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A supplier with this company name already exists");
        }
        supplier.setCompanyName(supplier.getCompanyName().trim());
        Supplier saved = supplierRepository.save(supplier);
        audit("SUPPLIER", saved.getId(), "CREATED", actor, saved.getCompanyName());
        return saved;
    }

    @Transactional
    public Supplier updateSupplier(Long id, Supplier changes, String actor) {
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier not found"));
        if (!supplier.getCompanyName().equalsIgnoreCase(changes.getCompanyName().trim())
                && supplierRepository.existsByCompanyNameIgnoreCase(changes.getCompanyName().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A supplier with this company name already exists");
        }
        supplier.setCompanyName(changes.getCompanyName().trim());
        supplier.setContactPerson(changes.getContactPerson());
        supplier.setEmail(changes.getEmail());
        supplier.setPhone(changes.getPhone());
        supplier.setCategory(changes.getCategory());
        supplier.setStatus(normalizeSupplierStatus(changes.getStatus()));
        Supplier saved = supplierRepository.save(supplier);
        audit("SUPPLIER", saved.getId(), "UPDATED", actor, saved.getCompanyName());
        return saved;
    }

    @Transactional
    public void deleteSupplier(Long id, String actor) {
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier not found"));
        if (orderRepository.existsBySupplierId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This supplier is referenced by requisitions and cannot be deleted");
        }
        audit("SUPPLIER", id, "DELETED", actor, supplier.getCompanyName());
        supplierRepository.delete(supplier);
    }

    @Transactional
    public ProcurementOrder createOrder(ProcurementOrder order, String actor) {
        validateSupplier(order.getSupplierId());
        order.setStatus("PENDING");
        order.setRequesterUsername(actor);
        order.setRequisitionNumber("REQ-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        if (order.getUnitPrice() == null && order.getTotalCost() != null && order.getQuantity() != null) {
            order.setUnitPrice(order.getTotalCost().divide(java.math.BigDecimal.valueOf(order.getQuantity()), 2,
                    java.math.RoundingMode.HALF_UP));
        } else if (order.getUnitPrice() != null && order.getQuantity() != null) {
            order.setTotalCost(order.getUnitPrice().multiply(java.math.BigDecimal.valueOf(order.getQuantity())));
        }
        ProcurementOrder saved = orderRepository.save(order);
        requisitionItemRepository.save(new RequisitionItem(saved.getId(), saved.getItemDescription(),
                saved.getItemDetails() == null ? saved.getJustification() : saved.getItemDetails(),
                saved.getQuantity(), saved.getUnitPrice(), saved.getRequiredDate()));
        notifyRole("APPROVER", "Requisition awaiting approval",
                saved.getRequisitionNumber() + " is awaiting your review.", saved.getId());
        audit("ORDER", saved.getId(), "SUBMITTED", actor, saved.getItemDescription());
        return saved;
    }

    @Transactional
    public ProcurementOrder updateOrderStatus(Long id, String requestedStatus, String actor, String comment) {
        ProcurementOrder order = orderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Requisition not found"));
        String nextStatus = requestedStatus == null ? "" : requestedStatus.trim().toUpperCase(Locale.ROOT);
        if (!ORDER_STATUSES.contains(nextStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported order status");
        }

        boolean validTransition = switch (order.getStatus()) {
            case "PENDING" -> Set.of("APPROVED", "REJECTED").contains(nextStatus);
            case "APPROVED" -> Set.of("ORDERED", "REJECTED").contains(nextStatus);
            case "ORDERED" -> "FULFILLED".equals(nextStatus);
            default -> false;
        };
        if (!validTransition) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot change status from " + order.getStatus() + " to " + nextStatus);
        }

        order.setStatus(nextStatus);
        if ("REJECTED".equals(nextStatus)) {
            if (comment == null || comment.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A rejection comment is required");
            }
            order.setRejectionComment(comment.trim());
        }
        ProcurementOrder saved = orderRepository.save(order);
        if ("APPROVED".equals(nextStatus) || "REJECTED".equals(nextStatus)) {
            approvalRepository.save(new Approval(saved.getId(), nextStatus, actor, comment));
        }
        if ("ORDERED".equals(nextStatus)) {
            purchaseOrderRepository.save(new PurchaseOrder("PO-" + String.format("%06d", saved.getId()),
                    saved.getId(), saved.getSupplierId(), saved.getTotalCost()));
        }
        if ("FULFILLED".equals(nextStatus)) {
            purchaseOrderRepository.findByRequisitionId(saved.getId())
                    .ifPresent(purchaseOrder -> purchaseOrder.setStatus("FULFILLED"));
        }
        notifyRole("REQUESTER", saved.getRequisitionNumber() + " " + nextStatus.toLowerCase(Locale.ROOT),
                comment == null || comment.isBlank() ? "Status updated to " + nextStatus + "."
                        : "Status updated to " + nextStatus + ": " + comment.trim(), saved.getId());
        audit("ORDER", saved.getId(), nextStatus, actor, saved.getItemDescription());
        return saved;
    }

    public List<AuditLog> getAuditLogs() {
        return auditLogRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<Notification> getNotifications(String username) {
        return notificationRepository.findTop50ByRecipientOrderByCreatedAtDesc(username);
    }

    @Transactional
    public Notification markNotificationRead(Long id, String username) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        if (!notification.getRecipient().equals(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Notification belongs to another user");
        }
        notification.markRead();
        return notification;
    }

    public List<Approval> getApprovals(Long requisitionId) {
        if (!orderRepository.existsById(requisitionId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Requisition not found");
        }
        return approvalRepository.findAllByRequisitionIdOrderByDecidedAtDesc(requisitionId);
    }

    public List<PurchaseOrder> getPurchaseOrders() {
        return purchaseOrderRepository.findAllByOrderByCreatedAtDesc();
    }

    private void validateSupplier(Long supplierId) {
        if (supplierId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supplier is required");
        }
        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supplier not found"));
        if (!"ACTIVE".equalsIgnoreCase(supplier.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supplier is not active");
        }
    }

    private String normalizeSupplierStatus(String status) {
        String normalized = status == null || status.isBlank()
                ? "ACTIVE" : status.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ACTIVE", "INACTIVE", "UNDER_REVIEW").contains(normalized)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported supplier status");
        }
        return normalized;
    }

    private void audit(String entityType, Long entityId, String action, String actor, String details) {
        auditLogRepository.save(new AuditLog(entityType, entityId, action, actor, details));
    }

    private void notifyRole(String role, String title, String message, Long requisitionId) {
        appUserRepository.findAll().stream().filter(user -> user.getRole().equals(role) && user.isEnabled())
                .forEach(user -> notificationRepository.save(
                        new Notification(user.getUsername(), title, message, requisitionId)));
    }
}
