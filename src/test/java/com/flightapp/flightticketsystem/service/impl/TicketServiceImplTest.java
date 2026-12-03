package com.flightapp.flightticketsystem.service.impl;

import com.flightapp.flightticketsystem.dto.TicketRequestDto;
import com.flightapp.flightticketsystem.entities.Flight;
import com.flightapp.flightticketsystem.entities.Ticket;
import com.flightapp.flightticketsystem.exception.BaseException;
import com.flightapp.flightticketsystem.repository.TicketRepository;
import com.flightapp.flightticketsystem.repository.FlightRepository;
import com.flightapp.flightticketsystem.repository.SeatRepository;
import com.flightapp.flightticketsystem.repository.UserRepository;
import com.flightapp.flightticketsystem.producer.TicketProducer;
import com.flightapp.flightticketsystem.entities.Seat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import com.flightapp.flightticketsystem.dto.TicketResponseDto;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketServiceImplTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private FlightRepository flightRepository;

    @Mock
    private SeatRepository seatRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TicketProducer ticketProducer;

    @InjectMocks
    private TicketServiceImpl ticketService;


    // TEST 1: Uçuş bulunamadı

    @Test
    @DisplayName("Uçuş bulunamadığında bilet oluşturulmamalı")
    void testFlightNotFound() {

        // Arrange
        TicketRequestDto request = new TicketRequestDto();
        request.setFlightId(1);

        when(flightRepository.findById(1))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                BaseException.class,
                () -> ticketService.createTicket(request)
        );

        verify(ticketRepository, never())
                .save(any(Ticket.class));

        verifyNoInteractions(ticketProducer);
    }


    // TEST 2: Koltuk bulunamadı

    @Test
    @DisplayName("Koltuk bulunamadığında bilet oluşturulmamalı")
    void testSeatNotFound() {

        // Arrange
        TicketRequestDto request = new TicketRequestDto();
        request.setFlightId(1);
        request.setSeatId(1);

        Flight flight = new Flight();
        flight.setId(1);

        when(flightRepository.findById(1))
                .thenReturn(Optional.of(flight));

        when(seatRepository.findByIdForUpdate(1))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                BaseException.class,
                () -> ticketService.createTicket(request)
        );

        verify(seatRepository).findByIdForUpdate(1);

        verify(ticketRepository, never())
                .save(any(Ticket.class));

        verifyNoInteractions(ticketProducer);
    }
    @Test
    @DisplayName("Koltuk başka uçuşa aitse bilet oluşturulmamalı")
    void testSeatBelongsToAnotherFlight() {

        // Arrange
        TicketRequestDto request = new TicketRequestDto();
        request.setFlightId(1);
        request.setSeatId(1);

        Flight flight = new Flight();
        flight.setId(1);

        Flight anotherFlight = new Flight();
        anotherFlight.setId(2);

        Seat seat = new Seat();
        seat.setId(1);
        seat.setFlight(anotherFlight);
        seat.setAvailable(true);

        when(flightRepository.findById(1))
                .thenReturn(Optional.of(flight));

        when(seatRepository.findByIdForUpdate(1))
                .thenReturn(Optional.of(seat));

        // Act & Assert
        assertThrows(
                BaseException.class,
                () -> ticketService.createTicket(request)
        );

        verify(seatRepository).findByIdForUpdate(1);

        verify(ticketRepository, never())
                .save(any(Ticket.class));

        verifyNoInteractions(ticketProducer);
    }
    @Test
    @DisplayName("Koltuk doluysa bilet oluşturulmamalı")
    void testSeatNotAvailable() {

        // Arrange
        TicketRequestDto request = new TicketRequestDto();
        request.setFlightId(1);
        request.setSeatId(1);

        Flight flight = new Flight();
        flight.setId(1);

        Seat seat = new Seat();
        seat.setId(1);
        seat.setFlight(flight);
        seat.setAvailable(false);

        when(flightRepository.findById(1))
                .thenReturn(Optional.of(flight));

        when(seatRepository.findByIdForUpdate(1))
                .thenReturn(Optional.of(seat));

        // Act & Assert
        assertThrows(
                BaseException.class,
                () -> ticketService.createTicket(request)
        );

        verify(ticketRepository, never())
                .save(any(Ticket.class));

        verifyNoInteractions(ticketProducer);
    }
    @Test
    @DisplayName("Bilgiler doğruysa bilet oluşturulmalı")
    void testCreateTicketSuccessfully() {

        // Arrange
        TicketRequestDto request = new TicketRequestDto();
        request.setFlightId(1);
        request.setSeatId(1);

        Flight flight = new Flight();
        flight.setId(1);

        Seat seat = new Seat();
        seat.setId(1);
        seat.setFlight(flight);
        seat.setAvailable(true);

        when(flightRepository.findById(1))
                .thenReturn(Optional.of(flight));

        when(seatRepository.findByIdForUpdate(1))
                .thenReturn(Optional.of(seat));

        when(ticketRepository.save(any(Ticket.class)))
                .thenAnswer(invocation -> {
                    Ticket ticket = invocation.getArgument(0);
                    ticket.setId(1);
                    return ticket;
                });

        TransactionSynchronizationManager.initSynchronization();

        try {

            // Act
            TicketResponseDto result =
                    ticketService.createTicket(request);

            // Assert
            assertNotNull(result);
            assertEquals(999, result.getId());
            assertNotNull(result.getPnrKodu());
            assertFalse(seat.isAvailable());

            verify(ticketRepository).save(any(Ticket.class));
            verify(seatRepository).save(seat);

            verifyNoInteractions(ticketProducer);

            // Commit sonrasını taklit ediyoruz.
            for (TransactionSynchronization synchronization :
                    TransactionSynchronizationManager.getSynchronizations()) {

                synchronization.afterCommit();
            }

            verify(ticketProducer).sendMessage(
                    "Bilet oluşturuldu. Bilet ID: 1"
            );

        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}