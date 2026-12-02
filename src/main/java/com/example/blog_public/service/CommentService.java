package com.example.blog_public.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.blog_public.dto.CommentRequest;
import com.example.blog_public.entity.Comment;
import com.example.blog_public.entity.Post;
import com.example.blog_public.entity.User;
import com.example.blog_public.exception.CommentNotFoundException;
import com.example.blog_public.repository.CommentRepository;
import com.example.blog_public.repository.UserRepository;

@Service 
public class CommentService 
{
    private final CommentRepository commentRepository;
    private final PostService postService;
    private final UserRepository userRepository;
    public CommentService(CommentRepository commentRepository, PostService postService, UserRepository userRepository)
    {
        this.commentRepository = commentRepository;
        this.postService = postService;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<Comment> findByPostId(Long id)
    {
        Post post = postService.findById(id);
        return commentRepository.findByPostId(post.getId());
    }

    @Transactional
    public Comment create(Long postId, CommentRequest request)
    {
        Post post = postService.findById(postId);
        Comment comment = new Comment();
        comment.setPost(post);
        comment.setCreatedAt(LocalDateTime.now());
        comment.setText(request.text());
        comment.setAuthor(getCurrentUser());
        return  commentRepository.save(comment);
    }

    @Transactional
    public void delete(Long id)
    {
        Comment comment = commentRepository.findById(id).orElseThrow(() -> new CommentNotFoundException(id));
        boolean isAdmin = SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if(!isAdmin && !comment.getAuthor().getId().equals(getCurrentUser().getId()))
        {
            throw new CommentNotFoundException(id);
        }
        commentRepository.delete(comment);
    }

    private User getCurrentUser()
    {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth.getName();
        User user = userRepository.findByUsername(username).orElseThrow(() -> new UsernameNotFoundException(username));
        return user;
    }
}
