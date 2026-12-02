package br.com.assinahub.services.impl;

import br.com.assinahub.dtos.user.UserRequestDTO;
import br.com.assinahub.dtos.user.UserResponseDTO;
import br.com.assinahub.dtos.user.UserUpdateDTO;
import br.com.assinahub.entities.User;
import br.com.assinahub.exceptions.ConflictException;
import br.com.assinahub.exceptions.ResourceNotFoundException;
import br.com.assinahub.mappers.UserMapper;
import br.com.assinahub.repositories.UserRepository;
import fixtures.UserFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserServiceImpl")
public class UserServiceImplTest {

    private static final String HASHED_PASSWORD = "hash-bcrypt";


    @Mock
    private UserRepository userRepository;
    @Mock
    private UserMapper userMapper;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserServiceImpl userService;

    @Nested
    @DisplayName("create")
    class Create {

        @Captor
        private ArgumentCaptor<User> userCaptor;

        @ParameterizedTest(name = "e-mail [{0}] should be saved as [{1}]")
        @CsvSource(delimiter = '|', value = {
                "'  ALEX@Email.com ' | alex@email.com",
                "ALEX@EMAIL.COM      | alex@email.com",
                "'alex@email.com  '  | alex@email.com"
        })
        @DisplayName("should normalize email (trim + lowercase) before checking and saving")
        void shouldNormalizeEmailBeforeCheckingAndSaving(String rawEmail, String expectedEmail) {
            UserRequestDTO request = UserFixture.userRequest(rawEmail, UserFixture.PHONE);
            User user = UserFixture.userEntity(rawEmail, UserFixture.PHONE);

            when(userMapper.toEntity(request)).thenReturn(user);
            when(passwordEncoder.encode(any())).thenReturn(HASHED_PASSWORD);
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            userService.create(request);

            verify(userRepository).existsByEmail(expectedEmail);
            verify(userRepository).save(userCaptor.capture());
            assertThat(userCaptor.getValue().getEmail()).isEqualTo(expectedEmail);
        }

        @ParameterizedTest(name = "phone [{0}] should be saved as [{1}]")
        @CsvSource(delimiter = '|', value = {
                "'  9999999999 '   | 9999999999",
                "'11 99999 9999'   | 11999999999",
                "'  11 99999 9999 ' | 11999999999"
        })
        @DisplayName("should remove all whitespace from phone before checking and saving")
        void shouldRemoveWhitespaceFromPhoneBeforeCheckingAndSaving(String rawPhone, String expectedPhone) {
            UserRequestDTO request = UserFixture.userRequest(UserFixture.EMAIL, rawPhone);
            User user = UserFixture.userEntity(UserFixture.EMAIL, rawPhone);

            when(userMapper.toEntity(request)).thenReturn(user);
            when(passwordEncoder.encode(any())).thenReturn(HASHED_PASSWORD);
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            userService.create(request);

            verify(userRepository).existsByPhone(expectedPhone);
            verify(userRepository).save(userCaptor.capture());
            assertThat(userCaptor.getValue().getPhone()).isEqualTo(expectedPhone);
        }

        @Test
        @DisplayName("Should create a user and encoding the password")
        void shouldCreateUserSuccessfully() {
            UserRequestDTO request = UserFixture.userRequest();
            User user = UserFixture.userEntity();
            UserResponseDTO response = UserFixture.userResponse();

            when(userRepository.existsByEmail(request.email())).thenReturn(false);
            when(userRepository.existsByPhone(request.phone())).thenReturn(false);
            when(userMapper.toEntity(request)).thenReturn(user);
            when(passwordEncoder.encode(request.password())).thenReturn(HASHED_PASSWORD);
            when(userRepository.save(any(User.class))).thenReturn(user);
            when(userMapper.toResponseDTO(user)).thenReturn(response);

            UserResponseDTO result = userService.create(request);

            verify(userRepository).save(userCaptor.capture());
            User userPersisted = userCaptor.getValue();

            assertThat(userPersisted.getEmail()).isEqualTo("alex@gmail.com");
            assertThat(userPersisted.getPhone()).isEqualTo("9999999999");
            assertThat(userPersisted.getPassword())
                    .isEqualTo(HASHED_PASSWORD)
                    .isNotEqualTo("123@321a");
            assertThat(result).isEqualTo(response);
        }

        @Test
        @DisplayName("should throw ConflictException when the email already exists")
        void shouldThrowWhenEmailAlreadyExists() {
            UserRequestDTO request = UserFixture.userRequest("  ALEX@Gmail.com ", UserFixture.PHONE);

            when(userRepository.existsByEmail("alex@gmail.com")).thenReturn(true);

            assertThatThrownBy(() -> userService.create(request))
                    .isInstanceOf(ConflictException.class)
                    .hasMessage("Email já cadastrado");

            verify(userRepository, never()).existsByPhone(anyString());
            verify(userRepository, never()).save(any());
            verifyNoInteractions(userMapper, passwordEncoder);
        }

        @Test
        @DisplayName("Should throw ConflictException when the phone already exists")
        void shouldThrowWhenPhoneAlreadyExists() {
            UserRequestDTO request = UserFixture.userRequest(UserFixture.EMAIL, " 11 99999 9999 ");

            when(userRepository.existsByEmail(UserFixture.EMAIL)).thenReturn(false);
            when(userRepository.existsByPhone("11999999999")).thenReturn(true);

            assertThatThrownBy(() -> userService.create(request))
                    .isInstanceOf(ConflictException.class)
                    .hasMessage("Telefone já cadastrado");

            verify(userRepository, never()).save(any());
            verifyNoInteractions(userMapper, passwordEncoder);
        }
    }

    @Nested
    @DisplayName("findById")
    class FindById {

        private final static UUID ID = java.util.UUID.randomUUID();

        @Test
        @DisplayName("should return the user when it exists")
        void shouldReturnUserWhenFound() {
            User user = UserFixture.userEntity();
            UserResponseDTO response = UserFixture.userResponse();

            when(userRepository.findById(ID)).thenReturn(Optional.of(user));
            when(userMapper.toResponseDTO(user)).thenReturn(response);

            assertThat(userService.findById(ID)).isSameAs(response);
        }

        @Test
        @DisplayName("Throw a ResourceNotFoundException when the user is not found")
        void shouldThrowWhenNotFound() {
            when(userRepository.findById(ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userService.findById(ID))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("update")
    class Update {

        private static final UUID ID = UUID.randomUUID();
        private static final String CURRENT_EMAIL = "alex@email.com";
        private static final String CURRENT_PHONE = "11999999999";
        private static final String NEW_EMAIL = "novo@email.com";
        private static final String NEW_PHONE = "11888888888";

        @Captor
        private ArgumentCaptor<User> userCaptor;

        @Test
        @DisplayName("should update user when email and phone changed and are available")
        void shouldUpdateUserSuccessfully() {
            UserUpdateDTO request = UserFixture.updateDTO(NEW_EMAIL, NEW_PHONE);
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);
            UserResponseDTO response = UserFixture.userResponse();

            when(userRepository.findById(ID)).thenReturn(Optional.of(user));
            when(userRepository.existsByEmail(NEW_EMAIL)).thenReturn(false);
            when(userRepository.existsByPhone(NEW_PHONE)).thenReturn(false);
            when(userRepository.save(user)).thenReturn(user);
            when(userMapper.toResponseDTO(user)).thenReturn(response);

            UserResponseDTO result = userService.update(ID, request);

            assertThat(result).isSameAs(response);
            assertThat(user.getEmail()).isEqualTo(NEW_EMAIL);
            assertThat(user.getPhone()).isEqualTo(NEW_PHONE);

            InOrder inOrder = inOrder(userRepository, userMapper);
            inOrder.verify(userRepository).findById(ID);
            inOrder.verify(userRepository).existsByEmail(NEW_EMAIL);
            inOrder.verify(userRepository).existsByPhone(NEW_PHONE);
            inOrder.verify(userMapper).updateEntity(request, user);
            inOrder.verify(userRepository).save(user);
            inOrder.verify(userMapper).toResponseDTO(user);

            verifyNoMoreInteractions(userRepository, userMapper);
            verifyNoInteractions(passwordEncoder);
        }

        @ParameterizedTest(name = "e-mail [{0}] should be saved as [{1}]")
        @CsvSource(delimiter = '|', value = {
                "'  NOVO@Email.com ' | novo@email.com",
                "NOVO@EMAIL.COM      | novo@email.com",
                "'novo@email.com  '  | novo@email.com"
        })
        @DisplayName("should normalize email (trim + lowercase) before checking and saving")
        void shouldNormalizeEmailBeforeCheckingAndSaving(String rawEmail, String expectedEmail) {
            UserUpdateDTO request = UserFixture.updateDTO(rawEmail, CURRENT_PHONE);
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);

            when(userRepository.findById(ID)).thenReturn(Optional.of(user));
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            userService.update(ID, request);

            verify(userRepository).existsByEmail(expectedEmail);
            verify(userRepository).save(userCaptor.capture());
            assertThat(userCaptor.getValue().getEmail()).isEqualTo(expectedEmail);
        }

        @ParameterizedTest(name = "phone [{0}] should be saved as [{1}]")
        @CsvSource(delimiter = '|', value = {
                "'  11 88888 8888 ' | 11888888888",
                "'11 88888 8888'    | 11888888888",
                "'118888 88888'     | 11888888888"
        })
        @DisplayName("should remove all whitespace from phone before checking and saving")
        void shouldRemoveWhitespaceFromPhoneBeforeCheckingAndSaving(String rawPhone, String expectedPhone) {
            UserUpdateDTO request = UserFixture.updateDTO(CURRENT_EMAIL, rawPhone);
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);

            when(userRepository.findById(ID)).thenReturn(Optional.of(user));
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            userService.update(ID, request);

            verify(userRepository).existsByPhone(expectedPhone);
            verify(userRepository).save(userCaptor.capture());
            assertThat(userCaptor.getValue().getPhone()).isEqualTo(expectedPhone);
        }

        @ParameterizedTest(name = "e-mail [{0}] equals the current one after normalization")
        @ValueSource(strings = {"alex@email.com", "  ALEX@Email.com ", "ALEX@EMAIL.COM"})
        @DisplayName("should not check email uniqueness when the email did not change")
        void shouldNotCheckEmailWhenUnchanged(String rawEmail) {
            UserUpdateDTO request = UserFixture.updateDTO(rawEmail, NEW_PHONE);
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);

            when(userRepository.findById(ID)).thenReturn(Optional.of(user));
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            userService.update(ID, request);

            verify(userRepository, never()).existsByEmail(anyString());
            verify(userRepository).existsByPhone(NEW_PHONE);
            verify(userRepository).save(user);
        }

        @ParameterizedTest(name = "phone [{0}] equals the current one after normalization")
        @ValueSource(strings = {"11999999999", "  11 99999 9999 ", "11 999 99 9999"})
        @DisplayName("should not check phone uniqueness when the phone did not change")
        void shouldNotCheckPhoneWhenUnchanged(String rawPhone) {
            UserUpdateDTO request = UserFixture.updateDTO(NEW_EMAIL, rawPhone);
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);

            when(userRepository.findById(ID)).thenReturn(Optional.of(user));
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            userService.update(ID, request);

            verify(userRepository, never()).existsByPhone(anyString());
            verify(userRepository).existsByEmail(NEW_EMAIL);
            verify(userRepository).save(user);
        }

        @Test
        @DisplayName("should allow updating only the name, without touching uniqueness checks")
        void shouldUpdateOnlyNameWhenEmailAndPhoneUnchanged() {
            UserUpdateDTO request = UserFixture.updateDTO(CURRENT_EMAIL, CURRENT_PHONE);
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);
            UserResponseDTO response = UserFixture.userResponse();

            when(userRepository.findById(ID)).thenReturn(Optional.of(user));
            when(userRepository.save(user)).thenReturn(user);
            when(userMapper.toResponseDTO(user)).thenReturn(response);

            UserResponseDTO result = userService.update(ID, request);

            assertThat(result).isSameAs(response);
            verify(userRepository, never()).existsByEmail(anyString());
            verify(userRepository, never()).existsByPhone(anyString());
            verify(userMapper).updateEntity(request, user);
        }

        @Test
        @DisplayName("should throw ConflictException when the new email belongs to another user")
        void shouldThrowWhenEmailBelongsToAnotherUser() {
            UserUpdateDTO request = UserFixture.updateDTO("  MARIA@Email.com ", NEW_PHONE);
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);

            when(userRepository.findById(ID)).thenReturn(Optional.of(user));
            when(userRepository.existsByEmail("maria@email.com")).thenReturn(true);

            assertThatThrownBy(() -> userService.update(ID, request))
                    .isInstanceOf(ConflictException.class)
                    .hasMessage("Email já cadastrado");

            verify(userRepository, never()).existsByPhone(anyString());
            verify(userRepository, never()).save(any());
            verifyNoInteractions(userMapper, passwordEncoder);
        }

        @Test
        @DisplayName("should throw ConflictException when the new phone belongs to another user")
        void shouldThrowWhenPhoneBelongsToAnotherUser() {
            UserUpdateDTO request = UserFixture.updateDTO(NEW_EMAIL, " 11 77777 7777 ");
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);

            when(userRepository.findById(ID)).thenReturn(Optional.of(user));
            when(userRepository.existsByEmail(NEW_EMAIL)).thenReturn(false);
            when(userRepository.existsByPhone("11777777777")).thenReturn(true);

            assertThatThrownBy(() -> userService.update(ID, request))
                    .isInstanceOf(ConflictException.class)
                    .hasMessage("Telefone já cadastrado");

            verify(userRepository, never()).save(any());
            verifyNoInteractions(userMapper, passwordEncoder);
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException before checking uniqueness when the user does not exist")
        void shouldThrowWhenUserNotFound() {
            UserUpdateDTO request = UserFixture.updateDTO(NEW_EMAIL, NEW_PHONE);

            when(userRepository.findById(ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userService.update(ID, request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessage("Usuário não encontrado");

            verify(userRepository, never()).existsByEmail(anyString());
            verify(userRepository, never()).existsByPhone(anyString());
            verify(userRepository, never()).save(any());
            verifyNoInteractions(userMapper, passwordEncoder);
        }

        @Test
        @DisplayName("should keep email and phone when they are null in the request")
        void shouldKeepEmailAndPhoneWhenNull() {
            UserUpdateDTO request = UserFixture.updateDTO(null, null);
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);

            when(userRepository.findById(ID)).thenReturn(Optional.of(user));
            when(userRepository.save(user)).thenReturn(user);

            userService.update(ID, request);

            assertThat(user.getEmail()).isEqualTo(CURRENT_EMAIL);
            assertThat(user.getPhone()).isEqualTo(CURRENT_PHONE);
            verify(userRepository, never()).existsByEmail(anyString());
            verify(userRepository, never()).existsByPhone(anyString());
            verify(userMapper).updateEntity(request, user);
        }
        @Test
        @DisplayName("should update only the phone when email is null")
        void shouldUpdatePhoneAndKeepEmailWhenEmailIsNull() {
            UserUpdateDTO request = UserFixture.updateDTO(null, NEW_PHONE);
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);
            UserResponseDTO response = UserFixture.userResponse();

            when(userRepository.findById(ID)).thenReturn(Optional.of(user));
            when(userRepository.existsByPhone(NEW_PHONE)).thenReturn(false);
            when(userRepository.save(user)).thenReturn(user);
            when(userMapper.toResponseDTO(user)).thenReturn(response);

            UserResponseDTO result = userService.update(ID, request);

            assertThat(result).isSameAs(response);
            assertThat(user.getEmail()).isEqualTo(CURRENT_EMAIL);
            assertThat(user.getPhone()).isEqualTo(NEW_PHONE);

            verify(userRepository, never()).existsByEmail(anyString());
            verify(userRepository).existsByPhone(NEW_PHONE);
            verify(userMapper).updateEntity(request, user);
        }
        @Test
        @DisplayName("should update only the email when phone is null")
        void shouldUpdateEmailAndKeepPhoneWhenPhoneIsNull() {
            UserUpdateDTO request = UserFixture.updateDTO(NEW_EMAIL, null);
            User user = UserFixture.userEntity(CURRENT_EMAIL, CURRENT_PHONE);
            UserResponseDTO response = UserFixture.userResponse();

            when(userRepository.findById(ID)).thenReturn(Optional.of(user));
            when(userRepository.existsByEmail(NEW_EMAIL)).thenReturn(false);
            when(userRepository.save(user)).thenReturn(user);
            when(userMapper.toResponseDTO(user)).thenReturn(response);

            UserResponseDTO result = userService.update(ID, request);

            assertThat(result).isSameAs(response);
            assertThat(user.getEmail()).isEqualTo(NEW_EMAIL);
            assertThat(user.getPhone()).isEqualTo(CURRENT_PHONE);

            verify(userRepository).existsByEmail(NEW_EMAIL);
            verify(userRepository, never()).existsByPhone(anyString());
            verify(userMapper).updateEntity(request, user);
        }
    }

    @Nested
    @DisplayName("delete")
    class Delete {

        private static final UUID ID = UUID.randomUUID();

        @Test
        @DisplayName("should delete the user when it exists")
        void shouldDeleteUserSuccessfully() {
            User user = UserFixture.userEntity();

            when(userRepository.findById(ID)).thenReturn(Optional.of(user));

            userService.delete(ID);

            InOrder inOrder = inOrder(userRepository);
            inOrder.verify(userRepository).findById(ID);
            inOrder.verify(userRepository).delete(user);

            verifyNoMoreInteractions(userRepository);
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException and not delete when the user does not exist")
        void shouldThrowWhenUserNotFound() {
            when(userRepository.findById(ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userService.delete(ID))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessage("Usuário não encontrado");

            verify(userRepository, never()).delete(any());
            verifyNoMoreInteractions(userRepository);
        }
    }
}
