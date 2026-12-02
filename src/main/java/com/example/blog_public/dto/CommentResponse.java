package com.example.blog_public.dto;

import java.time.LocalDateTime;

import com.example.blog_public.entity.Comment;

public record CommentResponse (
    Long id,
    String text,
    LocalDateTime createdAt,
    Long postId,
    Long authorId
)
{
    public static CommentResponse from(Comment comment)
    {
        return new CommentResponse(
            comment.getId(), 
            comment.getText(), 
            comment.getCreatedAt(), 
            comment.getPost().getId(), 
            comment.getAuthor().getId()
        );
    }
}
