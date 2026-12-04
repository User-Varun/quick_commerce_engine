package com.quickcommerce.engine;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class QuickCommerceEngineApplication {

	public static void main(String[] args) {
		SpringApplication.run(QuickCommerceEngineApplication.class, args);
	}
}
