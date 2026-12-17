package com.attendance.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AttendanceApplication {
    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void ready(org.springframework.boot.context.event.ApplicationReadyEvent event) {
        String port=event.getApplicationContext().getEnvironment().getProperty("server.port","8083");
        org.slf4j.LoggerFactory.getLogger(AttendanceApplication.class).info("Attendly ready at http://localhost:{}/",port);
    }
    public static void main(String[] args) {
        SpringApplication.run(AttendanceApplication.class, args);
    }
}
