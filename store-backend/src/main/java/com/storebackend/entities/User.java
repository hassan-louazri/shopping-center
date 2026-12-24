package com.storebackend.entities;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import com.storebackend.models.UserDTO;

@Document(collection = "users")
public class User {
    @Id
    private String id;
    private String name;
    @JsonIgnore
    private String passwordHash;
    @JsonIgnore
    private long credentialVersion;
    private String role = "USER";
    @Indexed(unique = true)
    private String mail;
    private String phone;
    private String country;
    private String address;
    @JsonIgnore
    private long ordersPlaced;


    public User() {
    }

    public User(UserDTO userDTO) {
        this.name = userDTO.getName();
        this.mail = userDTO.getMail();
        this.phone = userDTO.getPhone();
        this.country = userDTO.getCountry();
        this.address = userDTO.getAddress();
    }

    // Getters and Setters

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        if (this.passwordHash != null) credentialVersion++;
        this.passwordHash = passwordHash;
    }

    public long getCredentialVersion() {
        return credentialVersion;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getMail() {
        return mail;
    }

    public void setMail(String mail) {
        this.mail = mail;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }



}
