package com.example.blog_public.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

import com.example.blog_public.entity.PostVisibility;

public record PostRequest(
        @NotBlank @Size(max = 128) String title,
        @NotBlank @Size(max = 2048) String content,
        @NotNull PostVisibility visibility
) {}