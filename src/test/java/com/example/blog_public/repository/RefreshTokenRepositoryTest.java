package com.example.blog_public.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import com.example.blog_public.entity.RefreshToken;
import com.example.blog_public.entity.Role;
import com.example.blog_public.entity.User;

@DataJpaTest 
public class RefreshTokenRepositoryTest 
{
    @Autowired 
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired 
    private TestEntityManager entityManager;

    @Test 
    void findByTokenHash_shouldReturnToken()
    {
        User user = new User();
        user.setRole(Role.USER);
        user.setUsername("Charlie");
        user.setPassword("hashed");

        RefreshToken token = new RefreshToken();
        token.setTokenHash("hash-123");
        token.setUser(user);
        token.setFamilyId("family-1");
        token.setExpiryDate(Instant.now().plusSeconds(3600));
        token.setRevoked(false);

        entityManager.persist(user);
        entityManager.persist(token);
        entityManager.flush();
        entityManager.clear();

        Optional<RefreshToken> result = refreshTokenRepository.findByTokenHash("hash-123");

        assertTrue(result.isPresent());
        assertEquals("hash-123", result.get().getTokenHash());
        assertEquals("family-1", result.get().getFamilyId());
        assertEquals("Charlie", result.get().getUser().getUsername());
        assertFalse(result.get().isRevoked());
    }

    @Test 
    void findByTokenHash_whenNotExists_returnsEmpty()
    {
        Optional<RefreshToken> result = refreshTokenRepository.findByTokenHash("unknown-hash");

        assertTrue(result.isEmpty());
    }

    @Test 
    void findByUserAndRevokedFalse_returnsOnlyActiveTokensForUser()
    {
        User user = new User();
        user.setRole(Role.USER);
        user.setUsername("Charlie");
        user.setPassword("hashed");

        RefreshToken activeToken = new RefreshToken();
        activeToken.setTokenHash("active-hash");
        activeToken.setUser(user);
        activeToken.setFamilyId("family-1");
        activeToken.setExpiryDate(Instant.now().plusSeconds(3600));
        activeToken.setRevoked(false);

        RefreshToken revokedToken = new RefreshToken();
        revokedToken.setTokenHash("revoked-hash");
        revokedToken.setUser(user);
        revokedToken.setFamilyId("family-2");
        revokedToken.setExpiryDate(Instant.now().plusSeconds(3600));
        revokedToken.setRevoked(true);

        entityManager.persist(user);
        entityManager.persist(activeToken);
        entityManager.persist(revokedToken);
        entityManager.flush();
        entityManager.clear();

        List<RefreshToken> result = refreshTokenRepository.findByUserAndRevokedFalse(user);

        assertEquals(1, result.size());
        assertEquals("active-hash", result.get(0).getTokenHash());
        assertFalse(result.get(0).isRevoked());
    }

    @Test 
    void findByFamilyIdAndRevokedFalse_returnsOnlyActiveTokensInFamily()
    {
        User user = new User();
        user.setUsername("Charlie");
        user.setPassword("hashed");
        user.setRole(Role.USER);

        RefreshToken activeToken = new RefreshToken();
        activeToken.setTokenHash("active-hash");
        activeToken.setUser(user);
        activeToken.setFamilyId("family-1");
        activeToken.setExpiryDate(Instant.now().plusSeconds(3600));
        activeToken.setRevoked(false);

        RefreshToken revokedToken = new RefreshToken();
        revokedToken.setTokenHash("revoked-hash");
        revokedToken.setUser(user);
        revokedToken.setFamilyId("family-1");
        revokedToken.setExpiryDate(Instant.now().plusSeconds(3600));
        revokedToken.setRevoked(true);

        entityManager.persist(user);
        entityManager.persist(activeToken);
        entityManager.persist(revokedToken);
        entityManager.flush();
        entityManager.clear();

        List<RefreshToken> result = refreshTokenRepository.findByFamilyIdAndRevokedFalse("family-1");
        assertEquals(1, result.size());
        assertEquals("active-hash", result.get(0).getTokenHash());
        assertFalse(result.get(0).isRevoked());
    }
}
