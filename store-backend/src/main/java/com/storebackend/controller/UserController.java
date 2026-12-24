package com.storebackend.controller;

import com.storebackend.entities.Order;
import com.storebackend.entities.User;
import com.storebackend.models.UserDTO;
import com.storebackend.models.Contact;
import com.storebackend.models.UserResponse;
import com.storebackend.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    @Autowired
    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping(params = "!profile")
    public ResponseEntity<?> createUser(@RequestBody UserDTO userDTO) {
        User newUser = userService.createUser(userDTO);
        return ResponseEntity.ok(UserResponse.from(newUser));
    }

    @PostMapping(params = "profile=basic")
    public UserResponse register(@RequestBody UserDTO input) {
        return UserResponse.from(userService.register(input));
    }

    @GetMapping("/me")
    @PreAuthorize("hasAuthority('USER')")
    public UserResponse current(Authentication authentication) {
        return UserResponse.from(userService.getUserById(authentication.getName()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found")));
    }

    @PutMapping("/me/contact")
    @PreAuthorize("hasAuthority('USER')")
    public ResponseEntity<Void> updateContact(Authentication authentication, @RequestBody Contact contact) {
        userService.updateContact(authentication.getName(), contact);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN') or (hasAuthority('USER') and #id == authentication.name)")
    public ResponseEntity<UserResponse> getUserById(@PathVariable String id) {
        Optional<User> user = userService.getUserById(id);
        return ResponseEntity.ok(UserResponse.from(user.orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"))));
    }

    @GetMapping("/{id}/orders")
    @PreAuthorize("hasAuthority('ADMIN') or (hasAuthority('USER') and #id == authentication.name)")
    public ResponseEntity<List<Order>> getUserOrders(@PathVariable String id, @RequestParam(defaultValue = "0") int page) {
        var result = userService.getUserOrders(id, page);
        return ResponseEntity.ok().header("X-Total-Count", String.valueOf(result.getTotalElements())).body(result.getContent());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN') or (hasAuthority('USER') and #id == authentication.name)")
    public ResponseEntity<?> updateUser(@PathVariable String id, @RequestBody UserDTO userDTO) {
        userService.updateUser(id, userDTO);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN') or (hasAuthority('USER') and #id == authentication.name)")
    public ResponseEntity<?> deleteUser(@PathVariable String id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers().stream().map(UserResponse::from).toList());
    }
}
