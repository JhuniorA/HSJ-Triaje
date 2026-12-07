package com.hospital.sanjose.config;

import java.sql.Connection;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Configuration
public class DatabaseConnectionCheck {
    private static final Logger logger = LoggerFactory.getLogger(DatabaseConnectionCheck.class);

    @Bean
    ApplicationRunner verifyDatabaseConnection(DataSource dataSource) {
        return args -> {
            try (Connection connection = dataSource.getConnection()) {
                if (!connection.isValid(3)) {
                    throw new SQLException("La conexion a MySQL no es valida.");
                }
                logger.info("Conexion a MySQL verificada.");
            }
        };
    }
}
