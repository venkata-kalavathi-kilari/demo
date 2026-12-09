package com.example.demo;

import com.example.demo.model.ProcurementOrder;
import com.example.demo.repository.AuditLogRepository;
import com.example.demo.repository.OrderRepository;
import com.example.demo.repository.SupplierRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.Map;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/procure_sys_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
        "spring.datasource.username=${DATABASE_USERNAME:root}",
        "spring.datasource.password=${DATABASE_PASSWORD}",
        "procurement.security.admin-password=test-admin-password",
        "procurement.security.approver-password=test-approver-password",
        "procurement.security.requester-password=test-requester-password"
})
@AutoConfigureMockMvc
class ProcurementApiTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private SupplierRepository supplierRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private AuditLogRepository auditLogRepository;

    @BeforeEach
    void clearData() {
        auditLogRepository.deleteAll();
        orderRepository.deleteAll();
        supplierRepository.deleteAll();
    }

    @Test
    void supplierAndRequisitionFollowApprovalLifecycleAndCreateAuditEvents() throws Exception {
        String supplierJson = mockMvc.perform(post("/api/suppliers")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyName":"Acme Systems","contactPerson":"Ada","email":"ada@acme.test","category":"IT & Technology"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("ACTIVE")))
                .andReturn().getResponse().getContentAsString();
        long supplierId = objectMapper.readTree(supplierJson).get("id").asLong();

        String orderJson = objectMapper.writeValueAsString(Map.of(
                "supplierId", supplierId,
                "itemDescription", "Laptop",
                "quantity", 2,
                "totalCost", 2400,
                "requesterName", "Taylor",
                "department", "Engineering",
                "category", "IT & Technology"));
        String createdOrder = mockMvc.perform(post("/api/orders")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("PENDING")))
                .andReturn().getResponse().getContentAsString();
        long orderId = objectMapper.readTree(createdOrder).get("id").asLong();

        mockMvc.perform(put("/api/orders/{id}/status", orderId).with(admin()).param("status", "APPROVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("APPROVED")));
        mockMvc.perform(put("/api/orders/{id}/status", orderId).with(admin()).param("status", "ORDERED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ORDERED")));
        mockMvc.perform(put("/api/orders/{id}/status", orderId).with(admin()).param("status", "FULFILLED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("FULFILLED")));

        mockMvc.perform(get("/api/reports/summary").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderCount", is(1)))
                .andExpect(jsonPath("$.fulfilledSpend", closeTo(2400.0, 0.001)));
        mockMvc.perform(get("/api/audit").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", is(5)));
    }

    @Test
    void rejectsInvalidOrderAndIllegalStatusTransition() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"supplierId":1,"itemDescription":"","quantity":0,"totalCost":-1,"requesterName":"","department":""}
                                """))
                .andExpect(status().isBadRequest());

        ProcurementOrder pendingOrder = new ProcurementOrder();
        pendingOrder.setStatus("PENDING");
        pendingOrder.setSupplierId(1L);
        pendingOrder.setItemDescription("Test");
        pendingOrder.setQuantity(1);
        pendingOrder.setRequesterName("Taylor");
        pendingOrder.setDepartment("Engineering");
        pendingOrder.setTotalCost(java.math.BigDecimal.ONE);
        ProcurementOrder saved = orderRepository.save(pendingOrder);

        mockMvc.perform(put("/api/orders/{id}/status", saved.getId()).with(admin()).param("status", "FULFILLED"))
                .andExpect(status().isConflict());
    }

    @Test
    void requesterCanSubmitButCannotApproveOrManageSuppliers() throws Exception {
        mockMvc.perform(get("/api/session").with(requester()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]", is("REQUESTER")));

        mockMvc.perform(put("/api/orders/1/status").with(requester()).param("status", "APPROVED"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/suppliers").with(requester())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"companyName":"Forbidden Supplier"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/users/1/enabled").with(requester()).param("enabled", "false"))
                .andExpect(status().isForbidden());
    }

    private RequestPostProcessor admin() {
        return httpBasic("admin", "test-admin-password");
    }

    private RequestPostProcessor requester() {
        return httpBasic("requester", "test-requester-password");
    }
}
