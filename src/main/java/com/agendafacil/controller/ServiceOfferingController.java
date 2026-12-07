package com.agendafacil.controller;

import com.agendafacil.dto.ServiceOfferingResponse;
import com.agendafacil.service.ServiceOfferingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/services")
@Tag(name = "Serviços", description = "RF01 - Catálogo de serviços")
public class ServiceOfferingController {

    private final ServiceOfferingService service;

    public ServiceOfferingController(ServiceOfferingService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lista os serviços oferecidos (RF01)")
    public List<ServiceOfferingResponse> list() {
        return service.listAll();
    }
}
