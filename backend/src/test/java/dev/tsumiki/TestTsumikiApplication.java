package dev.tsumiki;

import org.springframework.boot.SpringApplication;

/** Runs the app locally against a Testcontainers PostgreSQL, no compose needed. */
public class TestTsumikiApplication {

    public static void main(String[] args) {
        SpringApplication.from(TsumikiApplication::main).with(TestcontainersConfiguration.class).run(args);
    }
}
