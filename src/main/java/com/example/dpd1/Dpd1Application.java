package com.example.dpd1;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class Dpd1Application {
    public static void main(String[] args) {
        if (args.length > 0 && "--local-parse".equals(args[0])) {
            com.example.dpd1.local.LocalParseRunner.main(java.util.Arrays.copyOfRange(args, 1, args.length));
            return;
        }
        SpringApplication.run(Dpd1Application.class, args);
    }
}
