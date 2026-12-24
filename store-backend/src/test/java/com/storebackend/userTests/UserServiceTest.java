package com.storebackend.userTests;

import com.storebackend.entities.Order;
import com.storebackend.entities.User;
import com.storebackend.exceptions.BadRequestException;
import com.storebackend.models.UserDTO;
import com.storebackend.repository.OrderRepository;
import com.storebackend.repository.UserRepository;
import com.storebackend.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private OrderRepository orderRepository;

    private UserService userService;

    @ParameterizedTest
    @ValueSource(strings = {"0123456789", "+33612345678", "+212612345678", "+1 202-555-0123", "+441234567890", "+12345678", "+123456789012345"})
    void acceptsLocalAndInternationalPhones(String phone) {
        var encoder = mock(org.springframework.security.crypto.password.PasswordEncoder.class);
        var service = new UserService(userRepository, orderRepository, encoder);
        when(encoder.encode("password123")).thenReturn("hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        UserDTO input = new UserDTO("Name", "password123", "user@example.technology", phone, "France", "Street");
        assertEquals(phone, service.createUser(input).getPhone());
        verify(encoder).encode("password123");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "123456789", "12345678901", "+0123456789", "+1234567", "+1234567890123456",
            "+33--612345678", "+33  612345678", "+33-", "123abc4567", "٠١٢٣٤٥٦٧٨٩", "+33612345678\n"})
    void rejectsInvalidPhonesWithoutRepositoryAccess(String phone) {
        UserDTO input = new UserDTO("Name", "password123", "user@example.com", phone, "France", "Street");
        assertThrows(BadRequestException.class, () -> userService.createUser(input));
        assertThrows(BadRequestException.class, () -> userService.updateUser("id", input));
        verifyNoInteractions(userRepository, orderRepository);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rejectsMissingIdsBeforeRepositoryAccess(String id) {
        assertThrows(IllegalArgumentException.class, () -> userService.getUserById(id));
        assertThrows(IllegalArgumentException.class, () -> userService.updateUser(id, new UserDTO()));
        assertThrows(IllegalArgumentException.class, () -> userService.deleteUser(id));
        assertThrows(IllegalArgumentException.class, () -> userService.getUserOrders(id, 0));
        verifyNoInteractions(userRepository, orderRepository);
    }

    @Test void rejectsNullDtos() {
        assertThrows(BadRequestException.class, () -> userService.createUser(null));
        assertThrows(BadRequestException.class, () -> userService.updateUser("id", null));
        verifyNoInteractions(userRepository, orderRepository);
    }

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, orderRepository, new BCryptPasswordEncoder(12));
    }

    // @BeforeEach
    // void setUp() {
    //     MockitoAnnotations.initMocks(this);
    // }

    @Test
    void createUserWhenInvalidData() {
        // Données utilisateur invalides
        UserDTO userDTO = new UserDTO("John Doe", "password123", "invalidEmail", "123456789", "Morocco", "123 Street");

        // Simuler le comportement du UserRepository pour findByMail

        // Assurez-vous que lorsque la méthode createUser est appelée avec des données utilisateur invalides,
        // elle lève une BadRequestException
        assertThrows(BadRequestException.class, () -> userService.createUser(userDTO));
    }

    @Test
    void createUserAlreadyExists() {
        UserDTO userDTO = new UserDTO("John Doe", "password123", "john@example.com", "1234567890", "USA", "123 Street");
        when(userRepository.findByMail(userDTO.getMail())).thenReturn(Optional.of(new User()));

        assertThrows(BadRequestException.class, () -> userService.createUser(userDTO));
    }

    @Test
    void getUserByIdWhenExists() {
        String userId = "someId";
        when(userRepository.findById(userId)).thenReturn(Optional.of(new User()));

        Optional<User> user = userService.getUserById(userId);

        assertTrue(user.isPresent());
    }

    @Test
    void getUserByIdWhenDoesNotExist() {
        String userId = "nonExistentId";
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserById(userId))
                        .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                        .hasMessageContaining("404 NOT_FOUND");
    }

    @Test
    void getAllUsers() {
        List<User> userList = new ArrayList<>();
        when(userRepository.findAll()).thenReturn(userList);

        List<User> users = userService.getAllUsers();

        assertEquals(userList, users);
    }

    @Test
    void updateUserWhenUserDoesNotExist() {
        // Arrange
        String userId = "someId";
        UserDTO userDTO = new UserDTO("John Doe", "password123", "john@example.com", "1234567890", "USA", "123 Street");
        when(userRepository.findById(userId)).thenReturn(Optional.empty()); // Simuler un utilisateur inexistant

        // Act & Assert
        var exception = assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> userService.updateUser(userId, userDTO));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void updateUserWhenInvalidData() {
        // Arrange
        String userId = "someId";
        UserDTO userDTO = new UserDTO("John Doe", "password123", "john@example.com", "invalidPhone", "USA", "123 Street");

        // Act & Assert
        BadRequestException exception = assertThrows(BadRequestException.class, () -> userService.updateUser(userId, userDTO));
        assertEquals("Invalid request. Incorrect information was provided.", exception.getMessage());
    }




    @Test
    void updateUserDoesNotExist() {
        String userId = "nonExistentId";
        UserDTO userDTO = new UserDTO("John Doe", "password123", "john@example.com", "1234567890", "USA", "123 Street");
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> userService.updateUser(userId, userDTO));
    }

    @Test
    void rejectsOversizedInputsBeforeLookingUpCredentials() {
        UserDTO input = new UserDTO("a".repeat(121), "password1", "user@example.org", "0666666666", "France", "A");
        assertThrows(BadRequestException.class, () -> userService.createUser(input));
        input.setName("Sample");
        input.setMail("a".repeat(260) + "@example.net");
        assertThrows(BadRequestException.class, () -> userService.createUser(input));
        verifyNoInteractions(userRepository);
    }

    @Test
    void deleteUserSuccess() {
        // Given
        given(userRepository.findById(ArgumentMatchers.anyString())).willReturn(Optional.of(new User()));
        // When
        boolean result = userService.deleteUser("randomId123!");
        // Then
        assertTrue(result);
        verify(userRepository, times(1)).deleteById("randomId123!");
    }

    @Test
    void cannotRemoveAnAccountWithOrderHistory() {
        when(userRepository.findById("customer")).thenReturn(Optional.of(new User()));
        when(orderRepository.existsByUser("customer")).thenReturn(true);
        assertThatThrownBy(() -> userService.deleteUser("customer")).hasMessageContaining("409 CONFLICT");
        verify(userRepository, never()).deleteById(any());
    }

    @Test
    void deleteUserNotFound() {
        // Given
        String userId = "randomId124!!";
        given(userRepository.findById(userId)).willReturn(Optional.empty());
        // Then
        assertThatThrownBy(() -> userService.deleteUser(userId))
                    .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                    .hasMessageContaining("404 NOT_FOUND");
    }

    @Test
    void deleteUserIllegalArgument() {
        // Given
        String illegalId = null;
        // Then
        assertThatThrownBy(() -> userService.deleteUser(illegalId))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User ID cannot be null or empty.");
    }

    @Test
    void getUserOrdersExists() {
        String userId = "someId";
        var orders = new org.springframework.data.domain.PageImpl<>(List.of(new Order()));
        when(orderRepository.findByUser(eq(userId), any())).thenReturn(orders);
        when(userRepository.existsById(userId)).thenReturn(true);

        assertEquals(orders, userService.getUserOrders(userId, 0));
        verify(orderRepository, never()).findAll();
    }

    @Test
    void getUserOrdersDoesNotExist() {
        String userId = "nonExistentId";
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> userService.getUserOrders(userId, 0));
        verifyNoInteractions(orderRepository);
    }
}
