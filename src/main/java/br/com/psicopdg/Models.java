package br.com.psicopdg;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.List;

public final class Models {

    private Models() {}

    private static String text(String value) {
        return value == null ? "" : value;
    }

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

    record Visit(long id, long billId, int ordinal, LocalDateTime starts, Status status, String notes, String report) {}

    record Anamnesis(
        long patientId,
        @Size(max = 4000) String hobbies,
        @Size(max = 4000) String socialization,
        Boolean medicalProcedure,
        @Size(max = 4000) String medicalProcedureDetails,
        Boolean medicationUse,
        @Size(max = 4000) String medicationDetails,
        Boolean substanceUse,
        Boolean previousTherapy,
        Boolean additionalProblem,
        @Size(max = 4000) String additionalProblemDetails,
        @Size(max = 4000) String symptomsOnset,
        @Size(max = 4000) String triggeringFactors,
        @Size(max = 4000) String clinicalProgress,
        @Size(max = 4000) String familyHistory,
        @Size(max = 4000) String intrafamilialDynamics,
        @Size(max = 4000) String sociofamilialDynamics,
        @Size(max = 4000) String socioculturalDynamics,
        @Size(max = 4000) String familyGenogram,
        @Size(max = 4000) String childhoodHistory,
        @Size(max = 4000) String psychicDynamics,
        @Size(max = 4000) String emotionalAspects
    ) {
        Anamnesis {
            hobbies = text(hobbies);
            socialization = text(socialization);
            medicalProcedureDetails = text(medicalProcedureDetails);
            medicationDetails = text(medicationDetails);
            additionalProblemDetails = text(additionalProblemDetails);
            symptomsOnset = text(symptomsOnset);
            triggeringFactors = text(triggeringFactors);
            clinicalProgress = text(clinicalProgress);
            familyHistory = text(familyHistory);
            intrafamilialDynamics = text(intrafamilialDynamics);
            sociofamilialDynamics = text(sociofamilialDynamics);
            socioculturalDynamics = text(socioculturalDynamics);
            familyGenogram = text(familyGenogram);
            childhoodHistory = text(childhoodHistory);
            psychicDynamics = text(psychicDynamics);
            emotionalAspects = text(emotionalAspects);
        }
    }

    record Report(@NotNull @Size(max = 12000) String content) {}

    record Snapshot(
        long revision,
        String name,
        String address,
        String pix,
        List<Patient> patients,
        List<Bill> bills,
        List<Visit> visits,
        List<Anamnesis> anamneses
    ) {}
}
