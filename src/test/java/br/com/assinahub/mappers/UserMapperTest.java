package br.com.assinahub.mappers;


import br.com.assinahub.dtos.user.UserRequestDTO;
import br.com.assinahub.dtos.user.UserResponseDTO;
import br.com.assinahub.dtos.user.UserUpdateDTO;
import br.com.assinahub.entities.User;
import fixtures.UserFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.RecordComponent;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("UserMapper")
class UserMapperTest {

    private static final String CURRENT_EMAIL = "alex@email.com";
    private static final String CURRENT_PHONE = "11999999999";
    
    private final UserMapper mapper = new UserMapperImpl();

    @Nested
    @DisplayName("toResponseDTO")
    class ToResponseDTO {

        @Test
        @DisplayName("should map all fields from the entity")
        void shouldMapAllFields() {
            User user = UserFixture.userEntity();

            UserResponseDTO result = mapper.toResponseDTO(user);

            assertThat(result).isEqualTo(UserFixture.userResponse());
        }

        @Test
        @DisplayName("should map updatedAt when it is present")
        void shouldMapUpdatedAtWhenPresent() {
            LocalDateTime updatedAt = LocalDateTime.of(2026, 2, 1, 12, 0);
            User user = UserFixture.userEntity();
            ReflectionTestUtils.setField(user, "updatedAt", updatedAt);

            UserResponseDTO result = mapper.toResponseDTO(user);

            assertThat(result.updatedAt()).isEqualTo(updatedAt);
        }

        @Test
        @DisplayName("should never expose the password in the response")
        void shouldNotExposePassword() {
            List<String> components = Arrays.stream(UserResponseDTO.class.getRecordComponents())
                    .map(RecordComponent::getName)
                    .toList();

            assertThat(components).doesNotContain("password");
        }

        @Test
        @DisplayName("should return null when the entity is null")
        void shouldReturnNullWhenEntityIsNull() {
            assertThat(mapper.toResponseDTO(null)).isNull();
        }
    }

    @Nested
    @DisplayName("toEntity")
    class ToEntity {

        @Test
        @DisplayName("should copy request values as they come (normalization is the service's job)")
        void shouldCopyRawValues() {
            UserRequestDTO request = UserFixture.userRequest("  ALEX@Email.com ", " 11 99999 9999 ");

            User result = mapper.toEntity(request);

            assertThat(result.getName()).isEqualTo(UserFixture.NAME);
            assertThat(result.getEmail()).isEqualTo("  ALEX@Email.com ");
            assertThat(result.getPassword()).isEqualTo(UserFixture.PASSWORD);
            assertThat(result.getPhone()).isEqualTo(" 11 99999 9999 ");
        }

        @Test
        @DisplayName("should leave generated fields (id and audit dates) empty")
        void shouldNotSetGeneratedFields() {
            User result = mapper.toEntity(UserFixture.userRequest());

            assertThat(result.getId()).isNull();
            assertThat(result.getCreatedAt()).isNull();
            assertThat(result.getUpdatedAt()).isNull();
        }

        @Test
        @DisplayName("should return null when the request is null")
        void shouldReturnNullWhenRequestIsNull() {
            assertThat(mapper.toEntity(null)).isNull();
        }
    }

    @Nested
    @DisplayName("updateEntity")
    class UpdateEntity {

        @Test
        @DisplayName("should update name, email and phone when all are provided")
        void shouldUpdateAllProvidedFields() {
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);
            UserUpdateDTO request = new UserUpdateDTO("Novo Nome", "novo@email.com", "11888888888");

            mapper.updateEntity(request, user);

            assertThat(user.getName()).isEqualTo("Novo Nome");
            assertThat(user.getEmail()).isEqualTo("novo@email.com");
            assertThat(user.getPhone()).isEqualTo("11888888888");
        }

        @Test
        @DisplayName("should update only the name when email and phone are null")
        void shouldUpdateOnlyNameWhenOthersAreNull() {
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);

            mapper.updateEntity(new UserUpdateDTO("Novo Nome", null, null), user);

            assertThat(user.getName()).isEqualTo("Novo Nome");
            assertThat(user.getEmail()).isEqualTo(CURRENT_EMAIL);
            assertThat(user.getPhone()).isEqualTo(CURRENT_PHONE);
        }

        @Test
        @DisplayName("should keep every field when all values in the request are null")
        void shouldKeepEverythingWhenAllNull() {
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);

            mapper.updateEntity(new UserUpdateDTO(null, null, null), user);

            assertThat(user)
                    .usingRecursiveComparison()
                    .isEqualTo(UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE));
        }

        @Test
        @DisplayName("should not touch password, id and audit dates")
        void shouldNotTouchPasswordIdAndAuditDates() {
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);
            UserUpdateDTO request = new UserUpdateDTO("Novo Nome", "novo@email.com", "11888888888");

            mapper.updateEntity(request, user);

            assertThat(user.getPassword()).isEqualTo(UserFixture.PASSWORD);
            assertThat(user.getId()).isEqualTo(UserFixture.USER_ID);
            assertThat(user.getCreatedAt()).isEqualTo(UserFixture.CREATED_AT);
            assertThat(user.getUpdatedAt()).isNull();
        }

        @Test
        @DisplayName("should do nothing when the request is null")
        void shouldDoNothingWhenRequestIsNull() {
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);

            mapper.updateEntity(null, user);

            assertThat(user)
                    .usingRecursiveComparison()
                    .isEqualTo(UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE));
        }
    }
}
