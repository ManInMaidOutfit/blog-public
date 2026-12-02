package com.example.blog_public.dto;

import com.example.blog_public.entity.PostVisibility;
import com.example.blog_public.entity.Post;
import java.time.LocalDateTime;

public record PostResponse(
        Long id,
        String title,
        String content,
        PostVisibility visibility,
        Long authorId,
        LocalDateTime createdAt
) {
    public static PostResponse from(Post post) {
        return new PostResponse(
                post.getId(),
                post.getTitle(),
                post.getContent(),
                post.getVisibility(),
                post.getAuthor().getId(),
                post.getCreatedAt()
        );
    }
}