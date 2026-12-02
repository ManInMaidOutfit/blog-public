package com.example.blog_public.repository;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.example.blog_public.entity.Post;
import com.example.blog_public.entity.PostVisibility;
import com.example.blog_public.entity.Role;
import com.example.blog_public.entity.User;


@SpringBootTest 
@Testcontainers 
public class PostRepositoryIntegrationTest 
{
    @Container 
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
    .withDatabaseName("testdb")
    .withUsername("test")
    .withPassword("test");

    @DynamicPropertySource 
    static void configureProperties(DynamicPropertyRegistry registry)
    {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired 
    private PostRepository postRepository;

    @Autowired 
    private UserRepository userRepository;

    @Test 
    void shouldSaveAndRetrievePostInRealPostgres()
    {
        User author = new User();
        author.setUsername("integration_user");
        author.setPassword("password");
        author.setRole(Role.USER);
        userRepository.save(author);

        Post post = new Post();
        post.setTitle("Integration Test Post");
        post.setContent("Content");
        post.setVisibility(PostVisibility.PUBLIC);
        post.setAuthor(author);
        post.setCreatedAt(LocalDateTime.now());

        Post savedPost = postRepository.save(post);

        assertNotNull(savedPost.getId());
        List<Post> allPosts = postRepository.findAll();
        assertTrue(allPosts.stream().anyMatch(p -> p.getId().equals(savedPost.getId())));
    }

    @AfterEach 
    void tearDown()
    {
        postRepository.deleteAll();
        userRepository.deleteAll();
    }
}
