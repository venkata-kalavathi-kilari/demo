package com.example.demo.controller;

import com.example.demo.model.ProcurementOrder;
import com.example.demo.model.Supplier;
import com.example.demo.repository.OrderRepository;
import com.example.demo.repository.SupplierRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class OrderController {

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private OrderRepository orderRepository;

    // Endpoint to get all suppliers
    @GetMapping("/suppliers")
    public List<Supplier> getAllSuppliers() {
        return supplierRepository.findAll();
    }

    // Endpoint to get all procurement orders
    @GetMapping("/orders")
    public List<ProcurementOrder> getAllOrders() {
        return orderRepository.findAll();
    }

    // Endpoint to create a new procurement order
    @PostMapping("/orders")
    public ProcurementOrder createOrder(@RequestBody ProcurementOrder order) {
        return orderRepository.save(order);
    }

    // Endpoint to update order status
    @PutMapping("/orders/{id}/status")
    public ProcurementOrder updateOrderStatus(@PathVariable Long id, @RequestParam String status) {
        ProcurementOrder order = orderRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Order not found with id: " + id));
        order.setStatus(status);
        return orderRepository.save(order);
    }
}