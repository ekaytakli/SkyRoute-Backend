package com.flightapp.flightticketsystem.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serializable;

/**
 * Uçuş sorgulama ve listeleme işlemlerinde istemciye dönülen veri modeli.
 * Entity üzerindeki ilişkisel karmaşık veriler elenerek sadece temel uçuş bilgisi iletilir.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FlightResponse implements Serializable{

    private static final long serialVersionUID = 1L;
    // Veritabanında oluşan benzersiz uçuş ID'si
    private Integer id;

    // Uçuş numarası (örn: TK1923)
    private String flightNo;

    // Kalkış yeri
    private String departurePoint;

    // Varış yeri
    private String destinationPoint;

    // Planlanan kalkış zamanı
    private String departureTime;

    // Planlanan varış zamanı
    private String destinationTime;
}