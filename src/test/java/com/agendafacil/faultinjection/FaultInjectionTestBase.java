package com.agendafacil.faultinjection;

import com.agendafacil.repository.AppointmentRepository;
import com.agendafacil.repository.ScheduleLockRepository;
import com.agendafacil.repository.ServiceOfferingRepository;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.mockito.Mockito;
import org.mockito.invocation.InvocationOnMock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base dos testes de injeção de falhas.
 *
 * - A aplicação real sobe em porta aleatória com H2 em memória (profile "test", hoje = 05/01/2026 07:00).
 * - Os repositórios são substituídos por SPIES do Mockito (@MockitoSpyBean): por padrão chamam o código real,
 *   e em cada teste "injetamos" uma falha em um método específico com doThrow/doAnswer.
 * - O timeout das leituras é reduzido para 1 s para que o cenário de latência rode rápido.
 * - Os spies são resetados automaticamente após cada teste (a falha não vaza para o próximo).
 *
 * Rodar só estes testes: ./mvnw test -Dgroups=fault-injection
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestPropertySource(properties = "agendafacil.read-timeout-ms=1000")
@Tag("fault-injection")
abstract class FaultInjectionTestBase {

    static final String DATABASE_UNAVAILABLE = "Serviço temporariamente indisponível: falha ao acessar o banco de dados. "
            + "Nenhuma alteração foi realizada. Tente novamente em instantes.";
    static final String TIMEOUT = "Serviço temporariamente indisponível: a operação excedeu o tempo limite. "
            + "Tente novamente em instantes.";

    /** Amanhã, no relógio fixo dos testes. */
    static final String DATE = "2026-01-06";

    @LocalServerPort int port;

    @MockitoSpyBean AppointmentRepository appointmentRepository;
    @MockitoSpyBean ServiceOfferingRepository serviceRepository;
    @MockitoSpyBean ScheduleLockRepository lockRepository;

    @BeforeEach
    void baseSetUp() {
        RestAssured.port = port;
        appointmentRepository.deleteAll();
    }

    /**
     * Executa o comportamento REAL do método interceptado (equivalente a {@code callRealMethod()}).
     *
     * Repositórios Spring Data são proxies JDK de interfaces; para eles o @MockitoSpyBean cria um spy
     * cuja resposta padrão DELEGA para o bean original. {@code invocation.callRealMethod()} não funciona
     * nesse caso (o método da interface é abstrato), então chamamos essa resposta padrão de delegação.
     */
    static Object callRealBehavior(InvocationOnMock invocation) throws Throwable {
        return Mockito.mockingDetails(invocation.getMock()).getMockCreationSettings()
                .getDefaultAnswer().answer(invocation);
    }

    // ---------------------------------------------------------------- auxiliares HTTP

    Response postAppointment(long serviceId, String time) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("clientName", "Cliente Teste", "clientContact", "(11) 90000-0000",
                        "serviceId", serviceId, "startDateTime", DATE + "T" + time + ":00"))
                .post("/appointments");
    }

    Response cancel(long id) {
        return given().patch("/appointments/{id}/cancel", id);
    }

    List<String> availableSlots(long serviceId) {
        Response r = given().queryParam("date", DATE).queryParam("serviceId", serviceId)
                .get("/appointments/availability");
        assertThat(r.statusCode()).as(r.asString()).isEqualTo(200);
        return r.jsonPath().getList("availableSlots", String.class);
    }

    /** A resposta de erro tem o formato padrão e não vaza detalhes técnicos (stack trace, nome de classe). */
    static void assertFriendlyError(Response r, int status, String message) {
        assertThat(r.statusCode()).as(r.asString()).isEqualTo(status);
        Map<String, Object> body = r.jsonPath().getMap("$");
        assertThat(body).containsOnlyKeys("timestamp", "status", "error", "message", "path");
        assertThat(body.get("message")).isEqualTo(message);
        assertThat(r.asString()).doesNotContain("Exception", "at com.", "at org.", "falha injetada");
    }
}
