package com.foodtruck.service;

import com.foodtruck.entity.User;
import com.foodtruck.repository.UserRepository;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;

/**
 * Authenticates a username/password pair against the stored BCrypt hash.
 * Returns {@code null} for blank input, unknown users, or wrong passwords so
 * callers show the same generic login error in every failure case.
 */
@Stateless
public class AuthService {

    @Inject
    private UserRepository userRepository;

    @Inject
    private PasswordHasher passwordHasher;

    public AuthService() {
    }

    public AuthService(UserRepository userRepository, PasswordHasher passwordHasher) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
    }

    /** Returns the matching user for valid credentials, otherwise null. */
    public User authenticate(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            return null;
        }
        User user = userRepository.findByUsername(username.trim());
        if (user == null) {
            return null;
        }
        if (!passwordHasher.matches(password, user.getPasswordHash())) {
            return null;
        }
        return user;
    }
}
