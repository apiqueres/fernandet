package com.fernandet.carta;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@SpringBootApplication
@EnableJpaAuditing
public class CartaApplication {

    public static void main(String[] args) {
        SpringApplication.run(CartaApplication.class, args);
    }
}
