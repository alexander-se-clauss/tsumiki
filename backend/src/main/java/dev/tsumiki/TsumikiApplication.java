package dev.tsumiki;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TsumikiApplication {

    public static void main(String[] args) {
        SpringApplication.run(TsumikiApplication.class, args);
    }
}
