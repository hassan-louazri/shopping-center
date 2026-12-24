package com.storebackend.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;

import com.storebackend.models.OrderDTO;
import com.storebackend.models.Checkout;
import com.storebackend.entities.Order;
import org.springframework.security.core.Authentication;
import com.storebackend.service.OrderService;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {
    
    private final OrderService orderService;

    @Autowired
    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<List<Order>> workQueue(@RequestParam(defaultValue = "OPEN") String status,
                                                   @RequestParam(defaultValue = "0") int page) {
        var orders = orderService.workQueue(status, page);
        return ResponseEntity.ok().header("X-Total-Count", String.valueOf(orders.getTotalElements()))
                .body(orders.getContent());
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('ADMIN')")
    public Order fulfill(@PathVariable String id, @RequestBody OrderService.Action change) {
        return orderService.fulfill(id, change);
    }

    @GetMapping("/{id}")
    @PostAuthorize("!returnObject.statusCode.is2xxSuccessful() or hasAuthority('ADMIN') or (hasAuthority('USER') and returnObject.body.user == authentication.name)")
    public ResponseEntity<?> getOrder(@PathVariable String id) {
        return ResponseEntity.ok(orderService.getOrder(id));
    }

    @PostMapping("/checkout")
    @PreAuthorize("hasAuthority('USER')")
    public ResponseEntity<Order> checkout(@RequestBody Checkout input, Authentication authentication) {
        return ResponseEntity.ok(orderService.checkout(authentication.getName(), input));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ADMIN') or (hasAuthority('USER') and (#orderDTO.userId == null or #orderDTO.userId.isBlank() or #orderDTO.userId == authentication.name))")
    public ResponseEntity<?> newOrder(@RequestBody OrderDTO orderDTO) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.newOrder(orderDTO));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('USER') or hasAuthority('ADMIN')")
    public ResponseEntity<?> updateOrder(@PathVariable String id, @RequestBody OrderDTO orderDTO) {
        return ResponseEntity.ok(orderService.updateOrder(id, orderDTO));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('USER') or hasAuthority('ADMIN')")
    public ResponseEntity<?> cancelOrder(@PathVariable String id) {
        orderService.cancelOrder(id);
        return ResponseEntity.noContent().build();
    }
}
