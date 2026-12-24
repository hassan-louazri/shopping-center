package com.storebackend.repository;

import com.storebackend.entities.User;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;

public interface UserRepository extends MongoRepository<User, String> {

    Optional<User> findByMail(String mail);

    // Writing the same document as account deletion prevents a checkout/delete race.
    @Query("{'_id': ?0}")
    @Update("{'$inc': {'ordersPlaced': 1}}")
    long recordOrder(String userId);
}
