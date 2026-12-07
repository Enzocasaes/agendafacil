package com.agendafacil.faultinjection;

import com.agendafacil.domain.AppointmentStatus;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.domain.Sort;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;

/**
 * Cenário 3 - RF05 e RF01: latência no banco além do timeout configurado (1 s neste teste).
 */
@DisplayName("Fault Injection 3 - RF05/RF01: latência acima do timeout")
class ReadLatencyFaultTest extends FaultInjectionTestBase {

    private static final long CORTE = 1L;
    private static final long INJECTED_DELAY_MS = 5_000;
    /** Timeout de 1 s + folga para o processamento HTTP. Bem abaixo dos 5 s de atraso injetado. */
    private static final Duration MAX_RESPONSE_TIME = Duration.ofMillis(2_500);

    private void injectSlowAvailabilityQuery() {
        doAnswer(invocation -> {
            Thread.sleep(INJECTED_DELAY_MS); // banco lento
            return callRealBehavior(invocation);
        }).when(appointmentRepository)
                .findByStatusAndStartDateTimeBeforeAndEndDateTimeAfter(eq(AppointmentStatus.ATIVO), any(), any());
    }

    @Test
    @DisplayName("RF05: consulta de disponibilidade lenta → 503 dentro do tempo limite, sem alterar dados")
    void availabilityTimesOut() {
        assertThat(postAppointment(CORTE, "09:00").statusCode()).isEqualTo(201);
        injectSlowAvailabilityQuery();

        long start = System.nanoTime();
        Response response = given().queryParam("date", DATE).queryParam("serviceId", CORTE)
                .get("/appointments/availability");
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        assertFriendlyError(response, 503, TIMEOUT);
        assertThat(elapsed).as("respondeu sem esperar os 5 s do banco").isLessThan(MAX_RESPONSE_TIME);

        // A aplicação não travou: outros endpoints respondem normalmente durante a falha
        given().get("/services").then().statusCode(200);
        given().get("/appointments").then().statusCode(200);

        // Consistência: a leitura com timeout não alterou nada no banco
        assertThat(appointmentRepository.count()).isEqualTo(1);

        // Recuperação: sem a latência, a disponibilidade volta a ser calculada corretamente
        Mockito.reset(appointmentRepository);
        assertThat(availableSlots(CORTE)).doesNotContain("09:00").contains("09:30");
    }

    @Test
    @DisplayName("RF05: 10 requisições simultâneas com banco lento → todas respondem 503 no prazo (sem esgotar threads)")
    void concurrentSlowRequestsDoNotHangTheServer() throws Exception {
        injectSlowAvailabilityQuery();

        // Pool próprio com 1 thread por requisição + largada simultânea: o pool comum do Java tem só
        // (núcleos - 1) threads e, em máquinas pequenas (ex.: runner do CI), as requisições sairiam em lotes.
        int requests = 10;
        ExecutorService clients = Executors.newFixedThreadPool(requests);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < requests; i++) {
            calls.add(clients.submit(() -> {
                startGate.await();
                return given().queryParam("date", DATE).queryParam("serviceId", CORTE)
                        .get("/appointments/availability").statusCode();
            }));
        }
        long start = System.nanoTime();
        startGate.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> call : calls) statuses.add(call.get());
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);
        clients.shutdown();

        assertThat(statuses).containsOnly(503).hasSize(requests);
        assertThat(elapsed).isLessThan(Duration.ofSeconds(4));
    }

    @Test
    @DisplayName("RF01: listagem de serviços lenta → 503 dentro do tempo limite; catálogo intacto depois")
    void servicesTimeOut() {
        doAnswer(invocation -> {
            Thread.sleep(INJECTED_DELAY_MS);
            return callRealBehavior(invocation);
        }).when(serviceRepository).findAll(any(Sort.class));

        long start = System.nanoTime();
        Response response = given().get("/services");
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        assertFriendlyError(response, 503, TIMEOUT);
        assertThat(elapsed).isLessThan(MAX_RESPONSE_TIME);

        Mockito.reset(serviceRepository);
        given().get("/services").then().statusCode(200);
        assertThat(serviceRepository.count()).isEqualTo(4);
    }

    @Test
    @DisplayName("controle: sem falha injetada, a disponibilidade responde 200 bem antes do timeout")
    void baselineWithoutFault() {
        LocalDateTime before = LocalDateTime.now();
        assertThat(availableSlots(CORTE)).hasSize(20);
        assertThat(Duration.between(before, LocalDateTime.now())).isLessThan(Duration.ofSeconds(1));
    }
}
