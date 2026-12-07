package com.agendafacil.seed;

import com.agendafacil.domain.ScheduleLock;
import com.agendafacil.domain.ServiceOffering;
import com.agendafacil.repository.ScheduleLockRepository;
import com.agendafacil.repository.ServiceOfferingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Carga inicial idempotente: como o H2 roda em modo arquivo, só insere os serviços se a tabela estiver vazia.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final ServiceOfferingRepository serviceRepository;
    private final ScheduleLockRepository lockRepository;

    public DataSeeder(ServiceOfferingRepository serviceRepository, ScheduleLockRepository lockRepository) {
        this.serviceRepository = serviceRepository;
        this.lockRepository = lockRepository;
    }

    @Override
    public void run(String... args) {
        if (!lockRepository.existsById(ScheduleLock.SINGLETON_ID)) {
            lockRepository.save(new ScheduleLock(ScheduleLock.SINGLETON_ID));
        }
        if (serviceRepository.count() == 0) {
            serviceRepository.saveAll(List.of(
                    new ServiceOffering("Corte", "Corte de cabelo masculino", new BigDecimal("40.00"), 30),
                    new ServiceOffering("Barba", "Barba feita com navalha e toalha quente", new BigDecimal("30.00"), 20),
                    new ServiceOffering("Corte + Barba", "Combo de corte de cabelo e barba", new BigDecimal("65.00"), 50),
                    new ServiceOffering("Sobrancelha", "Design de sobrancelha", new BigDecimal("20.00"), 15)));
            log.info("Seed inicial: 4 serviços cadastrados");
        }
    }
}
