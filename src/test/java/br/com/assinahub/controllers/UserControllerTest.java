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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static fixtures.UserFixture.*;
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
        void shouldReturn409WhenPhoneAlreadyRegistered() throws Exception {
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

        @Test
        @DisplayName("should return 400 when password has fewer than 8 characters")
        void shouldReturn400WhenPasswordIsTooShort() throws Exception {
            mockMvc.perform(post("/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createJson(NAME, EMAIL, "1234567", PHONE)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.password").exists());

            verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("should accept a password with exactly 8 characters")
        void shouldAcceptPasswordWithExactly8Characters() throws Exception {
            when(userService.create(any())).thenReturn(UserFixture.userResponse());

            mockMvc.perform(post("/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createJson(NAME, EMAIL, "12345678", PHONE)))
                    .andExpect(status().isCreated());
        }

        @ParameterizedTest(name = "name [{0}] should be rejected")
        @ValueSource(strings = {"", "   "})
        @DisplayName("should return 400 when name is blank")
        void shouldReturn400WhenNameIsBlank(String name) throws Exception {
            mockMvc.perform(post("/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createJson(name, EMAIL, PASSWORD, PHONE)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.name").exists());

            verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("should return 400 when name is longer than 150 characters")
        void shouldReturn400WhenNameIsTooLong() throws Exception {
            mockMvc.perform(post("/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createJson("a".repeat(151), EMAIL, PASSWORD, PHONE)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.name").exists());

            verifyNoInteractions(userService);
        }

        @ParameterizedTest(name = "phone [{0}] should be rejected")
        @ValueSource(strings = {"1199999abcd", "1234567890123456", "(11) 99999-9999"})
        @DisplayName("should return 400 when phone has letters, symbols or more than 15 digits")
        void shouldReturn400WhenPhoneIsMalformed(String phone) throws Exception {
            mockMvc.perform(post("/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createJson(NAME, EMAIL, PASSWORD, phone)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.phone")
                            .value("telefone deve ter de 10 a 15 dígitos (somente números)"));

            verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("should accept a phone with spaces and pass it untouched to the service")
        void shouldAcceptPhoneWithSpaces() throws Exception {
            String phone = "11 99999 9999";
            when(userService.create(UserFixture.userRequest(EMAIL, phone)))
                    .thenReturn(UserFixture.userResponse());

            mockMvc.perform(post("/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createJson(NAME, EMAIL, PASSWORD, phone)))
                    .andExpect(status().isCreated());

            verify(userService).create(UserFixture.userRequest(EMAIL, phone));
        }

    }

    @Nested
    @DisplayName("GET /users/id")
    class FindById {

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

    @Nested
    @DisplayName("PUT /users/update/{id}")
    class Update {

        @Test
        @DisplayName("should return 200 with the updated user")
        void shouldReturn200() throws Exception {
            when(userService.update(ID, UserFixture.updateDTO(NEW_EMAIL, NEW_PHONE)))
                    .thenReturn(UserFixture.userResponse());

            mockMvc.perform(put("/users/update/{id}", ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateRequestJson(NEW_EMAIL, NEW_PHONE)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(ID.toString()));

            verify(userService).update(ID, UserFixture.updateDTO(NEW_EMAIL, NEW_PHONE));
        }

        @Test
        @DisplayName("should accept a partial body (only name) and pass nulls to the service")
        void shouldAcceptPartialBody() throws Exception {
            when(userService.update(ID, UserFixture.updateDTO(null, null)))
                    .thenReturn(UserFixture.userResponse());

            mockMvc.perform(put("/users/update/{id}", ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "name": "%s"
                                    }
                                    """.formatted(UserFixture.NAME)))
                    .andExpect(status().isOk());

            verify(userService).update(ID, UserFixture.updateDTO(null, null));
        }

        @Test
        @DisplayName("should return 400 when email and phone are invalid")
        void shouldReturn400WhenInvalid() throws Exception {
            mockMvc.perform(put("/users/update/{id}", ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateRequestJson("not-an-email", "123")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.email").exists())
                    .andExpect(jsonPath("$.errors.phone").exists());

            verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("should return 409 when email already registered")
        void shouldReturn409WhenEmailAlreadyRegistered() throws Exception {
            when(userService.update(ID, UserFixture.updateDTO(EMAIL, PHONE)))
                    .thenThrow(new ConflictException("Email já cadastrado"));

            mockMvc.perform(put("/users/update/{id}", ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateRequestJson(EMAIL, PHONE)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Email já cadastrado"));
        }

        @Test
        @DisplayName("should return 409 when the service throws ConflictException")
        void shouldReturn409WhenConflict() throws Exception {
            when(userService.update(eq(ID), any()))
                    .thenThrow(new ConflictException("Telefone já cadastrado"));

            mockMvc.perform(put("/users/update/{id}", ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateRequestJson(NEW_EMAIL, NEW_PHONE)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Telefone já cadastrado"));
        }

        @Test
        @DisplayName("should return 404 when the user does not exist")
        void shouldReturn404WhenNotFound() throws Exception {
            when(userService.update(eq(ID), any()))
                    .thenThrow(new ResourceNotFoundException("Usuário não encontrado"));

            mockMvc.perform(put("/users/update/{id}", ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateRequestJson(NEW_EMAIL, NEW_PHONE)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Usuário não encontrado"));
        }

        @Test
        @DisplayName("should return 400 when name or email are empty strings")
        void shouldReturn400WhenFieldsAreEmptyStrings() throws Exception {
            mockMvc.perform(put("/users/update/{id}", ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "name": "",
                                        "email": ""
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.name").exists())
                    .andExpect(jsonPath("$.errors.email").exists());

            verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("should return 400 when name is longer than 150 characters")
        void shouldReturn400WhenNameIsTooLong() throws Exception {
            mockMvc.perform(put("/users/update/{id}", ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateJson("a".repeat(151), NEW_EMAIL, NEW_PHONE)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.name").exists());

            verifyNoInteractions(userService);
        }

        @ParameterizedTest(name = "phone [{0}] should be rejected")
        @ValueSource(strings = {"1199999abcd", "1234567890123456", "(11) 99999-9999"})
        @DisplayName("should return 400 when phone has letters, symbols or more than 15 digits")
        void shouldReturn400WhenPhoneIsMalformed(String phone) throws Exception {
            mockMvc.perform(put("/users/update/{id}", ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateJson(NAME, NEW_EMAIL, phone)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.phone")
                            .value("telefone deve ter de 10 a 15 dígitos (somente números)"));

            verifyNoInteractions(userService);
        }
    }
    @Nested
    @DisplayName("DELETE /users/delete/{id}")
    class Delete {

        @Test
        @DisplayName("should return 204 with empty body")
        void shouldReturn204() throws Exception {
            mockMvc.perform(delete("/users/delete/{id}", ID))
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));

            verify(userService).delete(ID);
        }

        @Test
        @DisplayName("should return 404 when the user does not exist")
        void shouldReturn404WhenNotFound() throws Exception {
            doThrow(new ResourceNotFoundException("Usuário não encontrado"))
                    .when(userService).delete(ID);

            mockMvc.perform(delete("/users/delete/{id}", ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Usuário não encontrado"));
        }
    }
    private static String createJson(String name, String email, String password, String phone) {
        return """
                {
                    "name": "%s",
                    "email": "%s",
                    "password": "%s",
                    "phone": "%s"
                }
                """.formatted(name, email, password, phone);
    }

    private static String updateJson(String name, String email, String phone) {
        return """
                {
                    "name": "%s",
                    "email": "%s",
                    "phone": "%s"
                }
                """.formatted(name, email, phone);
    }
}

