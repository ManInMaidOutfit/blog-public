package com.example.blog_public.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CommentRequest (
    @NotBlank @Size(max = 1024) String text
)
{}
