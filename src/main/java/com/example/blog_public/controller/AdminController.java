package com.example.blog_public.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.blog_public.entity.Post;
import com.example.blog_public.service.PostService;

@RestController 
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")  
public class AdminController 
{
    private final PostService postService;
    public AdminController(PostService postService)
    {
        this.postService = postService;
    }

    @GetMapping("/posts") 
    public List<Post> findAll()
    {
        return postService.findAll();
    }

    @DeleteMapping("/posts/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        postService.adminDelete(id);
        return ResponseEntity.noContent().build();
    }
}
