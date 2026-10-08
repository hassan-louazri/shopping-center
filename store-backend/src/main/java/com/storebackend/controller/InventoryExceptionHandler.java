package com.storebackend.controller;

import com.mongodb.MongoException;
import com.storebackend.exceptions.BadRequestException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = {OrderController.class, ProductController.class})
public class InventoryExceptionHandler {
    @ExceptionHandler(BadRequestException.class)
    ResponseEntity<String> invalidInventoryRequest(BadRequestException exception) {
        return ResponseEntity.badRequest().body("Invalid order or inventory request");
    }
    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    ResponseEntity<String> inventoryFailure(RuntimeException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof OptimisticLockingFailureException
                    || cause instanceof MongoException mongo && mongo.hasErrorLabel("TransientTransactionError")) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body("Inventory changed; refresh and retry");
            }
        }
        // Never replay a whole order transaction after an unknown commit outcome.
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body("Inventory transaction unavailable; check the order before retrying");
    }
}
