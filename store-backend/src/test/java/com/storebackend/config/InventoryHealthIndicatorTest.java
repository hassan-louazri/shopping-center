package com.storebackend.config;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Status;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class InventoryHealthIndicatorTest {
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final InventoryHealthIndicator health = new InventoryHealthIndicator(mongo);

    @Test void onlyWritableTransactionCapableServersPassReadiness() {
        var server = new Document("isWritablePrimary", true);
        when(mongo.executeCommand(new Document("hello", 1))).thenReturn(server);
        assertThat(health.health().getStatus()).isEqualTo(Status.DOWN);
        server.append("setName", "test");
        assertThat(health.health().getStatus()).isEqualTo(Status.UP);
        server.put("isWritablePrimary", false);
        assertThat(health.health().getStatus()).isEqualTo(Status.DOWN);
    }

    @Test void databaseFailuresHaveNoPublicDetails() {
        when(mongo.executeCommand(any(Document.class))).thenThrow(new DataAccessResourceFailureException("internal"));
        var result = health.health();
        assertThat(result.getStatus()).isEqualTo(Status.DOWN);
        assertThat(result.getDetails()).isEmpty();
    }
}
