package com.storebackend.userTests;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import com.storebackend.security.TestSecurityConfig;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import tools.jackson.databind.ObjectMapper;
import com.storebackend.controller.UserController;
import com.storebackend.entities.User;
import com.storebackend.exceptions.BadRequestException;
import com.storebackend.models.UserDTO;
import com.storebackend.service.UserService;

@WebMvcTest(UserController.class)
@Import(TestSecurityConfig.class)
@ExtendWith(MockitoExtension.class)
public class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @InjectMocks
    private UserController userController;
    
    private final String apiUrl = "/api/v1/users";

    @Test
    void createUserSuccess() throws Exception {
        UserDTO validDTO = new UserDTO(
            "testName",
            "password123",
            "random@mail.com",
            "0588212502",
            "USA",
            "15 Random street, State, 52022"
        );
        User newUser = new User(validDTO);
        // Given
        given(userService.createUser(validDTO)).willReturn(newUser);
        // When
        ResultActions response = mockMvc.perform(MockMvcRequestBuilders.post(apiUrl)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(asJsonString(validDTO)));
        // Then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(newUser.getName()))
                .andExpect(jsonPath("$.mail").value(newUser.getMail()))
                .andExpect(jsonPath("$.phone").value(newUser.getPhone()));
    }

    @Test
    void createUserBadRequest() throws Exception {
        // Arrange
        UserDTO invalidUserDTO = new UserDTO("testName",
        "password123",
        "",
        "0588212502",
        "USA",
        "15 Random street, State, 52022");

        given(userService.createUser(invalidUserDTO)).willThrow(BadRequestException.class);

        // Act
        ResultActions resultActions = mockMvc.perform(MockMvcRequestBuilders.post(apiUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .content(asJsonString(invalidUserDTO)));

        // Assert
        resultActions.andExpect(status().isBadRequest())
                     .andExpect(jsonPath("$.status").value(400))
                     .andExpect(jsonPath("$.detail").value("Invalid request data"));
    }

    @Test
    void createUserAlreadyExists() throws Exception {
        UserDTO alreadyExistsDto = new UserDTO("testName",
        "password123",
        "user@test.com",
        "0588212502",
        "USA",
        "15 Random street, State, 52022");

        // Given
        given(userService.createUser(alreadyExistsDto)).willThrow(BadRequestException.class);
        //Then
        ResultActions resultActions = mockMvc.perform(MockMvcRequestBuilders.post(apiUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .content(asJsonString(alreadyExistsDto)));

        // Assert
        resultActions.andExpect(status().isBadRequest())
                     .andExpect(jsonPath("$.status").value(400))
                     .andExpect(jsonPath("$.detail").value("Invalid request data"));
    }

    @Test
    void getUserByIdSuccess() throws Exception {
        String userId = "testUserId123!!";
        // Given
        given(userService.getUserById(userId)).willReturn(Optional.of(new User()));
        //When
        ResultActions response = mockMvc
                        .perform(MockMvcRequestBuilders.get(apiUrl + "/{id}", userId)
                        .contentType(MediaType.APPLICATION_JSON));
        // Then
        response.andExpect(status().isOk());
    }

    @Test
    void getUserByIdNotFound() throws Exception {
        String orderId = "missing-user";
        // Given
        given(userService.getUserById(orderId)).willReturn(Optional.empty());
        // When
        ResultActions response = mockMvc
                        .perform(MockMvcRequestBuilders.get(apiUrl + "/{id}", orderId)
                        .contentType(MediaType.APPLICATION_JSON));
        // Then
        response.andExpect(status().isNotFound());
        // Then
    }

    @Test
    void updateUserSuccess() throws Exception {
        // Given
        String userId = "testUserId123!!";
        UserDTO validUserDto = new UserDTO("testName",
                                        "password123",
                                        "email@company.com",
                                        "0588212502",
                                        "USA",
                                        "15 Random street, State, 52022");
        // When
        ResultActions response = mockMvc.perform(MockMvcRequestBuilders.put(apiUrl + "/{id}", userId)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(asJsonString(validUserDto)));
        // Then
        response.andExpect(status().isNoContent());
    }

    @Test
    void updateUserBadRequest() throws Exception {
        // Given
        String userId = "testUserId123!!";
        // invalid dto or user not found
        UserDTO invalidUserDto = new UserDTO("testName",
                                        "password123",
                                        "wrongemail@com",
                                        "0502",
                                        "USA",
                                        "15 Random street, State, 52022"
                                        );
        // When
        doThrow(new BadRequestException("Invalid data")).when(userService).updateUser(userId, invalidUserDto);
        ResultActions response = mockMvc.perform(MockMvcRequestBuilders.put(apiUrl + "/{id}", userId)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(asJsonString(invalidUserDto)));
        // Then
        response.andExpect(status().isBadRequest());
    }

    @Test
    void deleteUserSuccess() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.delete(apiUrl + "/user"))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        org.mockito.Mockito.verify(userService).deleteUser("user");
    }

    @Test
    void deleteUserIllegalArgument() throws Exception {
        given(userService.deleteUser("invalid")).willThrow(IllegalArgumentException.class);
        mockMvc.perform(MockMvcRequestBuilders.delete(apiUrl + "/invalid"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void deleteUserNotFound() throws Exception {
        given(userService.deleteUser("missing")).willThrow(new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "User not found"));
        mockMvc.perform(MockMvcRequestBuilders.delete(apiUrl + "/missing")).andExpect(status().isNotFound());
    }

    @Test
    void getAllUsers() throws Exception {
        User customer = new User();
        customer.setId("owner");
        customer.setPasswordHash("sensitive");
        given(userService.getAllUsers()).willReturn(List.of(customer));
        mockMvc.perform(MockMvcRequestBuilders.get(apiUrl)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("owner"))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void getUserOrders() throws Exception {
        given(userService.getUserOrders("owner", 0)).willReturn(org.springframework.data.domain.Page.empty());
        mockMvc.perform(MockMvcRequestBuilders.get(apiUrl + "/owner/orders"))
                .andExpect(status().isOk()).andExpect(content().json("[]"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("X-Total-Count", "0"));
        org.mockito.Mockito.verify(userService).getUserOrders("owner", 0);
    }

    private static String asJsonString(Object obj) throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        if (obj instanceof UserDTO user) {
            var json = objectMapper.valueToTree(user);
            ((tools.jackson.databind.node.ObjectNode) json).put("password", user.getPassword());
            return objectMapper.writeValueAsString(json);
        }
        return objectMapper.writeValueAsString(obj);
    }
}
