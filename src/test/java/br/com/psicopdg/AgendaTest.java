package br.com.psicopdg;

import static br.com.psicopdg.Models.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDateTime;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
    properties = {
        "spring.datasource.url=jdbc:h2:mem:psico;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "clinic.user=test",
        "clinic.password=only-for-tests-112",
    }
)
@AutoConfigureMockMvc
class AgendaTest {

    @Autowired
    Agenda app;

    @Autowired
    JdbcTemplate db;

    @Autowired
    MockMvc mvc;

    final LocalDateTime t = LocalDateTime.of(2025, 12, 1, 9, 0);
    long id;

    @BeforeEach
    void setup() {
        db.update("delete from visit");
        db.update("delete from bill");
        db.update("delete from patient");
        db.update("update clinic set revision=0");
        id = app
            .patient(0, new Patient(0, "Paciente", "Responsável", "", false))
            .patients()
            .getFirst()
            .id();
    }

    @Test
    void privacy() throws Exception {
        mvc.perform(get("/api/state")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/patients")).andExpect(status().isForbidden());
    }

    @Test
    void firstAndTimes() {
        assertThrows(Agenda.Conflict.class, () ->
            app.book(1, new Booking(id, t, Kind.INDIVIDUAL, Method.PIX))
        );
        var s = app.book(1, new Booking(id, t, Kind.ANAMNESE, Method.PIX));
        assertEquals(9000, s.bills().getFirst().amount());
        assertThrows(Agenda.Conflict.class, () ->
            app.book(2, new Booking(id, t.plusMinutes(49), Kind.INDIVIDUAL, Method.PIX))
        );
        assertThrows(Agenda.Conflict.class, () ->
            app.book(1, new Booking(id, t.plusMinutes(50), Kind.INDIVIDUAL, Method.PIX))
        );
        s = app.book(2, new Booking(id, t.plusMinutes(50), Kind.INDIVIDUAL, Method.PIX));
        assertEquals(8000, s.bills().getLast().amount());
    }

    @Test
    void allOrNothing() {
        app.book(1, new Booking(id, t, Kind.ANAMNESE, Method.PIX));
        app.book(2, new Booking(id, t.plusWeeks(4), Kind.INDIVIDUAL, Method.PIX));
        assertThrows(Agenda.Conflict.class, () ->
            app.book(3, new Booking(id, t.plusWeeks(1), Kind.PACOTE, Method.CARTAO))
        );
        assertEquals(2, app.state().visits().size());
        assertEquals(2, app.state().bills().size());
    }

    @Test
    void packageAndHistory() {
        app.book(1, new Booking(id, t, Kind.ANAMNESE, Method.DINHEIRO));
        var s = app.book(2, new Booking(id, t.plusWeeks(1), Kind.PACOTE, Method.CARTAO));
        var bill = s.bills().getLast();
        assertEquals(31500, bill.amount());
        assertEquals(t.plusWeeks(4), s.visits().getLast().starts());
        s = app.pay(3, bill.id(), new Payment(Method.PIX, true));
        assertEquals(30000, s.bills().getLast().amount());
        assertNotNull(s.bills().getLast().paidOn());
        s = app.edit(4, s.visits().getLast().id(), new Edit(t.plusWeeks(5), Status.REALIZADA, "Evolução"));
        assertEquals(1, s.bills().getLast().completed());
        assertEquals("Evolução", s.visits().getLast().notes());
        s = app.pay(5, bill.id(), new Payment(Method.DINHEIRO, false));
        assertNull(s.bills().getLast().paidOn());
    }
}
