package com.agendafacil.service;

import com.agendafacil.dto.ServiceOfferingResponse;
import com.agendafacil.repository.ServiceOfferingRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;

/** RF01: consulta do catálogo de serviços. */
@Service
public class ServiceOfferingService {

    private final ServiceOfferingRepository repository;
    private final TimeLimiter timeLimiter;

    public ServiceOfferingService(ServiceOfferingRepository repository, TimeLimiter timeLimiter) {
        this.repository = repository;
        this.timeLimiter = timeLimiter;
    }

    public List<ServiceOfferingResponse> listAll() {
        return timeLimiter.call(() -> repository.findAll(Sort.by("id")).stream()
                .map(ServiceOfferingResponse::from)
                .toList());
    }
}
