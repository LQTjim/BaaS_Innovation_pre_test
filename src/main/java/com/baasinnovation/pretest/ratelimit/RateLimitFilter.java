package com.baasinnovation.pretest.ratelimit;

import java.io.IOException;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.baasinnovation.pretest.dto.ApiErrorResponse;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

	private static final ApiErrorResponse RATE_LIMIT_EXCEEDED =
			new ApiErrorResponse("RATE_LIMIT_EXCEEDED", "請求過於頻繁");

	private final EndpointGroupResolver endpointGroupResolver;

	private final RateLimitService rateLimitService;

	private final ObjectMapper objectMapper;

	public RateLimitFilter(EndpointGroupResolver endpointGroupResolver,
			RateLimitService rateLimitService,
			ObjectMapper objectMapper) {
		this.endpointGroupResolver = endpointGroupResolver;
		this.rateLimitService = rateLimitService;
		this.objectMapper = objectMapper;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		if (endpointGroupResolver.shouldBypass(request)) {
			filterChain.doFilter(request, response);
			return;
		}

		EndpointGroup endpointGroup = endpointGroupResolver.resolve(request);
		RateLimitKey key = resolveKey(request, endpointGroup);
		if (key == null) {
			filterChain.doFilter(request, response);
			return;
		}

		if (!rateLimitService.tryConsume(key, endpointGroup)) {
			writeRateLimitExceeded(response);
			return;
		}

		filterChain.doFilter(request, response);
	}

	private RateLimitKey resolveKey(HttpServletRequest request, EndpointGroup endpointGroup) {
		if (endpointGroup == EndpointGroup.AUTH_LOGIN) {
			String remoteAddr = request.getRemoteAddr();
			return new RateLimitKey("ip:" + (remoteAddr == null ? "unknown" : remoteAddr), endpointGroup);
		}

		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null
				|| !authentication.isAuthenticated()
				|| authentication instanceof AnonymousAuthenticationToken) {
			return null;
		}

		return new RateLimitKey("user:" + authentication.getName(), endpointGroup);
	}

	private void writeRateLimitExceeded(HttpServletResponse response) throws IOException {
		response.setStatus(429);
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		objectMapper.writeValue(response.getWriter(), RATE_LIMIT_EXCEEDED);
	}

}
