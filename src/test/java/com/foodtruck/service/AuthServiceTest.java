package com.foodtruck.service;

import com.foodtruck.entity.Role;
import com.foodtruck.entity.User;
import com.foodtruck.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordHasher passwordHasher;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordHasher);
    }

    private static User user(String username, String role) {
        User user = new User();
        user.setId(1L);
        user.setUsername(username);
        user.setPasswordHash("stored-hash");
        user.setRole(Role.valueOf(role));
        return user;
    }

    @Test
    void validCredentialsReturnTheUser() {
        User chef = user("chef", "KITCHEN");
        when(userRepository.findByUsername("chef")).thenReturn(chef);
        when(passwordHasher.matches("kitchen123", "stored-hash")).thenReturn(true);

        assertSame(chef, authService.authenticate("  chef  ", "kitchen123"));
    }

    @Test
    void wrongPasswordReturnsNull() {
        User chef = user("chef", "KITCHEN");
        when(userRepository.findByUsername("chef")).thenReturn(chef);
        when(passwordHasher.matches("wrong", "stored-hash")).thenReturn(false);

        assertNull(authService.authenticate("chef", "wrong"));
    }

    @Test
    void unknownUserReturnsNull() {
        when(userRepository.findByUsername("nobody")).thenReturn(null);

        assertNull(authService.authenticate("nobody", "whatever"));
    }

    @Test
    void blankUsernameOrPasswordReturnsNullWithoutLookup() {
        assertNull(authService.authenticate(null, "pw"));
        assertNull(authService.authenticate("   ", "pw"));
        assertNull(authService.authenticate("chef", null));
        assertNull(authService.authenticate("chef", ""));

        verifyNoInteractions(userRepository, passwordHasher);
    }
}
