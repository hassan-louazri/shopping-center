package com.storebackend.service;

import com.storebackend.entities.Order;
import com.storebackend.entities.User;
import com.storebackend.exceptions.BadRequestException;
import com.storebackend.models.UserDTO;
import com.storebackend.repository.OrderRepository;
import com.storebackend.repository.UserRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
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
        if(!userValidator(userDTO)) {
            throw new BadRequestException("Invalid Request. Please check user data.");
        }
        // check if user already exists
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
        if(found.isPresent()) return found;
        else throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public void updateUser(String id, UserDTO userDTO) {
        // check id is valid
        requireId(id);
        // Vérifiez les informations de l'utilisateur avant la mise à jour
        if(!userValidator(userDTO)) throw new BadRequestException("Invalid request. Incorrect information was provided.");

        // check user is valid and present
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

    public Boolean deleteUser(String id) {
        requireId(id);
        Optional<User> exists = userRepository.findById(id);
        if(exists.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        
        userRepository.deleteById(id);
        return true;
    }

    public List<Order> getUserOrders(String userId) {
        requireId(userId);
        if (!userRepository.existsById(userId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");

        List<Order> allOrders = orderRepository.findAll();
        List<Order> userOrders = new ArrayList<Order>();

        for(Order order: allOrders) {
            if(order.getUser() != null && order.getUser().equals(userId)) userOrders.add(order);
        }
        return userOrders;
    }

    private boolean userValidator(UserDTO userDTO) {
        return userDTO != null && userDTO.getName() != null && !userDTO.getName().isBlank()
                && userDTO.getAddress() != null && !userDTO.getAddress().isBlank()
                && userDTO.getPassword() != null && !userDTO.getPassword().isBlank()
                && userDTO.getPassword().length() >= 8
                && userDTO.getPassword().getBytes(StandardCharsets.UTF_8).length <= 72
                && userDTO.getMail() != null && userDTO.getPhone() != null && userDTO.getCountry() != null
                && validateEmail(userDTO.getMail()) && validatePhone(userDTO.getPhone()) && validateCountry(userDTO.getCountry());
    }

    private User saveUser(User user) {
        try {
            return userRepository.save(user);
        } catch (DuplicateKeyException e) {
            throw new BadRequestException("Invalid Request. User already exists.");
        }
    }

    private boolean validateEmail(String mail) {
        return EMAIL.matcher(mail).matches();
    }

    private boolean validatePhone(String phone) {
        // Preserve ten-digit local numbers; international numbers allow grouped spaces/hyphens.
        return phone.matches("[0-9]{10}")
                || phone.matches("\\+[1-9][0-9]*(?:[ -][0-9]+)*")
                && phone.replace(" ", "").replace("-", "").matches("\\+[1-9][0-9]{7,14}");
    }

    private void requireId(String id) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("User ID cannot be null or empty.");
    }

    private boolean validateCountry(String country) {
        //TODO: change
        String[] availableCountries = {"Morocco", "France", "USA", "UK"};
        for(String availableCountry : availableCountries) {
            if(country.equalsIgnoreCase(availableCountry)) return true;
        }

        return false;
    }
}
