package com.example.demo.controller;

import com.example.demo.model.AuditLog;
import com.example.demo.model.Approval;
import com.example.demo.model.Notification;
import com.example.demo.model.ProcurementOrder;
import com.example.demo.model.PurchaseOrder;
import com.example.demo.model.Supplier;
import com.example.demo.repository.OrderRepository;
import com.example.demo.repository.SupplierRepository;
import com.example.demo.service.ProcurementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class OrderController {

    private final SupplierRepository supplierRepository;
    private final OrderRepository orderRepository;
    private final ProcurementService procurementService;

    public OrderController(SupplierRepository supplierRepository,
                           OrderRepository orderRepository,
                           ProcurementService procurementService) {
        this.supplierRepository = supplierRepository;
        this.orderRepository = orderRepository;
        this.procurementService = procurementService;
    }

    @GetMapping("/suppliers")
    public List<Supplier> getAllSuppliers() {
        return supplierRepository.findAll();
    }

    @PostMapping("/suppliers")
    public ResponseEntity<Supplier> createSupplier(@Valid @RequestBody Supplier supplier,
                                                   Authentication authentication) {
        return ResponseEntity.status(201).body(procurementService.createSupplier(supplier, authentication.getName()));
    }

    @PutMapping("/suppliers/{id}")
    public Supplier updateSupplier(@PathVariable Long id, @Valid @RequestBody Supplier supplier,
                                   Authentication authentication) {
        return procurementService.updateSupplier(id, supplier, authentication.getName());
    }

    @GetMapping("/orders")
    public List<ProcurementOrder> getAllOrders() {
        return orderRepository.findAll();
    }

    @PostMapping("/orders")
    public ResponseEntity<ProcurementOrder> createOrder(@Valid @RequestBody ProcurementOrder order,
                                                        Authentication authentication) {
        return ResponseEntity.status(201).body(procurementService.createOrder(order, authentication.getName()));
    }

    @PutMapping("/orders/{id}/status")
    public ProcurementOrder updateOrderStatus(@PathVariable Long id, @RequestParam String status,
                                              @RequestParam(required = false) String comment,
                                              Authentication authentication) {
        return procurementService.updateOrderStatus(id, status, authentication.getName(), comment);
    }

    @GetMapping("/session")
    public Map<String, Object> getSession(Authentication authentication) {
        Map<String, Object> session = new LinkedHashMap<>();
        session.put("username", authentication.getName());
        session.put("roles", authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority().replace("ROLE_", ""))
                .toList());
        return session;
    }

    @GetMapping("/audit")
    public List<AuditLog> getAuditLogs() {
        return procurementService.getAuditLogs();
    }

    @GetMapping("/notifications")
    public List<Notification> getNotifications(Authentication authentication) {
        return procurementService.getNotifications(authentication.getName());
    }

    @PutMapping("/notifications/{id}/read")
    public Notification markNotificationRead(@PathVariable Long id, Authentication authentication) {
        return procurementService.markNotificationRead(id, authentication.getName());
    }

    @GetMapping("/orders/{id}/approvals")
    public List<Approval> getApprovals(@PathVariable Long id) {
        return procurementService.getApprovals(id);
    }

    @GetMapping("/purchase-orders")
    public List<PurchaseOrder> getPurchaseOrders() {
        return procurementService.getPurchaseOrders();
    }

    @DeleteMapping("/suppliers/{id}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void deleteSupplier(@PathVariable Long id, Authentication authentication) {
        procurementService.deleteSupplier(id, authentication.getName());
    }

    @GetMapping("/master-data")
    public Map<String, List<String>> getMasterData() {
        Map<String, List<String>> data = new LinkedHashMap<>();
        data.put("categories", List.of("IT & Technology", "Office Supplies", "Facilities", "Professional Services", "Travel"));
        data.put("departments", List.of("Engineering", "Finance", "Human Resources", "Information Technology", "Operations", "Sales"));
        data.put("supplierStatuses", List.of("ACTIVE", "INACTIVE", "UNDER_REVIEW"));
        data.put("orderStatuses", List.of("PENDING", "APPROVED", "REJECTED", "ORDERED", "FULFILLED"));
        return data;
    }

    @GetMapping("/reports/summary")
    public Map<String, Object> getReportSummary() {
        List<ProcurementOrder> orders = orderRepository.findAll();
        BigDecimal totalSpend = orders.stream().map(ProcurementOrder::getTotalCost)
                .filter(cost -> cost != null).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal fulfilledSpend = orders.stream().filter(order -> "FULFILLED".equals(order.getStatus()))
                .map(ProcurementOrder::getTotalCost).filter(cost -> cost != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal pendingSpend = orders.stream().filter(order -> "PENDING".equals(order.getStatus()))
                .map(ProcurementOrder::getTotalCost).filter(cost -> cost != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("orderCount", orders.size());
        summary.put("supplierCount", supplierRepository.count());
        summary.put("totalSpend", totalSpend);
        summary.put("fulfilledSpend", fulfilledSpend);
        summary.put("pendingSpend", pendingSpend);
        summary.put("statusCounts", orders.stream().map(ProcurementOrder::getStatus).distinct()
                .collect(LinkedHashMap::new,
                        (counts, status) -> counts.put(status,
                                (int) orders.stream().filter(order -> status.equals(order.getStatus())).count()),
                        LinkedHashMap::putAll));
        summary.put("pendingCount", orderRepository.countByStatus("PENDING"));
        summary.put("approvedCount", orderRepository.countByStatus("APPROVED"));
        summary.put("rejectedCount", orderRepository.countByStatus("REJECTED"));
        summary.put("purchaseOrderCount", procurementService.getPurchaseOrders().size());
        return summary;
    }

    @GetMapping(value = "/reports/orders.csv", produces = "text/csv")
    public ResponseEntity<String> downloadOrdersCsv() {
        StringBuilder csv = new StringBuilder("Order ID,Supplier ID,Item,Quantity,Total Cost,Requester,Department,Category,Status,Created At\n");
        for (ProcurementOrder order : orderRepository.findAll()) {
            csv.append(order.getId()).append(',')
                    .append(order.getSupplierId()).append(',')
                    .append(csvCell(order.getItemDescription())).append(',')
                    .append(order.getQuantity()).append(',')
                    .append(order.getTotalCost()).append(',')
                    .append(csvCell(order.getRequesterName())).append(',')
                    .append(csvCell(order.getDepartment())).append(',')
                    .append(csvCell(order.getCategory())).append(',')
                    .append(order.getStatus()).append(',')
                    .append(order.getCreatedAt()).append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=procurement-orders.csv")
                .contentType(new MediaType("text", "csv"))
                .body(csv.toString());
    }

    private String csvCell(String value) {
        if (value == null) return "";
        String safeValue = value.matches("^[=+@\\-].*") ? "'" + value : value;
        return "\"" + safeValue.replace("\"", "\"\"") + "\"";
    }
}
