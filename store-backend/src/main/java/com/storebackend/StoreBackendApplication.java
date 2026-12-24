package com.storebackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;

@SpringBootApplication
public class StoreBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(StoreBackendApplication.class, args);
	}

	@Bean
	public PasswordEncoder passwordEncoder(){
		return new BCryptPasswordEncoder(12) {
			@Override
			protected boolean matchesNonNull(String rawPassword, String encodedPassword) {
				return rawPassword.getBytes(StandardCharsets.UTF_8).length <= 72
						&& super.matchesNonNull(rawPassword, encodedPassword);
			}
		};
	}

}
