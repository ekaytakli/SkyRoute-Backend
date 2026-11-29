package com.flightapp.flightticketsystem.producer;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TicketProducer {

    private final RabbitTemplate rabbitTemplate;

    public void sendMessage(String message) {

        rabbitTemplate.convertAndSend(
                "ticket.exchange",
                "ticket.email",
                message
        );

        System.out.println("Mesaj gönderildi: " + message);
    }
}
