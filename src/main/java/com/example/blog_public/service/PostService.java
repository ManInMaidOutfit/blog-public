package com.example.blog_public.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.blog_public.dto.PostRequest;
import com.example.blog_public.entity.Post;
import com.example.blog_public.entity.PostVisibility;
import com.example.blog_public.entity.User;
import com.example.blog_public.exception.PostNotFoundException;
import com.example.blog_public.repository.PostRepository;
import com.example.blog_public.repository.UserRepository;

@Service 
public class PostService 
{
    private final PostRepository postRepository;
    private final UserRepository userRepository;

    public PostService(PostRepository postRepository, UserRepository userRepository)
    {
        this.postRepository = postRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<Post> findAll()
    {
        return postRepository.findAll();
    }

    @Transactional(readOnly = true) 
    public List<Post> findAllVisible()
    {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAnonymous = auth instanceof AnonymousAuthenticationToken;
        
        if(isAnonymous)
        {
            return postRepository.findByVisibility(PostVisibility.PUBLIC);
        }

        User user = getCurrentUser();
        return postRepository.findByVisibilityOrAuthorId(PostVisibility.PUBLIC, user.getId());
    }

    @Transactional(readOnly = true)
    public Post findById(Long id)
    {
        Post post = postRepository.findById(id).orElseThrow(() -> new PostNotFoundException(id));
        if(post.getVisibility() == PostVisibility.PUBLIC)
        {
            return post;
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAnonymous = auth instanceof AnonymousAuthenticationToken;
        if(isAnonymous)
        {
            throw new PostNotFoundException(id);
        }
        boolean isAdmin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if(isAdmin)
        {
            return post;
        }
        if(!post.getAuthor().getId().equals(getCurrentUser().getId()))
        {
            throw new PostNotFoundException(id);
        }

        return post;
    }

    @Transactional
    public Post create(PostRequest request)
    {
        Post post = new Post();
        post.setAuthor(getCurrentUser());
        post.setCreatedAt(LocalDateTime.now());
        post.setVisibility(request.visibility());
        post.setTitle(request.title());
        post.setContent(request.content());
        return postRepository.save(post);
    }

    @Transactional 
    public Post update(Long id, PostRequest request)
    {
        Post post = postRepository.findByIdAndAuthorId(id, getCurrentUser().getId()).orElseThrow(() -> new PostNotFoundException(id));
        post.setVisibility(request.visibility());
        post.setTitle(request.title());
        post.setContent(request.content());
        return postRepository.save(post);
    }

    @Transactional
    public void adminDelete(Long id)
    {
        Post post = postRepository.findById(id).orElseThrow(() -> new PostNotFoundException(id));
        postRepository.delete(post);
    }

    @Transactional
    public void delete(Long id)
    {
        Post post = postRepository.findById(id).orElseThrow(() -> new PostNotFoundException(id));
        boolean isAdmin = SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if(!isAdmin && !post.getAuthor().getId().equals(getCurrentUser().getId()))
        {
            throw new PostNotFoundException(id);
        }
        postRepository.delete(post);
    }

    private User getCurrentUser()
    {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth.getName();
        User user = userRepository.findByUsername(username).orElseThrow(() -> new UsernameNotFoundException(username));
        return user;
    }
}
