package com.example.blog_public.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import com.example.blog_public.entity.Post;
import com.example.blog_public.entity.PostVisibility;
import com.example.blog_public.entity.Role;
import com.example.blog_public.entity.User;
import com.example.blog_public.exception.PostNotFoundException;
import com.example.blog_public.repository.PostRepository;
import com.example.blog_public.repository.UserRepository;

@ExtendWith(MockitoExtension.class) 
public class PostServiceTest 
{
    @Mock 
    private PostRepository postRepository;

    @Mock 
    private UserRepository userRepository;

    @InjectMocks 
    private PostService postService;

    @AfterEach
    void tearDown() 
    {
        SecurityContextHolder.clearContext();
    }

    @Test 
    void findById_withPublicPost_returnsPost()
    {
        Post post = new Post();
        post.setVisibility(PostVisibility.PUBLIC);

        when(postRepository.findById(1L)).thenReturn(Optional.of(post));
        Post result = postService.findById(1L);

        assertSame(post, result);
    }

    @Test 
    void findById_withPrivatePostAndAnonymousUser_throwsPostNotFound()
    {
        Post privatePost = new Post();
        privatePost.setVisibility(PostVisibility.PRIVATE);

        when(postRepository.findById(1L)).thenReturn(Optional.of(privatePost));

        Authentication anonymousAuth = mock(AnonymousAuthenticationToken.class);
        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(anonymousAuth);
        SecurityContextHolder.setContext(securityContext);

        assertThrows(PostNotFoundException.class, () -> postService.findById(1L));
    }

    @Test 
    void findById_withPrivatePostAndAuthor_returnsPost()
    {
        Post privatePost = new Post();
        privatePost.setVisibility(PostVisibility.PRIVATE);
        User user = new User();
        user.setUsername("Charlie");
        user.setRole(Role.USER);
        user.setId(1L);
        privatePost.setAuthor(user);

        when(postRepository.findById(1L)).thenReturn(Optional.of(privatePost));
        when(userRepository.findByUsername("Charlie")).thenReturn(Optional.of(user));

        Authentication authorAuth = mock(Authentication.class);
        when(authorAuth.getName()).thenReturn("Charlie");
        when(authorAuth.getAuthorities()).thenReturn(List.of());

        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(authorAuth);
        SecurityContextHolder.setContext(securityContext);

        Post post = postService.findById(1L);
        assertEquals(privatePost, post);
    }

    @Test 
    void findById_withPrivatePostAndAdmin_returnsPost()
    {
        Post privatePost = new Post();
        privatePost.setId(1L);
        privatePost.setVisibility(PostVisibility.PRIVATE);

        when(postRepository.findById(1L)).thenReturn(Optional.of(privatePost));

        Authentication adminAuth = mock(Authentication.class);
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))).when(adminAuth).getAuthorities();

        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(adminAuth);
        SecurityContextHolder.setContext(securityContext);
        
        Post post = postService.findById(1L);
        assertEquals(privatePost, post);
        verify(userRepository, never()).findByUsername(anyString());
    }

    @Test 
    void findById_withPrivatePostAndOtherUser_throwsPostNotFound()
    {
        User user1 = new User();
        user1.setRole(Role.USER);
        user1.setId(1L);
        User user2 = new User();
        user2.setRole(Role.USER);
        user2.setUsername("Charlie");
        user2.setId(2L);
        Post privatePost = new Post();
        privatePost.setId(1L);
        privatePost.setVisibility(PostVisibility.PRIVATE);
        privatePost.setAuthor(user2);

        when(postRepository.findById(1L)).thenReturn(Optional.of(privatePost));
        when(userRepository.findByUsername("Charlie")).thenReturn(Optional.of(user1));

        Authentication auth = mock(Authentication.class);
        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(auth);
        when(auth.getName()).thenReturn("Charlie");
        doReturn(List.of()).when(auth).getAuthorities();
        SecurityContextHolder.setContext(securityContext);

        PostNotFoundException ex = assertThrows(PostNotFoundException.class, () -> postService.findById(1L));
        assertTrue(ex.getMessage().toLowerCase().contains("not found"), "Ожидалось сообщение про not found, было: " + ex.getMessage());
    }

    @Test 
    void findById_withUnknownPost_throwsPostNotFound()
    {
        when(postRepository.findById(1L)).thenReturn(Optional.empty());
        PostNotFoundException ex = assertThrows(PostNotFoundException.class, () -> postService.findById(1L));
        assertTrue(ex.getMessage().toLowerCase().contains("1"), "Сообщение должно содержать id: " + ex.getMessage());
        verify(userRepository, never()).findByUsername(anyString());
    }

    @Test
    void findAllVisible_forAnonymous_returnsOnlyPublic()
    {
        Post public1 = new Post();
        Post public2 = new Post();

        public1.setVisibility(PostVisibility.PUBLIC);
        public2.setVisibility(PostVisibility.PUBLIC);

        when(postRepository.findByVisibility(PostVisibility.PUBLIC)).thenReturn(List.of(public1, public2));

        Authentication anonymousAuth = mock(AnonymousAuthenticationToken.class);
        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(anonymousAuth);
        SecurityContextHolder.setContext(securityContext);

        List<Post> posts = postService.findAllVisible();

        verify(postRepository).findByVisibility(PostVisibility.PUBLIC);
        verify(postRepository, never()).findByVisibilityOrAuthorId(any(), anyLong());
        verify(userRepository, never()).findByUsername(anyString());
        assertEquals(List.of(public1, public2), posts);
    }

    @Test 
    void findAllVisible_forAuthenticatedUser_returnsPublicAndOwn()
    {
        Post publicPost = new Post();
        Post ownPost = new Post();
        User author = new User();
        author.setRole(Role.USER);
        author.setUsername("Charlie");

        publicPost.setVisibility(PostVisibility.PUBLIC);
        ownPost.setVisibility(PostVisibility.PRIVATE);
        author.setId(1L);
        ownPost.setAuthor(author);

        when(postRepository.findByVisibilityOrAuthorId(PostVisibility.PUBLIC, 1L)).thenReturn(List.of(publicPost, ownPost));
        when(userRepository.findByUsername("Charlie")).thenReturn(Optional.of(author));

        Authentication authorAuth = mock(Authentication.class);
        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(authorAuth);
        when(authorAuth.getName()).thenReturn("Charlie");
        SecurityContextHolder.setContext(securityContext);

        List<Post> posts = postService.findAllVisible();

        verify(postRepository, never()).findByVisibility(any());
        verify(postRepository).findByVisibilityOrAuthorId(PostVisibility.PUBLIC, 1L);
        assertIterableEquals(List.of(publicPost, ownPost), posts);
    }

    @ParameterizedTest(name = "[{index}] visibility={0}, role={1} -> expectFound={2}")
    @CsvSource({
        "PUBLIC, ANON, true",
        "PRIVATE, ANON, false",
        "PRIVATE, AUTHOR, true",
        "PRIVATE, ADMIN, true",
        "PRIVATE, OTHER, false"
    }) 
    void findById_matrix(PostVisibility visibility, String role, boolean expectFound)
    {
        Post post = new Post();
        post.setVisibility(visibility);
        when(postRepository.findById(1L)).thenReturn(Optional.of(post));

        User author = new User();
        author.setId(1L);
        author.setUsername("Charlie");
        post.setAuthor(author);

        User otherUser = new User();
        otherUser.setId(2L);
        otherUser.setUsername("Gloria");

        Authentication auth;
        if("ANON".equals(role))
        {
            auth = mock(AnonymousAuthenticationToken.class);
        }
        else
        {
            auth = mock(Authentication.class);
            if("ADMIN".equals(role))
            {
                doReturn(List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))).when(auth).getAuthorities();
            }
            else
            {
                when(auth.getAuthorities()).thenReturn(List.of());
                when(auth.getName()).thenReturn("Charlie");

                User userFromDB = "AUTHOR".equals(role) ? author : otherUser;
                when(userRepository.findByUsername("Charlie")).thenReturn(Optional.of(userFromDB));

            }
        }

        SecurityContext securityContext = mock(SecurityContext.class);
        lenient().when(securityContext.getAuthentication()).thenReturn(auth);
        SecurityContextHolder.setContext(securityContext);

        if(expectFound)
        {
            assertDoesNotThrow(() -> postService.findById(1L));
        }
        else
        {
            assertThrows(PostNotFoundException.class, () -> postService.findById(1L));
        }
    }
}