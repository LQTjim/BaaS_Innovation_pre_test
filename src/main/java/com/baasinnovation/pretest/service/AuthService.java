package com.baasinnovation.pretest.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baasinnovation.pretest.dto.LoginRequest;
import com.baasinnovation.pretest.dto.LoginResponse;
import com.baasinnovation.pretest.entity.AppUser;
import com.baasinnovation.pretest.exception.InvalidCredentialsException;
import com.baasinnovation.pretest.repository.AppUserRepository;

@Service
public class AuthService {

	private final AppUserRepository appUserRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;

	public AuthService(AppUserRepository appUserRepository, PasswordEncoder passwordEncoder,
			JwtService jwtService) {
		this.appUserRepository = appUserRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
	}

	@Transactional(readOnly = true)
	public LoginResponse login(LoginRequest request) {
		AppUser user = appUserRepository.findByUsername(request.username())
				.filter(AppUser::isEnabled)
				.filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
				.orElseThrow(InvalidCredentialsException::new);

		return new LoginResponse(
				jwtService.generateToken(user),
				jwtService.getExpiresInSeconds(),
				user.getUsername(),
				user.getRole().getCode().name());
	}

}
