package com.storebackend.service;

import com.storebackend.entities.Order;
import com.storebackend.entities.User;
import com.storebackend.exceptions.BadRequestException;
import com.storebackend.models.UserDTO;
import com.storebackend.models.Contact;
import com.storebackend.repository.OrderRepository;
import com.storebackend.repository.UserRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {
    private static final Pattern EMAIL = Pattern.compile("^[a-zA-Z0-9_+&*-]+(?:\\.[a-zA-Z0-9_+&*-]+)*@(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,63}$");
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public UserService(UserRepository userRepository, OrderRepository orderRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User createUser(UserDTO userDTO) {
        return createUser(userDTO, true);
    }

    public User register(UserDTO input) {
        return createUser(input, false);
    }

    private User createUser(UserDTO userDTO, boolean addressRequired) {
        if (!validUser(userDTO, addressRequired)) {
            throw new BadRequestException("Invalid Request. Please check user data.");
        }
        Optional<User> exists = userRepository.findByMail(userDTO.getMail());
        if(exists.isPresent()) {
            throw new BadRequestException("Invalid Request. User already exists.");
        }

        User user = new User(userDTO);
        user.setPasswordHash(passwordEncoder.encode(userDTO.getPassword()));
        user.setRole("USER");
        return saveUser(user);
    }

    public Optional<User> getUserById(String id) {
        requireId(id);
        Optional<User> found = userRepository.findById(id);
        if (found.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        return found;
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional
    public void updateContact(String id, Contact contact) {
        if (contact == null || !contact.valid(false)) throw new BadRequestException("Invalid contact");
        User user = getUserById(id).orElseThrow();
        user.setName(contact.name());
        user.setPhone(contact.phone());
        user.setAddress(contact.address());
        user.setCountry(contact.country());
        saveUser(user);
    }

    @Transactional
    public void updateUser(String id, UserDTO userDTO) {
        requireId(id);
        if (!validUser(userDTO, true)) throw new BadRequestException("Invalid request. Incorrect information was provided.");

        Optional<User> optionalUser = userRepository.findById(id);
        if (optionalUser.isPresent()) {
            User user = optionalUser.get();
            if (userRepository.findByMail(userDTO.getMail()).filter(other -> !id.equals(other.getId())).isPresent()) {
                throw new BadRequestException("Invalid Request. User already exists.");
            }
            user.setName(userDTO.getName());
            user.setMail(userDTO.getMail());
            user.setPhone(userDTO.getPhone());
            user.setCountry(userDTO.getCountry());
            user.setAddress(userDTO.getAddress());
            user.setPasswordHash(passwordEncoder.encode(userDTO.getPassword()));
            saveUser(user);
        } else {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }
    }

    @Transactional
    public Boolean deleteUser(String id) {
        requireId(id);
        Optional<User> exists = userRepository.findById(id);
        if(exists.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        if (orderRepository.existsByUser(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Account has order history");
        }

        userRepository.deleteById(id);
        return true;
    }

    public Page<Order> getUserOrders(String userId, int page) {
        requireId(userId);
        if (page < 0 || page > 10000) throw new BadRequestException("Invalid history page");
        if (!userRepository.existsById(userId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        return orderRepository.findByUser(userId, PageRequest.of(page, 20, Sort.by(Sort.Direction.DESC, "createdAt", "_id")));
    }

    private boolean validUser(UserDTO userDTO, boolean addressRequired) {
        return userDTO != null
                && userDTO.getPassword() != null && !userDTO.getPassword().isBlank()
                && userDTO.getPassword().length() >= 8
                && userDTO.getPassword().getBytes(StandardCharsets.UTF_8).length <= 72
                && userDTO.getMail() != null && userDTO.getMail().length() <= 254 && EMAIL.matcher(userDTO.getMail()).matches()
                && new Contact(userDTO.getName(), userDTO.getPhone(), userDTO.getCountry(), userDTO.getAddress())
                    .valid(addressRequired);
    }

    private User saveUser(User user) {
        try {
            return userRepository.save(user);
        } catch (DuplicateKeyException e) {
            throw new BadRequestException("Invalid Request. User already exists.");
        }
    }

    private void requireId(String id) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("User ID cannot be null or empty.");
    }
}
