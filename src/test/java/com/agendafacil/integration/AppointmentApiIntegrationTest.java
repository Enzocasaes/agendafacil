package com.agendafacil.integration;

import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.repository.AppointmentRepository;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

/**
 * Testes de integração da API (H2 em memória, relógio fixo em 05/01/2026 07:00).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("API - integração")
class AppointmentApiIntegrationTest {

    @LocalServerPort int port;
    @Autowired AppointmentRepository appointmentRepository;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        appointmentRepository.deleteAll();
    }

    private static Map<String, Object> body(String start) {
        return Map.of("clientName", "Cliente", "clientContact", "11999990000", "serviceId", 1, "startDateTime", start);
    }

    @Test
    @DisplayName("GET /services retorna os 4 serviços do seed")
    void listsSeededServices() {
        given().get("/services").then()
                .statusCode(200)
                .body("$", hasSize(4))
                .body("[0].name", equalTo("Corte"))
                .body("[0].durationMinutes", equalTo(30))
                .body("[0].price", equalTo(40.0f));
    }

    @Test
    @DisplayName("erros seguem o formato padrão { timestamp, status, error, message, path }")
    void standardErrorFormat() {
        given().contentType(ContentType.JSON).body(Map.of("serviceId", 1, "startDateTime", "2026-01-06T10:00:00"))
                .post("/appointments").then()
                .statusCode(400)
                .body("timestamp", notNullValue())
                .body("status", equalTo(400))
                .body("error", equalTo("Bad Request"))
                .body("message", containsString("O nome do cliente é obrigatório"))
                .body("message", containsString("O contato do cliente é obrigatório"))
                .body("path", equalTo("/appointments"))
                .body("trace", org.hamcrest.Matchers.nullValue());
    }

    @Test
    @DisplayName("filtros de GET /appointments por data e status; status inválido → 400")
    void listFilters() {
        int id = given().contentType(ContentType.JSON).body(body("2026-01-06T10:00:00"))
                .post("/appointments").then().statusCode(201).extract().path("id");
        given().contentType(ContentType.JSON).body(body("2026-01-07T10:00:00"))
                .post("/appointments").then().statusCode(201);
        given().patch("/appointments/{id}/cancel", id).then().statusCode(200);

        given().queryParam("date", "2026-01-06").get("/appointments").then().statusCode(200).body("$", hasSize(1));
        given().queryParam("status", "ATIVO").get("/appointments").then().statusCode(200)
                .body("$", hasSize(1)).body("[0].startDateTime", equalTo("2026-01-07T10:00:00"));
        given().queryParam("status", "CANCELADO").queryParam("date", "2026-01-06").get("/appointments").then()
                .body("$", hasSize(1));
        given().queryParam("status", "XYZ").get("/appointments").then().statusCode(400);
        given().queryParam("date", "06/01/2026").get("/appointments").then().statusCode(400);
    }

    @Test
    @DisplayName("RN08: fora do horário de funcionamento → 422")
    void outsideBusinessHours() {
        given().contentType(ContentType.JSON).body(body("2026-01-06T17:45:00"))
                .post("/appointments").then()
                .statusCode(422)
                .body("message", containsString("horário de funcionamento"));
    }

    @Test
    @DisplayName("lock pessimista: 10 requisições simultâneas no mesmo horário → só 1 é criada")
    void concurrentRequestsForSameSlot() throws Exception {
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Callable<Integer> call = () -> {
                startGate.await();
                return given().contentType(ContentType.JSON).body(body("2026-01-08T14:00:00"))
                        .post("/appointments").statusCode();
            };
            results.add(pool.submit(call));
        }
        startGate.countDown();

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> f : results) statuses.add(f.get());
        pool.shutdown();

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        assertThat(appointmentRepository.findAll())
                .filteredOn(a -> a.getStatus() == AppointmentStatus.ATIVO).hasSize(1);
    }
}
