package com.example.blog_public.exception;

public class RefreshTokenException extends RuntimeException
{
    private RefreshTokenException(String message)
    {
        super(message);
    }

    public static RefreshTokenException notFound()
    {
        return new RefreshTokenException("Refresh token not found");
    }

    public static RefreshTokenException expired()
    {
        return new RefreshTokenException("Refresh token expired");
    }

    public static RefreshTokenException reuseDetected()
    {
        return new RefreshTokenException("Token reuse detected! The entire session has been revoked.");
    }
}
