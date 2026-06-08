package com.baasinnovation.pretest.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.baasinnovation.pretest.entity.AppUser;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

	Optional<AppUser> findByUsernameAndEnabledTrue(String username);

}
