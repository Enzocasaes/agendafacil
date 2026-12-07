package com.agendafacil.bdd;

import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Sobe a aplicação real em porta aleatória, com H2 em memória e relógio fixo
 * (profile "test": hoje = 05/01/2026 07:00). Os cenários chamam a API via HTTP (RestAssured).
 */
@CucumberContextConfiguration
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class CucumberSpringConfiguration {
}
