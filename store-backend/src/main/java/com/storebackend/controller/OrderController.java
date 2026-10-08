package com.storebackend.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;

import com.storebackend.entities.Order;
import com.storebackend.exceptions.BadRequestException;
import com.storebackend.models.OrderDTO;
import com.storebackend.service.OrderService;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {
    
    private final OrderService orderService;

    @Autowired
    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/{id}")
    @PostAuthorize("!returnObject.statusCode.is2xxSuccessful() or hasAuthority('ADMIN') or (hasAuthority('USER') and returnObject.body.user == authentication.name)")
    public ResponseEntity<?> getOrder(@PathVariable String id) throws Exception {
        try {
            Order order = orderService.getOrder(id);
            return ResponseEntity.ok(order);
        } catch (BadRequestException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ADMIN') or (hasAuthority('USER') and #orderDTO.userId == authentication.name)")
    public ResponseEntity<?> newOrder(@RequestBody OrderDTO orderDTO) throws Exception {
        try {
            Order newOrder = orderService.newOrder(orderDTO);
            return ResponseEntity.status(HttpStatus.CREATED).body(newOrder);
        } catch (BadRequestException e) {
            return ResponseEntity.badRequest().body("Invalid Request. Please Check DTO");
        }
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('USER') or hasAuthority('ADMIN')")
    public ResponseEntity<?> updateOrder(@PathVariable String id, @RequestBody OrderDTO orderDTO) {
        try {
            return ResponseEntity.ok(orderService.updateOrder(id, orderDTO));
        } catch (BadRequestException e) {
            return ResponseEntity.badRequest().body("Invalid Request. Please Check DTO");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('USER') or hasAuthority('ADMIN')")
    public ResponseEntity<?> cancelOrder(@PathVariable String id) {
        orderService.cancelOrder(id);
        return ResponseEntity.noContent().build();
    }
}
