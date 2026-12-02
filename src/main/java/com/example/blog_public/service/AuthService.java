package com.example.blog_public.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.blog_public.dto.AuthResponse;
import com.example.blog_public.dto.LoginRequest;
import com.example.blog_public.dto.RefreshTokenRequest;
import com.example.blog_public.dto.RegisterRequest;
import com.example.blog_public.entity.Role;
import com.example.blog_public.entity.User;
import com.example.blog_public.exception.InvalidCredentialsException;
import com.example.blog_public.exception.RefreshTokenException;
import com.example.blog_public.exception.UsernameAlreadyTakenException;
import com.example.blog_public.repository.UserRepository;
import com.example.blog_public.security.JwtService;

@Service 
public class AuthService 
{
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private static final String DUMMY_PASSWORD_HASH = "$2b$10$q99x6rUaFNzXT.TOC4SBCe6tl6m6CEgwuVfoPNr8ljO/5K9GG4InC";

    public AuthService(UserRepository userRepository, JwtService jwtService, PasswordEncoder passwordEncoder, RefreshTokenService refreshTokenService)
    {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request)
    {
        if(userRepository.findByUsername(request.username()).isPresent())
        {
            throw new UsernameAlreadyTakenException(request.username());
        }
        User user = new User();
        user.setUsername(request.username());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);
        try
        {
            userRepository.saveAndFlush(user);
        }
        catch(DataIntegrityViolationException e)
        {
            throw new UsernameAlreadyTakenException(request.username());
        }

        return generateTokens(user);
    }

    public AuthResponse login(LoginRequest request)
    {
        User user = userRepository.findByUsername(request.username()).orElse(null);
        if (user == null)
        {
            passwordEncoder.matches(request.password(), DUMMY_PASSWORD_HASH);
            throw new InvalidCredentialsException();
        }
        if(!passwordEncoder.matches(request.password(), user.getPassword()))
        {
            throw new InvalidCredentialsException();
        }
        return generateTokens(user);
    }

    @Transactional(noRollbackFor = RefreshTokenException.class)
    public AuthResponse refreshToken(RefreshTokenRequest request)
    {
        RefreshTokenService.TokenPair tokenPair = refreshTokenService.rotateRefreshToken(request.refreshToken());
        String accessToken = jwtService.generateToken(tokenPair.user().getUsername(), tokenPair.user().getRole().name());

        return new AuthResponse(accessToken, tokenPair.refreshToken());
    }

    @Transactional 
    public void logout(RefreshTokenRequest request)
    {
        refreshTokenService.revokeToken(request.refreshToken());
    }

    private AuthResponse generateTokens(User user)
    {
        String accessToken = jwtService.generateToken(user.getUsername(), user.getRole().name());
        String refreshToken = refreshTokenService.createRefreshToken(user);
        return new AuthResponse(accessToken, refreshToken);
    }
}
