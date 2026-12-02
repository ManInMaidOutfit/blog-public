package com.example.blog_public.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.blog_public.entity.Comment;

public interface CommentRepository extends JpaRepository<Comment, Long>
{
    List<Comment> findByPostId(Long PostId);
}
