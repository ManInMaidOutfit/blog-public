package com.example.blog_public.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import com.example.blog_public.entity.Post;
import com.example.blog_public.entity.PostVisibility;
import com.example.blog_public.entity.Role;
import com.example.blog_public.entity.User;

@DataJpaTest 
public class PostRepositoryTest 
{
    @Autowired 
    private PostRepository postRepository;

    @Autowired 
    private TestEntityManager entityManager;

    @Test 
    void findByIdAndAuthorId_success()
    {
        User author = persistUser("Charlie", "password123");
        Post post = persistPost("title", "content", author, PostVisibility.PUBLIC);
        entityManager.flush();
        entityManager.clear();

        Optional<Post> result = postRepository.findByIdAndAuthorId(post.getId(), author.getId());
        assertEquals("title", result.get().getTitle());
        assertEquals("content", result.get().getContent());
        assertEquals(author.getId(), result.get().getAuthor().getId());
    }

    @Test 
    void findByIdAndAuthorId_wrong()
    {
        User author = persistUser("Charlie", "password123");
        User other = persistUser("Gloria", "password");
        Post post = persistPost("title", "content", author, PostVisibility.PUBLIC);
        entityManager.flush();
        entityManager.clear();

        Optional<Post> result = postRepository.findByIdAndAuthorId(post.getId(), other.getId());
        assertTrue(result.isEmpty());
    }

    @Test 
    void findByIdAndAuthorId_manyPosts_returnsCorrect()
    {
        User author = persistUser("Charlie", "password123");
        Post post1 = persistPost("title1", "content1", author, PostVisibility.PUBLIC);
        Post post2 = persistPost("title2", "content2", author, PostVisibility.PUBLIC);
        Post post3 = persistPost("title3", "content3", author, PostVisibility.PUBLIC);
        entityManager.flush();
        entityManager.clear();

        Optional<Post> result = postRepository.findByIdAndAuthorId(post2.getId(), author.getId());
        
        assertEquals(post2.getTitle(), result.get().getTitle());
        assertEquals(post2.getContent(), result.get().getContent());
        assertEquals(post2.getAuthor().getUsername(), result.get().getAuthor().getUsername());
    }

    @Test 
    void findByIdAndAuthorId_noPosts_returnsEmpty()
    {
        User author = persistUser("Charlie", "password123");
        Optional<Post> result = postRepository.findByIdAndAuthorId(1L, author.getId());
        entityManager.flush();
        entityManager.clear();

        assertTrue(result.isEmpty());
    }

    @Test 
    void findByIdAndAuthorId_withWrongAuthor_returnsEmpty()
    {
        User author = persistUser("Charlie", "password123");
        Post post = persistPost("title", "content", author, PostVisibility.PUBLIC);
        Optional<Post> result = postRepository.findByIdAndAuthorId(post.getId(), 999L);
        entityManager.flush();
        entityManager.clear();

        assertTrue(result.isEmpty());
    }

    private Post persistPost(String title, String content, User author, PostVisibility visibility)
    {
        Post post = new Post();
        post.setAuthor(author);
        post.setTitle(title);
        post.setContent(content);
        post.setVisibility(visibility);
        post.setCreatedAt(LocalDateTime.now());
        entityManager.persist(post);

        return post;
    }

    private User persistUser(String username, String password)
    {
        User user = new User();
        user.setUsername(username);
        user.setPassword(password);
        user.setRole(Role.USER);
        entityManager.persist(user);

        return user;
    }
}
