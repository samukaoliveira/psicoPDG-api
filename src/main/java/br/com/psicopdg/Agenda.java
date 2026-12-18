package br.com.psicopdg;

import static br.com.psicopdg.Models.*;
import static br.com.psicopdg.Models.Kind.*;
import static br.com.psicopdg.Models.Status.*;

import jakarta.validation.Valid;
import java.sql.*;
import java.time.*;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Transactional
public class Agenda {

    private final JdbcTemplate db;
    private final String name, pix, address;
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    Agenda(
        JdbcTemplate db,
        @Value("${clinic.name}") String name,
        @Value("${clinic.pix}") String pix,
        @Value("${clinic.address}") String address
    ) {
        this.db = db;
        this.name = name;
        this.pix = pix;
        this.address = address;
    }

    static class Conflict extends RuntimeException {

        Conflict(String reason) {
            super(reason);
        }
    }

    @ExceptionHandler(Conflict.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> error(Conflict e) {
        return Map.of("message", e.getMessage());
    }

    // One calendar per clinic. Lock before checking free slots, including for all four dates.
    private long revision() {
        return db.queryForObject("select revision from clinic where id=1 for update", Long.class);
    }

    private void begin(long version) {
        if (revision() != version) throw new Conflict(
            "Agenda atualizada em outro dispositivo. Atualize e tente novamente."
        );
        db.update("update clinic set revision=revision+1 where id=1");
    }

    @GetMapping("/state")
    public Snapshot state() {
        long version = revision();
        var patients = db.query("select * from patient order by name,id", (r, i) ->
            new Patient(
                r.getLong("id"),
                r.getString("name"),
                r.getString("guardian"),
                r.getString("phone"),
                r.getBoolean("prior")
            )
        );
        var bills = db.query(
            """
            select b.*, v.due, v.completed from bill b join (
              select bill_id, min(case when status <> 'CANCELADA' then starts end) due,
              sum(case when status='REALIZADA' then 1 else 0 end) completed from visit group by bill_id
            ) v on b.id=v.bill_id order by v.due,b.id
            """,
            (r, i) -> {
                var due = r.getObject("due", LocalDateTime.class);
                var paid = r.getObject("paid_on", LocalDate.class);
                return new Bill(
                    r.getLong("id"),
                    r.getLong("patient_id"),
                    Kind.valueOf(r.getString("kind")),
                    Method.valueOf(r.getString("method")),
                    r.getInt("amount"),
                    paid,
                    due == null ? null : due.toLocalDate(),
                    r.getInt("completed"),
                    due == null && paid == null
                );
            }
        );
        var visits = db.query("select * from visit order by starts,id", (r, i) ->
            new Visit(
                r.getLong("id"),
                r.getLong("bill_id"),
                r.getInt("ordinal"),
                r.getObject("starts", LocalDateTime.class),
                Status.valueOf(r.getString("status")),
                r.getString("notes")
            )
        );
        return new Snapshot(version, name, address, pix, patients, bills, visits);
    }

    @PostMapping("/patients")
    public Snapshot patient(@RequestHeader("X-Revision") long version, @Valid @RequestBody Patient p) {
        begin(version);
        if (p.id() == 0) {
            db.update(
                "insert into patient(name,guardian,phone,prior) values (?,?,?,?)",
                p.name().strip(),
                p.guardian().strip(),
                p.phone().strip(),
                p.prior()
            );
        } else if (
            db.update(
                "update patient set name=?, guardian=?, phone=? where id=?",
                p.name().strip(),
                p.guardian().strip(),
                p.phone().strip(),
                p.id()
            ) != 1
        ) {
            throw new Conflict("Paciente não encontrado.");
        }
        return state();
    }

    private void checkTime(LocalDateTime start, long except) {
        if (
            start.getYear() < 1900 ||
            start.getYear() > 9998 ||
            start.getSecond() != 0 ||
            start.getNano() != 0 ||
            start.toLocalTime().isAfter(LocalTime.of(23, 10))
        ) throw new Conflict("Informe data e horário válidos, com término até meia-noite.");
        if (
            db.queryForObject(
                """
                select count(*) from visit where status <> 'CANCELADA' and id<>?
                and starts > ? and starts < ?
                """,
                Integer.class,
                except,
                start.minusMinutes(50),
                start.plusMinutes(50)
            ) > 0
        ) throw new Conflict(
            "Horário ocupado em " +
                start.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm")) +
                "."
        );
    }

    private void checkFirst(long patientId) {
        boolean prior = db.queryForObject("select prior from patient where id=?", Boolean.class, patientId);
        var kinds = db.queryForList(
            """
            select b.kind from bill b join visit v on b.id=v.bill_id
            where b.patient_id=? and v.status not in ('CANCELADA','FALTOU') order by v.starts
            """,
            String.class,
            patientId
        );
        if (!prior && !kinds.isEmpty() && !kinds.getFirst().equals("ANAMNESE")) throw new Conflict(
            "Agende a anamnese com o responsável antes dos demais atendimentos."
        );
        if (kinds.stream().filter("ANAMNESE"::equals).count() > (prior ? 0 : 1)) throw new Conflict(
            "Este paciente já tem uma anamnese."
        );
    }

    @PostMapping("/bookings")
    public Snapshot book(@RequestHeader("X-Revision") long version, @Valid @RequestBody Booking b) {
        begin(version);
        if (
            db.queryForObject("select count(*) from patient where id=?", Integer.class, b.patientId()) == 0
        ) throw new Conflict("Selecione um paciente.");
        var keys = new GeneratedKeyHolder();
        db.update(c -> {
            var sql = c.prepareStatement(
                "insert into bill(patient_id,kind,method,amount) values(?,?,?,?)",
                new String[] { "id" }
            );
            sql.setLong(1, b.patientId());
            sql.setString(2, b.kind().name());
            sql.setString(3, b.method().name());
            sql.setInt(4, b.kind().cents(b.method()));
            return sql;
        }, keys);
        for (int i = 0; i < (b.kind() == PACOTE ? 4 : 1); i++) {
            var start = b.starts().plusWeeks(i);
            checkTime(start, 0);
            db.update(
                "insert into visit(bill_id,ordinal,starts,status) values(?,?,?,'AGENDADA')",
                keys.getKey().longValue(),
                i + 1,
                start
            );
        }
        checkFirst(b.patientId());
        return state();
    }

    @PutMapping("/visits/{id}")
    public Snapshot edit(
        @RequestHeader("X-Revision") long version,
        @PathVariable long id,
        @Valid @RequestBody Edit e
    ) {
        begin(version);
        if (e.status() != CANCELADA) checkTime(e.starts(), id);
        if (
            (e.status() == REALIZADA || e.status() == FALTOU) && e.starts().isAfter(LocalDateTime.now(ZONE))
        ) throw new Conflict("O horário da sessão ainda não chegou.");
        if (
            db.update(
                "update visit set starts=?, status=?, notes=? where id=?",
                e.starts(),
                e.status().name(),
                e.notes(),
                id
            ) != 1
        ) throw new Conflict("Sessão não encontrada.");
        checkFirst(
            db.queryForObject(
                "select patient_id from bill join visit on bill.id=visit.bill_id where visit.id=?",
                Long.class,
                id
            )
        );
        return state();
    }

    @PutMapping("/bills/{id}")
    public Snapshot pay(
        @RequestHeader("X-Revision") long version,
        @PathVariable long id,
        @Valid @RequestBody Payment p
    ) {
        begin(version);
        var bill = state()
            .bills()
            .stream()
            .filter(b -> b.id() == id)
            .findFirst()
            .orElseThrow(() -> new Conflict("Cobrança não encontrada."));
        if (bill.voided() && p.paid()) throw new Conflict("Cobrança cancelada.");
        LocalDate paid = p.paid() ? (bill.paidOn() == null ? LocalDate.now(ZONE) : bill.paidOn()) : null;
        db.update(
            "update bill set method=?,amount=?,paid_on=? where id=?",
            p.method().name(),
            bill.kind().cents(p.method()),
            paid,
            id
        );
        return state();
    }
}
