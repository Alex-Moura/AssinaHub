package br.com.assinahub.controllers;


import br.com.assinahub.config.SecurityConfig;
import br.com.assinahub.dtos.user.UserResponseDTO;
import br.com.assinahub.exceptions.ConflictException;
import br.com.assinahub.exceptions.ResourceNotFoundException;
import br.com.assinahub.exceptions.handler.GlobalExceptionHandler;
import br.com.assinahub.services.UserService;
import fixtures.UserFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static fixtures.UserFixture.createRequestJson;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@DisplayName("UserController")
public class UserControllerTest {

    private static final UUID ID = UserFixture.USER_ID;
    private static final String NEW_EMAIL = "novo@email.com";
    private static final String NEW_PHONE = "11888888888";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @Nested
    @DisplayName("POST /users")
    class Create {

        @Test
        @DisplayName("should return 201 with the created user")
        void shouldReturn201() throws Exception {
            UserResponseDTO response = UserFixture.userResponse();
            when(userService.create(UserFixture.userRequest())).thenReturn(response);

            mockMvc.perform(post("/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createRequestJson(UserFixture.EMAIL, UserFixture.PHONE)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(ID.toString()))
                    .andExpect(jsonPath("$.name").value(UserFixture.NAME))
                    .andExpect(jsonPath("$.email").value(UserFixture.EMAIL))
                    .andExpect(jsonPath("$.phone").value(UserFixture.PHONE))
                    .andExpect(jsonPath("$.password").doesNotExist());

            verify(userService).create(UserFixture.userRequest());
        }

        @Test
        @DisplayName("should return 400 with field errors when the body is empty")
        void shouldReturn400WhenBodyIsEmpty() throws Exception {
            mockMvc.perform(post("/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").value("Erro de validação"))
                    .andExpect(jsonPath("$.errors.name").exists())
                    .andExpect(jsonPath("$.errors.email").exists())
                    .andExpect(jsonPath("$.errors.password").exists())
                    .andExpect(jsonPath("$.errors.phone").exists());

            verifyNoInteractions(userService);
        }
        @Test
        @DisplayName("should return 400 when email is malformed")
        void shouldReturn400WhenEmailIsInvalid() throws Exception {
            mockMvc.perform(post("/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createRequestJson("not-an-email", UserFixture.PHONE)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.email").exists());

            verifyNoInteractions(userService);
        }
        @Test
        @DisplayName("should return 400 when phone has fewer than 10 digits")
        void shouldReturn400WhenPhoneIsInvalid() throws Exception {
            mockMvc.perform(post("/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createRequestJson(UserFixture.EMAIL, "12345")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.phone")
                            .value("telefone deve ter de 10 a 15 dígitos (somente números)"));

            verifyNoInteractions(userService);
        }
        @Test
        @DisplayName("should return 409 when the email is already registered")
        void shouldReturn409WhenEmailAlreadyRegistered() throws Exception {
            when(userService.create(any())).thenThrow(new ConflictException("Email já cadastrado"));

            mockMvc.perform(post("/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createRequestJson(UserFixture.EMAIL, UserFixture.PHONE)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.error").value("Conflict"))
                    .andExpect(jsonPath("$.message").value("Email já cadastrado"))
                    .andExpect(jsonPath("$.path").value("/users"))
                    .andExpect(jsonPath("$.errors").doesNotExist());
        }
        @Test
        @DisplayName("should return 409 when the phone is already registered")
        void shouldReturn409WhenPhoneAlreadyRegistered() throws Exception{
            when(userService.create(any())).thenThrow(new ConflictException("Telefone já cadastrado"));

            mockMvc.perform(post("/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createRequestJson(UserFixture.EMAIL, UserFixture.PHONE)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.error").value("Conflict"))
                    .andExpectAll(jsonPath("$.message").value("Telefone já cadastrado"))
                    .andExpect(jsonPath("$.path").value("/users"))
                    .andExpect(jsonPath("$.errors").doesNotExist());

        }
    }

    @Nested
    @DisplayName("GET /users/id")
    class FindById{

        @Test
        @DisplayName("should return 200 with the user")
        void shouldReturn200() throws Exception {
            when(userService.findById(ID)).thenReturn(UserFixture.userResponse());

            mockMvc.perform(get("/users/{id}", ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(ID.toString()))
                    .andExpect(jsonPath("$.email").value(UserFixture.EMAIL));
        }
        @Test
        @DisplayName("should return 404 when the user does not exist")
        void shouldReturn404WhenNotFound() throws Exception {
            when(userService.findById(ID)).thenThrow(new ResourceNotFoundException("Usuário não encontrado"));

            mockMvc.perform(get("/users/{id}", ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.message").value("Usuário não encontrado"))
                    .andExpect(jsonPath("$.path").value("/users/" + ID));
        }
        @Test
        @DisplayName("should return 500 without leaking details on unexpected errors")
        void shouldReturn500OnUnexpectedError() throws Exception {
            when(userService.findById(ID)).thenThrow(new RuntimeException("boom"));

            mockMvc.perform(get("/users/{id}", ID))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.message").value("Erro interno inesperado"));
        }
    }
}
