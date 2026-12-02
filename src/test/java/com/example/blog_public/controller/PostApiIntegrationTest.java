package com.example.blog_public.controller;


import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.example.blog_public.config.SecurityConfig;
import com.example.blog_public.dto.AuthResponse;
import com.example.blog_public.entity.Comment;
import com.example.blog_public.entity.Post;
import com.example.blog_public.entity.RefreshToken;
import com.example.blog_public.entity.User;
import com.example.blog_public.repository.CommentRepository;
import com.example.blog_public.repository.PostRepository;
import com.example.blog_public.repository.RefreshTokenRepository;
import com.example.blog_public.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;


@SpringBootTest 
@AutoConfigureMockMvc
@Import(SecurityConfig.class) 
@Testcontainers 
public class PostApiIntegrationTest 
{
    @Container 
    public static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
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

    private static final String PASSWORD = "password123";

    @Autowired 
    private MockMvc mockMvc;

    @Autowired 
    private ObjectMapper objectMapper;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private CommentRepository commentRepository;

    @BeforeEach 
    void setUp()
    {
        commentRepository.deleteAll();
        postRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test 
    public void fullAuthFlow_registerLoginRefresh_rotatesTokenInDatabase() throws Exception
    {
        String registerJson = 
        """
        {
        "username": "integration_user",
        "password": "password123"
        }
        """;

        mockMvc.perform(post("/auth/register")
        .contentType(MediaType.APPLICATION_JSON)
        .content(registerJson)).andExpect(status().isCreated());

        refreshTokenRepository.deleteAll();

        String loginJson = 
        """
        {
        "username": "integration_user",
        "password": "password123"
        }
        """;

        MvcResult loginResult = mockMvc.perform(post("/auth/login")
        .contentType(MediaType.APPLICATION_JSON)
        .content(loginJson))
        .andExpect(status().isOk())
        .andReturn();

        String responseBody = loginResult.getResponse().getContentAsString();
        JsonNode jsonNode = objectMapper.readTree(responseBody);
        String accessToken = jsonNode.get("token").asText();
        String refreshToken1 = jsonNode.get("refreshToken").asText();

        assertNotNull(accessToken);
        assertFalse(accessToken.isEmpty());

        List<RefreshToken> tokensInDB = refreshTokenRepository.findAll();
        assertEquals(1, tokensInDB.size());
        assertFalse(tokensInDB.get(0).isRevoked());
        RefreshToken token1 = tokensInDB.get(0);
        Long id1 = token1.getId();

        String refreshJson = String.format(
        """    
        {
        "refreshToken": "%s"
        }
        """, refreshToken1);

        MvcResult refreshResult = mockMvc.perform(post("/auth/refresh")
        .contentType(MediaType.APPLICATION_JSON)
        .content(refreshJson))
        .andExpect(status().isOk())
        .andReturn();

        String refreshResponseBody = refreshResult.getResponse().getContentAsString();
        JsonNode refreshJsonNode = objectMapper.readTree(refreshResponseBody);
        String refreshToken2 = refreshJsonNode.get("refreshToken").asText();

        assertNotEquals(refreshToken1, refreshToken2);

        List<RefreshToken> tokensAfterRefresh = refreshTokenRepository.findAll();
        assertEquals(2, tokensAfterRefresh.size());

        RefreshToken oldTokenEntity = tokensAfterRefresh.stream()
        .filter(t -> t.getId().equals(id1))
        .findFirst()
        .orElseThrow();

        assertTrue(oldTokenEntity.isRevoked());
        assertNotNull(oldTokenEntity.getRevokedAt());
        assertNotNull(oldTokenEntity.getReplacedByTokenHash());

        RefreshToken newTokenEntity = tokensAfterRefresh.stream()
        .filter(t -> !t.isRevoked())
        .findFirst()
        .orElseThrow();

        assertNotEquals(id1, newTokenEntity.getId());
        assertEquals(oldTokenEntity.getFamilyId(), newTokenEntity.getFamilyId());
    }

    @Test
    public void refreshWithRevokedToken_reuseDetectionRevokesWholeFamily() throws Exception
    {
        String registerJson = 
        """
        {
        "username": "integration_user",
        "password": "password123"
        }
        """;

        mockMvc.perform(post("/auth/register")
        .contentType(MediaType.APPLICATION_JSON)
        .content(registerJson))
        .andExpect(status().isCreated());

        List<RefreshToken> regTokens = refreshTokenRepository.findAll();
        assertEquals(1, regTokens.size());
        Long id = regTokens.get(0).getId();

        String loginJson = 
        """
        {
        "username": "integration_user",
        "password": "password123"
        }
        """;

        MvcResult logResult = mockMvc.perform(post("/auth/login")
        .contentType(MediaType.APPLICATION_JSON)
        .content(loginJson))
        .andExpect(status().isOk())
        .andReturn();

        String responseBody = logResult.getResponse().getContentAsString();
        JsonNode jsonNode = objectMapper.readTree(responseBody);
        String refreshToken1 = jsonNode.get("refreshToken").asText();

        List<RefreshToken> tokens1 = refreshTokenRepository.findAll();
        assertEquals(2, tokens1.size());

        RefreshToken regtoken = tokens1.stream()
        .filter(t -> t.getId().equals(id))
        .findFirst()
        .orElseThrow();

        RefreshToken logtoken = tokens1.stream()
        .filter(t -> !t.getId().equals(id))
        .findFirst()
        .orElseThrow();

        assertNotEquals(regtoken.getFamilyId(), logtoken.getFamilyId());

        String refreshJson = String.format(
        """
        {
        "refreshToken": "%s"
        }
        """, refreshToken1);

        MvcResult refreshResult = mockMvc.perform(post("/auth/refresh")
        .contentType(MediaType.APPLICATION_JSON)
        .content(refreshJson))
        .andExpect(status().isOk())
        .andReturn();

        String refreshResponseBody = refreshResult.getResponse().getContentAsString();
        JsonNode refreshJsonNode = objectMapper.readTree(refreshResponseBody);
        assertNotNull(refreshJsonNode.get("refreshToken"));
        String refreshToken2 = refreshJsonNode.get("refreshToken").asText();
        assertFalse(refreshToken2.isEmpty());

        assertNotEquals(refreshToken1, refreshToken2);

        mockMvc.perform(post("/auth/refresh")
        .contentType(MediaType.APPLICATION_JSON)
        .content(refreshJson))
        .andExpect(status().isForbidden())
        .andReturn();

        List<RefreshToken> tokens2 = refreshTokenRepository.findAll();
        assertEquals(3, tokens2.size());

        List<RefreshToken> loginFamilyTokens = tokens2.stream()
        .filter(t -> t.getFamilyId().equals(logtoken.getFamilyId()))
        .toList();

        assertEquals(2, loginFamilyTokens.size());
        assertTrue(loginFamilyTokens.stream().allMatch(RefreshToken::isRevoked));
        assertTrue(loginFamilyTokens.stream().allMatch(t -> t.getRevokedAt() != null));

        RefreshToken regTokenAfter = tokens2.stream()
        .filter(t -> t.getId().equals(id))
        .findFirst()
        .orElseThrow();

        assertFalse(regTokenAfter.isRevoked());
        assertNull(regTokenAfter.getRevokedAt());
    }

    @Test 
    void deletePost_strangerGetsNotFound_ownerDeleteCascadesComments() throws Exception
    {
        register("integration_user");
        register("other_integration_user");

        String ownerToken = login("integration_user").token();
        String strangerToken = login("other_integration_user").token();

        long post1 = createPost(ownerToken, "firstPost", "text");
        long post2 = createPost(ownerToken, "secondPost", "secondtext");

        createComment(strangerToken, post1, "commentText");
        createComment(ownerToken, post1, "commentText");
        createComment(strangerToken, post2, "commentText");
        createComment(ownerToken, post2, "commentText");

        mockMvc.perform(delete("/posts/" + post1)
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + strangerToken))
        .andExpect(status().isNotFound());

        assertTrue(postRepository.findById(post1).isPresent());
        assertEquals(4, commentRepository.count());
        assertEquals(2, postRepository.findAll().size());

        mockMvc.perform(delete("/posts/" + post1)
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
        .andExpect(status().isNoContent());

        assertTrue(postRepository.findById(post1).isEmpty());
        assertEquals(2, commentRepository.count());

        assertTrue(postRepository.findById(post2).isPresent()); 
        assertEquals(2, commentRepository.findByPostId(post2).size());
    }

    private void register(String username) throws Exception
    {
        mockMvc.perform(post("/auth/register")
        .contentType(MediaType.APPLICATION_JSON)
        .content(
            """
            {
            "username": "%s",
            "password": "%s"
            }
            """.formatted(username, PASSWORD)))
            .andExpect(status().isCreated());
    }

    private AuthResponse login(String username) throws Exception
    {
        MvcResult result = mockMvc.perform(post("/auth/login")
        .contentType(MediaType.APPLICATION_JSON)
        .content(
            """
            {
            "username": "%s",
            "password": "%s"
            }
            """.formatted(username, PASSWORD)))
            .andExpect(status().isOk()).andReturn();

        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return new AuthResponse(node.get("token").asText(), node.get("refreshToken").asText());
    }

    private long createPost(String token, String title, String content) throws Exception
{
    MvcResult result = mockMvc.perform(post("/posts")
    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
    .contentType(MediaType.APPLICATION_JSON)
    .content("""
    {
    "title": "%s",
    "content": "%s",
    "visibility": "PUBLIC"
    }
    """.formatted(title, content)))
    .andExpect(status().isCreated())
    .andReturn();

    return objectMapper.readTree(result.getResponse().getContentAsString())
    .get("id").asLong();
}

private long createComment(String token, long postId, String text) throws Exception
{
    MvcResult result = mockMvc.perform(post("/posts/%d/comments".formatted(postId))
    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
    .contentType(MediaType.APPLICATION_JSON)
    .content("""
    {
    "text": "%s"
    }
    """.formatted(text)))
    .andExpect(status().isCreated())
    .andReturn();

    return objectMapper.readTree(result.getResponse().getContentAsString())
    .get("id").asLong();
}
}
