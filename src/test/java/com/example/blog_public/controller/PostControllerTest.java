package com.example.blog_public.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import com.example.blog_public.config.SecurityConfig;
import com.example.blog_public.dto.PostRequest;
import com.example.blog_public.entity.Post;
import com.example.blog_public.entity.PostVisibility;
import com.example.blog_public.entity.Role;
import com.example.blog_public.entity.User;
import com.example.blog_public.exception.PostNotFoundException;
import com.example.blog_public.security.CustomUserDetailsService;
import com.example.blog_public.security.JwtService;
import com.example.blog_public.service.PostService;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

@WebMvcTest(PostController.class) 
@Import(SecurityConfig.class) 
public class PostControllerTest 
{
    @Autowired 
    private MockMvc mockMvc;

    @MockBean 
    private PostService postService;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @MockBean
    private JwtService jwtService; 

    @Test 
    void getAllPosts_whenAnonymous_returnsOkAndJsonList() throws Exception
    {
        User author = new User();
        author.setId(100L);
        author.setUsername("Charlie");
        author.setRole(Role.USER);

        Post post = new Post();
        post.setId(1L);
        post.setTitle("Тестовый публичный пост");
        post.setContent("Содержимое");
        post.setVisibility(PostVisibility.PUBLIC);
        post.setAuthor(author);
        post.setCreatedAt(LocalDateTime.now());

        when(postService.findAllVisible()).thenReturn(List.of(post));

        mockMvc.perform(get("/posts")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(1L))
                .andExpect(jsonPath("$[0].title").value("Тестовый публичный пост"))
                .andExpect(jsonPath("$[0].visibility").value("PUBLIC"))
                .andExpect(jsonPath("$[0].authorId").value(100L));
    }

    @Test
    @WithAnonymousUser 
    void createPost_whenAnonymous_returnsUnauthorized() throws Exception 
    {
        String jsonRequest = 
                """
                {
                "title": "Новый пост",
                "content": "Текст",
                "visibility": "PUBLIC"
                }
                """;
        mockMvc.perform(post("/posts")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content(jsonRequest))
        .andExpect(status().isUnauthorized());
    }

    @Test 
    @WithMockUser(username = "Charlie")
    void createPost_whenAuthenticated_returnsCreated() throws Exception
    {
        String jsonRequest = 
        """
        {
        "title": "Новый пост",
        "content": "Текст",
        "visibility": "PUBLIC"
        }
        """;

        User user = new User();
        user.setRole(Role.USER);
        user.setId(1L);
        user.setUsername("Charlie");

        Post post = new Post();
        post.setId(1L);
        post.setAuthor(user);
        post.setTitle("Новый пост");
        post.setContent("Текст");
        post.setVisibility(PostVisibility.PUBLIC);
        post.setCreatedAt(LocalDateTime.now());

        when(postService.create(any())).thenReturn(post);

        mockMvc.perform(post("/posts")
        .with(csrf()) 
        .contentType(MediaType.APPLICATION_JSON)
        .content(jsonRequest))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(1L));;
    }

    @Test 
    void findById_whenPublic_returnsOkAndJson() throws Exception
    {
        User user  = new User();
        user.setRole(Role.USER);
        user.setId(10L);

        Post publicPost = new Post();
        publicPost.setId(1L);
        publicPost.setContent("Текст");
        publicPost.setTitle("Новый пост");
        publicPost.setVisibility(PostVisibility.PUBLIC);
        publicPost.setAuthor(user);
        publicPost.setCreatedAt(LocalDateTime.now());

        when(postService.findById(1L)).thenReturn(publicPost);
        mockMvc.perform(get("/posts/1").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.title").value("Новый пост"))
                .andExpect(jsonPath("$.content").value("Текст"))
                .andExpect(jsonPath("$.visibility").value("PUBLIC"))
                .andExpect(jsonPath("$.authorId").value(10L));
    }

    @Test 
    void findById_whenPrivateAndAnonymous_returnsNotFound() throws Exception
    {
        when(postService.findById(1L)).thenThrow(new PostNotFoundException(1L));
        mockMvc.perform(get("/posts/1")
        .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("Post not found: 1"));
    }

    @Test 
    @WithMockUser("Charlie")
    void updatePost_whenAuthenticated_returnsOkAndUpdatedJson() throws Exception
    {
        String jsonRequest = 
        """
        {
        "title": "Обновленный заголовок",
        "content": "Новый текст",
        "visibility": "PRIVATE"
        }
        """;

        User user = new User();
        user.setRole(Role.USER);
        user.setId(100L);
        user.setUsername("Charlie");

        Post updatedPost = new Post();
        updatedPost.setId(1L);
        updatedPost.setTitle("Обновленный заголовок");
        updatedPost.setContent("Новый текст");
        updatedPost.setVisibility(PostVisibility.PRIVATE);
        updatedPost.setAuthor(user);
        updatedPost.setCreatedAt(LocalDateTime.now());
        
        when(postService.update(eq(1L), any(PostRequest.class))).thenReturn(updatedPost);
        mockMvc.perform(put("/posts/1")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content(jsonRequest))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("Обновленный заголовок"))
        .andExpect(jsonPath("$.content").value("Новый текст"))
        .andExpect(jsonPath("$.visibility").value("PRIVATE"));
    } 

    @Test 
    @WithMockUser("Charlie")
    void deletePost_whenAuthenticated_returnsNoContent() throws Exception
    {
        mockMvc.perform(delete("/posts/1").with(csrf())).andExpect(status().isNoContent());
        verify(postService).delete(1L);
    } 

    @Test 
    @WithAnonymousUser 
    void deletePost_whenAnonymous_returnsUnauthorized() throws Exception
    {
        mockMvc.perform(delete("/posts/1").with(csrf())).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "[{index}] field={0}, value={1} -> message={2}")
    @MethodSource("invalidFieldValues") 
    @WithMockUser("Charlie") 
    void createPost_whenFieldIsInvalid_returnsBadRequest(String field, String value, String expectedMessage) throws Exception
    {
        String jsonRequest = """
            {
              "title": %s,
              "content": %s,
              "visibility": %s
            }
            """;

        switch (field) {
            case "title" -> jsonRequest = """
                {
                  "title": %s,
                  "content": "Valid Content",
                  "visibility": "PUBLIC"
                }
                """.formatted(value);

            case "content" -> jsonRequest = """
                {
                  "title": "Valid Title",
                  "content": %s,
                  "visibility": "PUBLIC"                    
                }
                """.formatted(value);
             case "visibility" -> jsonRequest = """
                {
                  "title": "Valid Title",
                  "content": "Valid Content",
                  "visibility": %s                   
                }
                """.formatted(value);

        }

        mockMvc.perform(post("/posts")
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content(jsonRequest))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$." + field).value(expectedMessage));
    }

    static Stream<Arguments> invalidFieldValues()
    {
        String longTitle = "a".repeat(129);
        String longContent = "a".repeat(2050);
        return Stream.of(
            Arguments.of("title", "null", "must not be blank"),
            Arguments.of("title", "\"\"", "must not be blank"),
            Arguments.of("title", "\"   \"", "must not be blank"),
            Arguments.of("title", "\"" + longTitle + "\"", "size must be between 0 and 128"),
            Arguments.of("content", "null", "must not be blank"),
            Arguments.of("content", "\"\"", "must not be blank"),
            Arguments.of("content", "\"   \"", "must not be blank"),
            Arguments.of("content", "\"" + longContent + "\"", "size must be between 0 and 2048"),
            Arguments.of("visibility", null, "must not be null")
        );
    }
}
