package com.agendafacil.service;

import com.agendafacil.config.AgendaProperties;
import com.agendafacil.exception.ServiceTimeoutException;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * Executa uma operação de leitura com tempo limite real.
 *
 * A operação roda em uma virtual thread (Java 21); a thread da requisição espera no máximo
 * {@code agendafacil.read-timeout-ms}. Se o tempo estourar, a tarefa é cancelada (interrompida) e
 * lançamos {@link ServiceTimeoutException}, que vira HTTP 503. Assim, um banco lento não prende
 * as threads do Tomcat indefinidamente.
 *
 * Por que não só {@code @Transactional(timeout=...)}? Porque o timeout transacional do Spring só é
 * verificado quando uma nova instrução SQL é executada: ele não interrompe uma chamada que já está
 * travada, e a resposta continuaria demorando o tempo inteiro.
 */
@Component
public class TimeLimiter {

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final long timeoutMs;

    public TimeLimiter(AgendaProperties properties) {
        this.timeoutMs = properties.readTimeoutMs();
    }

    public <T> T call(Supplier<T> operation) {
        Future<T> future = executor.submit(operation::get);
        try {
            return future.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new ServiceTimeoutException(timeoutMs, e);
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new ServiceTimeoutException(timeoutMs, e);
        } catch (ExecutionException e) {
            // Propaga a exceção original (ex.: ResourceNotFoundException, DataAccessException)
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re) throw re;
            if (cause instanceof Error err) throw err;
            throw new IllegalStateException(cause);
        }
    }

    public long getTimeoutMs() {
        return timeoutMs;
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
