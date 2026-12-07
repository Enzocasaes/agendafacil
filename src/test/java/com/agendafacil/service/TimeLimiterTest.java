package com.agendafacil.service;

import com.agendafacil.config.AgendaProperties;
import com.agendafacil.exception.ServiceTimeoutException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalTime;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

@DisplayName("TimeLimiter (unitário)")
class TimeLimiterTest {

    private final TimeLimiter limiter = new TimeLimiter(
            new AgendaProperties(LocalTime.of(8, 0), LocalTime.of(18, 0), 30, 200, "America/Sao_Paulo", null));

    @Test
    @DisplayName("devolve o resultado quando a operação termina dentro do prazo")
    void returnsResult() {
        assertThat(limiter.call(() -> "ok")).isEqualTo("ok");
    }

    @Test
    @DisplayName("estoura ServiceTimeoutException no prazo e interrompe a operação lenta")
    void timesOutAndInterrupts() {
        AtomicBoolean interrupted = new AtomicBoolean(false);
        assertTimeoutPreemptively(Duration.ofSeconds(1), () ->
                assertThatThrownBy(() -> limiter.call(() -> {
                    try {
                        Thread.sleep(5_000);
                    } catch (InterruptedException e) {
                        interrupted.set(true);
                    }
                    return "tarde demais";
                })).isInstanceOf(ServiceTimeoutException.class));
        // dá um instante para a virtual thread processar a interrupção
        long deadline = System.currentTimeMillis() + 1000;
        while (!interrupted.get() && System.currentTimeMillis() < deadline) {
            Thread.onSpinWait();
        }
        assertThat(interrupted).isTrue();
    }

    @Test
    @DisplayName("propaga a exceção original de negócio")
    void propagatesRuntimeException() {
        assertThatThrownBy(() -> limiter.call(() -> {
            throw new IllegalArgumentException("x");
        })).isInstanceOf(IllegalArgumentException.class).hasMessage("x");
    }
}
