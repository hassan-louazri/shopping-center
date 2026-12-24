package com.storebackend.config;

import org.bson.Document;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/** A standalone database answers a ping but cannot reserve stock in a transaction. */
@Component
public class InventoryHealthIndicator implements HealthIndicator {
    private final MongoTemplate mongo;

    public InventoryHealthIndicator(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public Health health() {
        try {
            var hello = mongo.executeCommand(new Document("hello", 1));
            boolean transactions = hello.containsKey("setName") || "isdbgrid".equals(hello.getString("msg"));
            return transactions && hello.getBoolean("isWritablePrimary", false)
                    ? Health.up().build() : Health.down().build();
        } catch (DataAccessException e) {
            return Health.down().build();
        }
    }
}
