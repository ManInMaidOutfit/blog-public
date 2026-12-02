package com.example.blog_public.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.example.blog_public.dto.CommentRequest;
import com.example.blog_public.dto.CommentResponse;
import com.example.blog_public.entity.Comment;
import com.example.blog_public.service.CommentService;

import jakarta.validation.Valid;

@RestController 
public class CommentController 
{
    private final CommentService commentService;
    public CommentController(CommentService commentService)
    {
        this.commentService = commentService;
    }

    @GetMapping("/posts/{postId}/comments") 
    public List<CommentResponse> findByPost(@PathVariable Long postId)
    {
        return commentService.findByPostId(postId).stream().map(CommentResponse::from).toList();
    }

    @PostMapping("/posts/{postId}/comments")
    public ResponseEntity<CommentResponse> create(@PathVariable Long postId, @Valid @RequestBody CommentRequest request)
    {
        Comment comment = commentService.create(postId, request);
        CommentResponse response = CommentResponse.from(comment);
        return ResponseEntity.created(URI.create("/posts/" + postId + "/comments/" + comment.getId())).body(response);
    } 

    @DeleteMapping("/comments/{id}") 
    public ResponseEntity<Void> delete(@PathVariable Long id)
    {
        commentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
