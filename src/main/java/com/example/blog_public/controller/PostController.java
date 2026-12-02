package com.example.blog_public.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.blog_public.dto.PostRequest;
import com.example.blog_public.dto.PostResponse;
import com.example.blog_public.entity.Post;
import com.example.blog_public.service.PostService;

import jakarta.validation.Valid;

@RestController 
@RequestMapping("/posts") 
public class PostController 
{
    private final PostService postService;
    public PostController(PostService postService)
    {
        this.postService = postService;
    }

    @GetMapping 
    public List<PostResponse> findAll()
    {
        return postService.findAllVisible().stream().map(PostResponse::from).toList();
    }

    @GetMapping("/{id}")
    public PostResponse findById(@PathVariable Long id)
    {
        return PostResponse.from(postService.findById(id));
    }
    
    @PostMapping 
    public ResponseEntity<PostResponse> create(@Valid @RequestBody PostRequest request)
    {
        Post post = postService.create(request);
        PostResponse response = PostResponse.from(post);
        return ResponseEntity.created(URI.create("/posts/" + post.getId())).body(response);
    }

    @PutMapping("/{id}")
    public PostResponse update(@PathVariable Long id, @Valid @RequestBody PostRequest request)
    {
        return PostResponse.from(postService.update(id, request));
    } 

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id)
    {
        postService.delete(id);
        return ResponseEntity.noContent().build();
    } 
}
