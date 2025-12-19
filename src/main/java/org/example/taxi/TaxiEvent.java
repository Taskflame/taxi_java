package org.example.taxi;

import java.time.Instant;

// Событие, которое такси отправляет диспетчеру
public final class TaxiEvent {

    public final long taxiId;      // ID такси
    public final long orderId;     // ID заказа
    public final TaxiEventType type; // тип события
    public final String details;   // доп. информация
    public final Instant at;       // момент времени

    public TaxiEvent(long taxiId, long orderId, TaxiEventType type, String details) {
        this.taxiId = taxiId;
        this.orderId = orderId;
        this.type = type;
        this.details = details;
        this.at = Instant.now();
    }

    @Override
    public String toString() {
        return "TaxiEvent{" +
                "taxiId=" + taxiId +
                ", orderId=" + orderId +
                ", type=" + type +
                ", details='" + details + '\'' +
                ", at=" + at +
                '}';
    }
}
