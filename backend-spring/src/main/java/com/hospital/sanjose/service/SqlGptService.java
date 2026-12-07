package com.hospital.sanjose.service;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import com.hospital.sanjose.client.SqlGptClient;
import com.hospital.sanjose.dto.SqlGptRequest;
import com.hospital.sanjose.dto.SqlGptResponse;

@Service
@Validated
public class SqlGptService {
    private final SqlGptClient client;

    public SqlGptService(SqlGptClient client) {
        this.client = client;
    }

    @PreAuthorize("hasRole('ADMIN')")
    public SqlGptResponse consultar(@Valid SqlGptRequest request) {
        return client.consultar(request);
    }
}
