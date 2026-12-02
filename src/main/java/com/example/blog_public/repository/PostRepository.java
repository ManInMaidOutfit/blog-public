package com.example.blog_public.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.blog_public.entity.Post;
import com.example.blog_public.entity.PostVisibility;

public interface PostRepository extends JpaRepository<Post, Long>
{
    Optional<Post> findByIdAndAuthorId(Long id, Long authorId);
    List<Post> findByVisibility(PostVisibility visibility);
    List<Post> findByAuthorId(Long authorId);
    List<Post> findByVisibilityOrAuthorId(PostVisibility visibility, Long authorId);
}
