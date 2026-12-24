package com.storebackend.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.storebackend.entities.Order;

public interface OrderRepository extends MongoRepository<Order, String> {
    boolean existsByUser(String user);
    Page<Order> findByUser(String user, Pageable page);
}
