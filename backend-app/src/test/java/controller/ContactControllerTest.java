package controller;

import dto.ContactRequest;
import dto.InteractionRequest;
import exception.DuplicateEmailException;
import exception.NotFoundException;
import exception.ValidationException;
import model.Contact;
import model.Interaction;
import model.InteractionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import service.ContactServiceImpl;
import testsupport.InMemoryContactDao;
import testsupport.InMemoryInteractionDao;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/* Описание (2026): модульные тесты контроллера и обработчика ошибок — методы вызываются напрямую, без Spring MVC и
 * Tomcat (их проверяют API-тесты aqa-framework): коды ответов, заголовки Location и CSV, перевод исключений в
 * JSON. Сервис настоящий, DAO — в памяти. */
class ContactControllerTest {

    private InMemoryContactDao contacts;
    private ContactController controller;

    @BeforeEach
    void setUp() {
        contacts = new InMemoryContactDao();
        controller = new ContactController(new ContactServiceImpl(contacts, new InMemoryInteractionDao()));
    }

    private static ContactRequest request(String firstName, String email, String... tags) {
        ContactRequest request = new ContactRequest();
        request.setFirstName(firstName);
        request.setEmail(email);
        request.setTags(Arrays.asList(tags));
        return request;
    }

    private static InteractionRequest entry(InteractionType type, String note) {
        InteractionRequest request = new InteractionRequest();
        request.setType(type);
        request.setNote(note);
        return request;
    }

    @Test
    void createAnswers201WithLocation() {
        ResponseEntity<Contact> response = controller.create(request("Anna", "anna@example.com", "doctor"));

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        Contact body = response.getBody();
        assertEquals("/contacts/" + body.getId(), response.getHeaders().getLocation().toString());
        assertEquals("anna@example.com", body.getEmail());
        assertEquals(1, contacts.rows.size());
    }

    @Test
    void readUpdateAndDelete() {
        long id = controller.create(request("Anna", null)).getBody().getId();

        assertEquals("Anna", controller.getById(id).getFirstName());
        assertEquals("Ann", controller.update(id, request("Ann", null, "Family")).getFirstName());
        assertEquals(Arrays.asList("family"), controller.getTags());

        ResponseEntity<Void> deleted = controller.delete(id);
        assertEquals(HttpStatus.NO_CONTENT, deleted.getStatusCode());
        assertThrows(NotFoundException.class, () -> controller.getById(id));
    }

    @Test
    void listPassesTheFilters() {
        controller.create(request("Anna", null, "doctor"));
        controller.create(request("Boris", null));

        assertEquals(2, controller.getAll(null, null).size());
        assertEquals(1, controller.getAll("bor", null).size());
        assertEquals("Anna", controller.getAll(null, "doctor").get(0).getFirstName());
    }

    @Test
    void theJournal() {
        long id = controller.create(request("Anna", null)).getBody().getId();

        ResponseEntity<Interaction> added = controller.addInteraction(id, entry(InteractionType.CALL, "Hi"));
        assertEquals(HttpStatus.CREATED, added.getStatusCode());
        long entryId = added.getBody().getId();
        assertEquals("/contacts/" + id + "/interactions/" + entryId, added.getHeaders().getLocation().toString());
        assertEquals(LocalDate.now(), added.getBody().getHappenedOn());

        List<Interaction> journal = controller.getInteractions(id);
        assertEquals(1, journal.size());

        assertEquals(HttpStatus.NO_CONTENT, controller.deleteInteraction(id, entryId).getStatusCode());
        assertTrue(controller.getInteractions(id).isEmpty());
    }

    @Test
    void csvExportIsAnAttachment() {
        controller.create(request("Анна", null));

        ResponseEntity<byte[]> response = controller.exportCsv();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("text/csv;charset=UTF-8", response.getHeaders().getContentType().toString());
        assertTrue(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)
                .startsWith("attachment; filename=\"contacts-"));
        String csv = new String(response.getBody(), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("\uFEFFid,firstName"), csv);
        assertTrue(csv.contains("1,Анна,"), csv);
    }

    @Test
    void anIdInTheRequestCannotReachTheEntity() {
        // the request class has no id: whatever the JSON says, the database gives the id
        Contact entity = request("Anna", null).toEntity();
        assertNull(entity.getId());
        assertNull(entity.getLastInteraction());
    }

    // ---------------------------------------------------------------- RestExceptionHandler

    private final RestExceptionHandler handler = new RestExceptionHandler();

    private static void assertError(ResponseEntity<Map<String, Object>> response, HttpStatus status, String message) {
        assertEquals(status, response.getStatusCode());
        assertEquals(status.value(), response.getBody().get("status"));
        assertEquals(status.getReasonPhrase(), response.getBody().get("error"));
        assertEquals(message, response.getBody().get("message"));
    }

    @Test
    void exceptionsBecomeJsonErrors() {
        assertError(handler.handleValidation(new ValidationException("firstName is required")),
                HttpStatus.BAD_REQUEST, "firstName is required");
        assertError(handler.handleNotFound(new NotFoundException("Contact with id 5 not found")),
                HttpStatus.NOT_FOUND, "Contact with id 5 not found");
        assertError(handler.handleDuplicate(new DuplicateEmailException("a@b.c")),
                HttpStatus.CONFLICT, "Contact with email a@b.c already exists");
        assertError(handler.handleUnreadable(new HttpMessageNotReadableException("bad", (Throwable) null, null)),
                HttpStatus.BAD_REQUEST, "Request body is not valid JSON for this request");
        assertError(handler.handleTypeMismatch(
                        new MethodArgumentTypeMismatchException("abc", Long.class, "id", null, null)),
                HttpStatus.BAD_REQUEST, "id is not valid: abc");
    }

    @Test
    void interactionRequestCarriesItsFields() {
        InteractionRequest request = entry(InteractionType.MEETING, "Coffee");
        request.setHappenedOn(LocalDate.of(2026, 12, 1));

        Interaction entity = request.toEntity();

        assertEquals(InteractionType.MEETING, entity.getType());
        assertEquals(LocalDate.of(2026, 12, 1), entity.getHappenedOn());
        assertEquals("Coffee", entity.getNote());
        assertNull(entity.getContact());
        assertEquals(InteractionType.MEETING, request.getType());
        assertEquals("Coffee", request.getNote());
        assertEquals(LocalDate.of(2026, 12, 1), request.getHappenedOn());
    }

    @Test
    void contactRequestCarriesItsFields() {
        ContactRequest request = request("Anna", "anna@example.com", "doctor");
        request.setLastName("Smirnova");
        request.setPhone("+375 29 111-22-33");
        request.setOrganization("Clinic");
        request.setNotes("Tuesdays");

        Contact entity = request.toEntity();

        assertEquals("Smirnova", entity.getLastName());
        assertEquals("+375 29 111-22-33", entity.getPhone());
        assertEquals("Clinic", entity.getOrganization());
        assertEquals("Tuesdays", entity.getNotes());
        assertTrue(entity.getTags().contains("doctor"));
        assertEquals("Anna", request.getFirstName());
        assertEquals("Smirnova", request.getLastName());
        assertEquals("anna@example.com", request.getEmail());
        assertEquals("+375 29 111-22-33", request.getPhone());
        assertEquals("Clinic", request.getOrganization());
        assertEquals("Tuesdays", request.getNotes());
        assertEquals(Arrays.asList("doctor"), request.getTags());

        request.setTags(null);
        assertTrue(request.toEntity().getTags().isEmpty());
    }
}
