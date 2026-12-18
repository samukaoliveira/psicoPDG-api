package br.com.psicopdg;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.List;

public final class Models {

    private Models() {}

    enum Method {
        PIX,
        DINHEIRO,
        CARTAO,
    }

    enum Status {
        AGENDADA,
        CONFIRMADA,
        REALIZADA,
        FALTOU,
        CANCELADA,
    }

    enum Kind {
        ANAMNESE,
        INDIVIDUAL,
        PACOTE;

        int cents(Method method) {
            return switch (this) {
                case ANAMNESE -> 9000;
                case INDIVIDUAL -> 8000;
                case PACOTE -> method == Method.CARTAO ? 31500 : 30000;
            };
        }
    }

    record Patient(
        long id,
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 120) String guardian,
        @NotNull @Size(max = 30) String phone,
        boolean prior
    ) {}

    record Booking(
        @Positive long patientId,
        @NotNull LocalDateTime starts,
        @NotNull Kind kind,
        @NotNull Method method
    ) {}

    record Edit(
        @NotNull LocalDateTime starts,
        @NotNull Status status,
        @NotNull @Size(max = 12000) String notes
    ) {}

    record Payment(@NotNull Method method, @NotNull Boolean paid) {}

    record Bill(
        long id,
        long patientId,
        Kind kind,
        Method method,
        int amount,
        LocalDate paidOn,
        LocalDate due,
        int completed,
        boolean voided
    ) {}

    record Visit(long id, long billId, int ordinal, LocalDateTime starts, Status status, String notes) {}

    record Snapshot(
        long revision,
        String name,
        String address,
        String pix,
        List<Patient> patients,
        List<Bill> bills,
        List<Visit> visits
    ) {}
}
