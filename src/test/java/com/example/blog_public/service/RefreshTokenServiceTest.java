package com.example.blog_public.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.blog_public.entity.RefreshToken;
import com.example.blog_public.entity.User;
import com.example.blog_public.exception.RefreshTokenException;
import com.example.blog_public.repository.RefreshTokenRepository;

@ExtendWith(MockitoExtension.class) 
public class RefreshTokenServiceTest 
{
    @Mock 
    private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks 
    private RefreshTokenService refreshTokenService;

    @Test 
    void rotate_withRevokedToken_revokesFamilyAndThrows()
    {
        RefreshToken revokedToken = new RefreshToken();
        revokedToken.setFamilyId("family-1");
        revokedToken.setRevoked(true);

        when(refreshTokenRepository.findByTokenHashForUpdate(anyString()))
        .thenReturn(Optional.of(revokedToken));

        when(refreshTokenRepository.findByFamilyIdAndRevokedFalse("family-1"))
        .thenReturn(List.of());

        RefreshTokenException ex = assertThrows(RefreshTokenException.class, () -> refreshTokenService.rotateRefreshToken("any-raw-token"));

        assertTrue(ex.getMessage().contains("reuse"), "Сообщение должно говорить о reuse detection, было: " + ex.getMessage());

        verify(refreshTokenRepository).findByFamilyIdAndRevokedFalse("family-1");
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test 
    void createRefreshToken_returnsNonEmptyTokenAndSavesIt()
    {
        User user = new User();
        user.setUsername("Charlie");

        String rawToken = refreshTokenService.createRefreshToken(user);

        assertNotNull(rawToken);
        assertFalse(rawToken.isBlank());
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test 
    void createRefreshToken_savesTokenWithCorrectFields()
    {
        User user = new User();
        user.setUsername("Charlie");

        String rawToken = refreshTokenService.createRefreshToken(user);

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken saved = captor.getValue();

        assertNotNull(saved.getFamilyId());
        assertFalse(saved.getFamilyId().isBlank());
        assertSame(user, saved.getUser());
        assertNotEquals(rawToken, saved.getTokenHash());
        assertFalse(saved.isRevoked());
    }

    @Test 
    void createRefreshToken_twoCallsProducedDifferentTokens()
    {
        User user = new User();
        user.setUsername("Charlie");

        String token1 = refreshTokenService.createRefreshToken(user);
        String token2 = refreshTokenService.createRefreshToken(user);

        assertNotEquals(token1, token2);
    }

    @Test
    void rotate_withExpiredToken_throws()
    {
        RefreshToken expiredToken = new RefreshToken();
        expiredToken.setFamilyId("family-1");
        expiredToken.setRevoked(false);
        expiredToken.setExpiryDate(Instant.now().minusSeconds(60));

        when(
            refreshTokenRepository.findByTokenHashForUpdate(anyString()))
            .thenReturn(Optional.of(expiredToken)
        );

        RefreshTokenException ex = assertThrows(
            RefreshTokenException.class, () -> refreshTokenService.rotateRefreshToken("any-row-token")
        );

        assertTrue(ex.getMessage().contains("expired"), "Ожидалось сообщение с expired, было: " + ex.getMessage());

        verify(refreshTokenRepository, never()).findByFamilyIdAndRevokedFalse(anyString());
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test 
    void rotate_success_callsSaveTwiceAndReturnsUser()
    {
        User user = new User();
        RefreshToken token = new RefreshToken();
        token.setFamilyId("family-1");
        token.setRevoked(false);
        token.setUser(user);
        token.setExpiryDate(Instant.now().plusSeconds(60));

        when(refreshTokenRepository.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(token));
        RefreshTokenService.TokenPair tokenPair = refreshTokenService.rotateRefreshToken("any-raw-token");

        verify(refreshTokenRepository, never()).findByFamilyIdAndRevokedFalse(anyString());

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);

        verify(refreshTokenRepository, times(2)).save(captor.capture());
        List<RefreshToken> saved = captor.getAllValues();
        RefreshToken oldSaved = saved.get(0);
        RefreshToken newSaved = saved.get(1);

        assertTrue(oldSaved.isRevoked());
        assertFalse(newSaved.isRevoked());
        assertNotNull(oldSaved.getReplacedByTokenHash());
        assertEquals("family-1", newSaved.getFamilyId());
        assertSame(user, newSaved.getUser());
        assertSame(user, tokenPair.user());
        assertNotEquals("any-raw-token", tokenPair.refreshToken());
    }

    @Test 
    void revokeToken_revokesWholeFamily()
    {
        RefreshToken requested = new RefreshToken();
        requested.setFamilyId("family-1");

        RefreshToken active1 = new RefreshToken();
        active1.setFamilyId("family-1");
        active1.setRevoked(false);

        RefreshToken active2 = new RefreshToken();
        active2.setFamilyId("family-1");
        active2.setRevoked(false);

        when(refreshTokenRepository.findByTokenHash(anyString()))
        .thenReturn(Optional.of(requested));
        when(refreshTokenRepository.findByFamilyIdAndRevokedFalse("family-1"))
        .thenReturn(List.of(active1, active2));

        refreshTokenService.revokeToken("any-raw-token");

        verify(refreshTokenRepository).findByFamilyIdAndRevokedFalse("family-1");
        verify(refreshTokenRepository).saveAll(anyList());
        
        assertTrue(active1.isRevoked());
        assertTrue(active2.isRevoked());
        assertNotNull(active1.getRevokedAt());
        assertNotNull(active2.getRevokedAt());

        @SuppressWarnings("unchecked") 
        ArgumentCaptor<List<RefreshToken>> captor = ArgumentCaptor.forClass(List.class);
        verify(refreshTokenRepository).saveAll(captor.capture());

        List<RefreshToken> saved = captor.getValue();
        assertEquals(2, saved.size());
        assertTrue(saved.stream().allMatch(RefreshToken::isRevoked));
    }

    @Test 
    void rotate_withUnknownToken_throwsNotFound()
    {
        when(refreshTokenRepository.findByTokenHashForUpdate(anyString())).thenReturn(Optional.empty());

        RefreshTokenException ex = assertThrows(RefreshTokenException.class, 
            () -> refreshTokenService.rotateRefreshToken("unknown-token"));

        assertTrue(ex.getMessage().toLowerCase().contains("not found"), "Ожидалось сообщение про not found, было: " + ex.getMessage());

        verify(refreshTokenRepository, never()).findByFamilyIdAndRevokedFalse(anyString());
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }
}
