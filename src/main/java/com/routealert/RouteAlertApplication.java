package com.routealert;

import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.Viewport;
import com.vaadin.flow.server.PWA;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point for the RouteAlert Spring Boot + Vaadin application.
 */
@SpringBootApplication
@EnableScheduling
@Viewport("width=device-width, initial-scale=1.0")
@PWA(name = "RouteAlert - Real-Time Road Disruption & Event Awareness", shortName = "RouteAlert")
public class RouteAlertApplication implements AppShellConfigurator {

    public static void main(String[] args) {
        SpringApplication.run(RouteAlertApplication.class, args);
    }
}
