package com.flightapp.flightticketsystem.service.impl;

import com.flightapp.flightticketsystem.dto.TicketRequestDto;
import com.flightapp.flightticketsystem.dto.TicketResponseDto;
import com.flightapp.flightticketsystem.entities.Flight;
import com.flightapp.flightticketsystem.entities.Seat;
import com.flightapp.flightticketsystem.entities.Ticket;
import com.flightapp.flightticketsystem.entities.User;
import com.flightapp.flightticketsystem.exception.BaseException;
import com.flightapp.flightticketsystem.repository.FlightRepository;
import com.flightapp.flightticketsystem.repository.SeatRepository;
import com.flightapp.flightticketsystem.repository.TicketRepository;
import com.flightapp.flightticketsystem.repository.UserRepository;
import com.flightapp.flightticketsystem.service.ITicketService;
import com.flightapp.flightticketsystem.producer.TicketProducer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.amqp.AmqpException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TicketServiceImpl implements ITicketService {

    private final TicketRepository ticketRepository;
    private final FlightRepository flightRepository;
    private final SeatRepository seatRepository;
    private final UserRepository userRepository;

    // RabbitMQ Producer
    private final TicketProducer ticketProducer;

    @Override
    @Transactional
    public TicketResponseDto createTicket(TicketRequestDto requestDto) {

        // 1. Uçuşun varlığını kontrol et.
        Flight flight = flightRepository
                .findById(requestDto.getFlightId())
                .orElseThrow(() ->
                        new BaseException("error.flight_not_found"));

        // 2. Koltuğun varlığını kontrol et.
        Seat seat = seatRepository
                .findByIdForUpdate(requestDto.getSeatId())
                .orElseThrow(() ->
                        new BaseException("error.seat_not_found"));

        // 3. Koltuğun ilgili uçuşa ait olduğunu doğrula.
        if (!seat.getFlight().getId().equals(flight.getId())) {
            throw new BaseException("error.seat_not_belong_to_flight");
        }

        // 4. Koltuğun müsaitlik durumunu kontrol et.
        if (!seat.isAvailable()) {
            throw new BaseException("error.seat_not_available");
        }

        // 5. Yeni bilet oluştur.
        Ticket ticket = new Ticket();

        ticket.setPnrKodu(
                UUID.randomUUID()
                        .toString()
                        .substring(0, 6)
                        .toUpperCase()
        );

        ticket.setDate(LocalDateTime.now());
        ticket.setFlight(flight);
        ticket.setSeat(seat);

        // 6. Giriş yapan kullanıcıyı kontrol et.
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (
                authentication != null &&
                        authentication.isAuthenticated() &&
                        !"anonymousUser".equals(authentication.getPrincipal())
        ) {
            String email = authentication.getName();

            User user = userRepository
                    .findByEmail(email)
                    .orElseThrow(() ->
                            new BaseException("error.user_not_found"));

            ticket.setUser(user);
        }

        // 7. Bileti veritabanına kaydet.
        Ticket savedTicket = ticketRepository.save(ticket);

        // 8. Koltuğu dolu olarak işaretle.
        seat.setAvailable(false);
        seatRepository.save(seat);

        // 9. RabbitMQ mesajını oluştur.
        String message = "Bilet oluşturuldu. Bilet ID: "
                + savedTicket.getId();

        // 10. Transaction başarılı olursa RabbitMQ'ya mesaj gönder.
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {
                        try {
                            ticketProducer.sendMessage(message);
                        } catch (AmqpException e) {
                            log.error(
                                    "Bilet kaydedildi ancak RabbitMQ mesajı gönderilemedi.",
                                    e
                            );
                        }
                    }
                }
        );

        // 11. Entity nesnesini DTO'ya dönüştür.
        return mapToResponse(savedTicket);
    }

    @Override
    public List<TicketResponseDto> getMyTickets() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (
                authentication == null ||
                        !authentication.isAuthenticated() ||
                        "anonymousUser".equals(authentication.getPrincipal())
        ) {
            throw new BaseException("error.unauthorized");
        }

        String email = authentication.getName();

        User user = userRepository
                .findByEmail(email)
                .orElseThrow(() ->
                        new BaseException("error.user_not_found"));

        return ticketRepository
                .findByUserId(user.getId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private TicketResponseDto mapToResponse(Ticket ticket) {

        return TicketResponseDto.builder()
                .id(ticket.getId())
                .pnrKodu(ticket.getPnrKodu())
                .date(ticket.getDate())
                .flightId(ticket.getFlight().getId())
                .seatId(ticket.getSeat().getId())
                .seatNumber(ticket.getSeat().getSeatNumber())
                .build();
    }
}