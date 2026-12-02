package com.example.blog_public.service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.blog_public.entity.RefreshToken;
import com.example.blog_public.entity.User;
import com.example.blog_public.exception.RefreshTokenException;
import com.example.blog_public.repository.RefreshTokenRepository;

@Service 
public class RefreshTokenService 
{
    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${jwt.refresh-expiration}")
    private long refreshExpiration;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository)
    {
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Transactional 
    public String createRefreshToken(User user)
    {
        String rawToken = UUID.randomUUID().toString();
        String tokenHash = hashToken(rawToken);
        String familyId = UUID.randomUUID().toString();

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setTokenHash(tokenHash);
        refreshToken.setFamilyId(familyId);
        refreshToken.setUser(user);
        refreshToken.setExpiryDate(Instant.now().plusMillis(refreshExpiration));
        refreshTokenRepository.save(refreshToken);

        return rawToken;
    }

    @Transactional(noRollbackFor = RefreshTokenException.class)
    public TokenPair rotateRefreshToken(String rawToken)
    {
        String tokenHash = hashToken(rawToken);
        RefreshToken oldToken = refreshTokenRepository.findByTokenHashForUpdate(tokenHash).orElseThrow(RefreshTokenException::notFound);

        if(oldToken.isRevoked())
        {
            revokeAllFamilyTokens(oldToken.getFamilyId());
            throw RefreshTokenException.reuseDetected();
        }
        if(oldToken.getExpiryDate().isBefore(Instant.now()))
        {
            throw RefreshTokenException.expired();
        }

        oldToken.setRevoked(true);
        oldToken.setRevokedAt(Instant.now());

        String newRawToken = UUID.randomUUID().toString();
        String newTokenHash = hashToken(newRawToken);

        oldToken.setReplacedByTokenHash(newTokenHash);
        refreshTokenRepository.save(oldToken);

        RefreshToken newToken = new RefreshToken();
        newToken.setTokenHash(newTokenHash);
        newToken.setExpiryDate(Instant.now().plusMillis(refreshExpiration));
        newToken.setFamilyId(oldToken.getFamilyId());
        newToken.setUser(oldToken.getUser());
        refreshTokenRepository.save(newToken);

        return new TokenPair(oldToken.getUser(), newRawToken);
    }

    @Transactional 
    public void revokeToken(String rawToken)
    {
        String tokenHash = hashToken(rawToken);
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> 
            {
                revokeAllFamilyTokens(token.getFamilyId());
            });
    }

    private void revokeAllFamilyTokens(String familyId)
    {
        List<RefreshToken> activeTokens = refreshTokenRepository.findByFamilyIdAndRevokedFalse(familyId);
        activeTokens.forEach(token -> {
            token.setRevoked(true);
            token.setRevokedAt(Instant.now());
        });

        refreshTokenRepository.saveAll(activeTokens);
    }

    private String hashToken(String token)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        }
        catch(NoSuchAlgorithmException e)
        {
            throw new RuntimeException("Error hashing token", e);
        }
    }

    public record TokenPair(User user, String refreshToken) {}
}
