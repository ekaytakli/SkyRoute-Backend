package com.flightapp.flightticketsystem;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class FlightTicketSystemApplication {

    public static void main(String[] args) {
        SpringApplication.run(FlightTicketSystemApplication.class, args);
    }

}
