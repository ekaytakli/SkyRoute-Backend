package com.flightapp.flightticketsystem.consumer;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class EmailConsumer {

    @RabbitListener(queues = "email.queue")
    public void receiveMessage(String message) {

        System.out.println("Mesaj alındı: " + message);
    }
}
