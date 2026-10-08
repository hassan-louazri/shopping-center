package com.storebackend.models;

import com.storebackend.entities.User;

public record UserResponse(String id, String name, String mail, String phone,
                           String country, String address, String role) {
    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getMail(), user.getPhone(),
                user.getCountry(), user.getAddress(), user.getRole());
    }
}
