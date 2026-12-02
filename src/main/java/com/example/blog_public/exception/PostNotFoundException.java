package com.example.blog_public.exception;

public class PostNotFoundException extends RuntimeException
{
    public PostNotFoundException(Long id)
    {
        super("Post not found: " + id);
    }
}
