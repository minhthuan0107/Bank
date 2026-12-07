package com.example.bank.common.config.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class GlobalRateLimitFilterTest {

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final GlobalRateLimitFilter filter = new GlobalRateLimitFilter(redis, new ObjectMapper());

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/deposit/orders");
        request.setRemoteAddr("14.161.20.5");
        return request;
    }

    @SuppressWarnings("unchecked")
    private void redisAnswers(List<Object> result) {
        when(redis.execute(any(RedisScript.class), anyList(), any(Object[].class))).thenReturn(result);
    }

    @Test void aFailingRequestRunsOnlyOnce() throws Exception {
        redisAnswers(List.of("OK", "", "0"));
        FilterChain chain = mock(FilterChain.class);
        doThrow(new ServletException("controller failed")).when(chain).doFilter(any(), any());

        assertThrows(ServletException.class, () -> filter.doFilter(request(), new MockHttpServletResponse(), chain));

        verify(chain, times(1)).doFilter(any(), any());
    }

    @SuppressWarnings("unchecked")
    @Test void redisDownLetsTheRequestThroughOnce() throws Exception {
        when(redis.execute(any(RedisScript.class), anyList(), any(Object[].class)))
                .thenThrow(new RuntimeException("redis down"));
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request(), new MockHttpServletResponse(), chain);

        verify(chain, times(1)).doFilter(any(), any());
    }

    @Test void overTheLimitIsRejected() throws Exception {
        redisAnswers(List.of("BANNED", "second", "60"));
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request(), response, chain);

        verify(chain, never()).doFilter(any(), any());
        assertEquals(429, response.getStatus());
    }
}
