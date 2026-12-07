package com.agendafacil.bdd;

import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.repository.AppointmentRepository;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.Before;
import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.E;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Passos dos cenários BDD. Tudo é feito pela API HTTP (caixa-preta); o repositório
 * só é usado para limpar o banco antes de cada cenário e para conferir o estado final.
 */
public class AgendaFacilSteps {

    private static final DateTimeFormatter BR_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter BR_DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @LocalServerPort int port;
    @Autowired AppointmentRepository appointmentRepository;
    @Autowired Clock clock;

    private Response response;
    private Long currentAppointmentId;

    @Before
    public void cleanDatabase() {
        RestAssured.port = port;
        appointmentRepository.deleteAll();
        response = null;
        currentAppointmentId = null;
    }

    // ------------------------------------------------------------------ Dado

    @Dado("que a data e hora atual do sistema é {string}")
    public void currentDateTimeIs(String dateTime) {
        assertThat(LocalDateTime.now(clock).withSecond(0).withNano(0))
                .as("relógio do profile de testes")
                .isEqualTo(LocalDateTime.parse(dateTime, BR_DATE_TIME));
    }

    @Dado("que existe um agendamento ativo do serviço {string} para {string} às {string}")
    public void existingActiveAppointment(String serviceName, String date, String time) {
        Response created = postAppointment("Cliente Existente", "(11) 98888-7777", serviceIdByName(serviceName), date, time);
        assertThat(created.statusCode()).as(created.asString()).isEqualTo(201);
        currentAppointmentId = created.jsonPath().getLong("id");
    }

    @Dado("que existe um agendamento cancelado do serviço {string} para {string} às {string}")
    public void existingCancelledAppointment(String serviceName, String date, String time) {
        existingActiveAppointment(serviceName, date, time);
        given().patch("/appointments/{id}/cancel", currentAppointmentId).then().statusCode(200);
    }

    // ------------------------------------------------------------------ Quando

    @Quando("o cliente {string} com contato {string} agenda o serviço {string} para {string} às {string}")
    public void clientSchedules(String name, String contact, String serviceName, String date, String time) {
        response = postAppointment(name, contact, serviceIdByName(serviceName), date, time);
        rememberId();
    }

    @Quando("o cliente {string} com contato {string} agenda o serviço de id {long} para {string} às {string}")
    public void clientSchedulesById(String name, String contact, Long serviceId, String date, String time) {
        response = postAppointment(name, contact, serviceId, date, time);
        rememberId();
    }

    @Quando("o agendamento é cancelado")
    public void cancelCurrent() {
        response = given().patch("/appointments/{id}/cancel", currentAppointmentId);
    }

    @Quando("o agendamento de id {long} é cancelado")
    public void cancelById(Long id) {
        response = given().patch("/appointments/{id}/cancel", id);
    }

    @Quando("consulto os serviços disponíveis")
    public void listServices() {
        response = given().get("/services");
    }

    @Quando("consulto a disponibilidade do serviço {string} para {string}")
    public void queryAvailability(String serviceName, String date) {
        response = availability(serviceName, date);
    }

    @Quando("consulto a disponibilidade do serviço de id {long} para {string}")
    public void queryAvailabilityById(Long serviceId, String date) {
        response = given().queryParam("date", LocalDate.parse(date, BR_DATE).toString())
                .queryParam("serviceId", serviceId)
                .get("/appointments/availability");
    }

    // ------------------------------------------------------------------ Então

    @Então("a resposta deve ter status {int}")
    public void statusShouldBe(int status) {
        assertThat(response.statusCode()).as(response.asString()).isEqualTo(status);
    }

    @Então("o agendamento é criado com status {string}")
    public void appointmentCreatedWithStatus(String status) {
        statusShouldBe(201);
        assertThat(response.jsonPath().getString("status")).isEqualTo(status);
        assertThat(response.jsonPath().getLong("id")).isPositive();
    }

    @E("o horário de término do agendamento é {string}")
    public void endTimeIs(String time) {
        assertThat(LocalDateTime.parse(response.jsonPath().getString("endDateTime")).toLocalTime())
                .isEqualTo(LocalTime.parse(time));
    }

    @E("a mensagem de erro deve ser {string}")
    public void errorMessageIs(String message) {
        assertThat(response.jsonPath().getString("message")).isEqualTo(message);
    }

    @E("a mensagem de erro deve conter {string}")
    public void errorMessageContains(String fragment) {
        assertThat(response.jsonPath().getString("message")).contains(fragment);
    }

    @E("a resposta de erro segue o formato padrão da API")
    public void standardErrorBody() {
        Map<String, Object> body = response.jsonPath().getMap("$");
        assertThat(body).containsOnlyKeys("timestamp", "status", "error", "message", "path");
        assertThat(body.get("status")).isEqualTo(response.statusCode());
    }

    @E("devem existir {int} agendamento(s) ativo(s) no dia {string}")
    public void activeAppointmentsOnDay(int expected, String date) {
        int actual = given().queryParam("date", LocalDate.parse(date, BR_DATE).toString())
                .queryParam("status", "ATIVO")
                .get("/appointments").jsonPath().getList("$").size();
        assertThat(actual).isEqualTo(expected);
    }

    @E("nenhum agendamento deve ter sido gravado")
    public void nothingPersisted() {
        assertThat(appointmentRepository.count()).isZero();
    }

    @E("o agendamento deve estar com status {string} e com data de cancelamento registrada")
    public void appointmentIsCancelled(String status) {
        Response current = given().get("/appointments/{id}", currentAppointmentId);
        assertThat(current.jsonPath().getString("status")).isEqualTo(status);
        assertThat(current.jsonPath().getString("cancelledAt")).isNotBlank();
        assertThat(appointmentRepository.findById(currentAppointmentId)).get()
                .extracting(a -> a.getStatus()).isEqualTo(AppointmentStatus.valueOf(status));
    }

    @E("o horário {string} do dia {string} deve estar disponível para o serviço {string}")
    public void slotAvailable(String time, String date, String serviceName) {
        assertThat(availableSlots(serviceName, date)).contains(time);
    }

    @E("o horário {string} do dia {string} não deve estar disponível para o serviço {string}")
    public void slotNotAvailable(String time, String date, String serviceName) {
        assertThat(availableSlots(serviceName, date)).doesNotContain(time);
    }

    @Então("os horários {string} devem estar disponíveis")
    public void slotsAvailable(String times) {
        statusShouldBe(200);
        assertThat(response.jsonPath().getList("availableSlots", String.class)).contains(split(times));
    }

    @Então("os horários {string} não devem estar disponíveis")
    public void slotsNotAvailable(String times) {
        assertThat(response.jsonPath().getList("availableSlots", String.class)).doesNotContain(split(times));
    }

    @Então("o primeiro horário disponível deve ser {string} e o último {string}")
    public void firstAndLastSlot(String first, String last) {
        List<String> slots = response.jsonPath().getList("availableSlots", String.class);
        assertThat(slots).first().isEqualTo(first);
        assertThat(slots).last().isEqualTo(last);
    }

    @Então("devem ser listados os serviços:")
    public void servicesListed(DataTable table) {
        statusShouldBe(200);
        List<Map<String, String>> expected = table.asMaps();
        List<Map<String, Object>> actual = response.jsonPath().getList("$");
        assertThat(actual).hasSize(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            Map<String, String> row = expected.get(i);
            Map<String, Object> service = actual.get(i);
            assertThat(service.get("name")).isEqualTo(row.get("nome"));
            assertThat(service.get("durationMinutes")).isEqualTo(Integer.parseInt(row.get("duração")));
            assertThat(new java.math.BigDecimal(service.get("price").toString()))
                    .isEqualByComparingTo(row.get("preço"));
        }
    }

    // ------------------------------------------------------------------ auxiliares

    private Response postAppointment(String name, String contact, Long serviceId, String date, String time) {
        Map<String, Object> body = new HashMap<>();
        body.put("clientName", literal(name));
        body.put("clientContact", literal(contact));
        body.put("serviceId", serviceId);
        body.put("startDateTime", LocalDate.parse(date, BR_DATE).atTime(LocalTime.parse(time)).toString());
        return given().contentType(ContentType.JSON).body(body).post("/appointments");
    }

    /** Marcadores usados nas tabelas de Exemplos, já que o Gherkin apara espaços das células. */
    private static String literal(String value) {
        return switch (value) {
            case "[vazio]" -> "";
            case "[espaços]" -> "   ";
            default -> value;
        };
    }

    private void rememberId() {
        if (response.statusCode() == 201) {
            currentAppointmentId = response.jsonPath().getLong("id");
        }
    }

    private Long serviceIdByName(String name) {
        List<Map<String, Object>> services = given().get("/services").jsonPath().getList("$");
        return services.stream()
                .filter(s -> name.equals(s.get("name")))
                .map(s -> ((Number) s.get("id")).longValue())
                .findFirst()
                .orElseThrow(() -> new AssertionError("Serviço não cadastrado no seed: " + name));
    }

    private Response availability(String serviceName, String date) {
        return given().queryParam("date", LocalDate.parse(date, BR_DATE).toString())
                .queryParam("serviceId", serviceIdByName(serviceName))
                .get("/appointments/availability");
    }

    private List<String> availableSlots(String serviceName, String date) {
        Response r = availability(serviceName, date);
        assertThat(r.statusCode()).isEqualTo(200);
        return r.jsonPath().getList("availableSlots", String.class);
    }

    private static String[] split(String csv) {
        return Arrays.stream(csv.split(",")).map(String::trim).toArray(String[]::new);
    }
}
