package controller; // или com.example.controller

import dto.ContactRequest;
import dto.InteractionRequest;
import model.Contact;
import model.Interaction;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import service.ContactService;
import service.CsvExporter;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/* Описание (2026): REST API личной CRM (бывший EmployeeController): контакты — список с поиском и фильтром по
 * тегу, чтение, создание, изменение, удаление; список тегов; журнал общения контакта; выгрузка в CSV.
 * Ошибки (400 / 404 / 409) превращает в JSON RestExceptionHandler. */
// @RestController — говорит Спрингу:
// 1. "Я управляю веб-запросами".
// 2. "Мои ответы — это не HTML-страницы, а чистые данные (JSON)".
@RestController
@RequestMapping("/contacts") // Базовый адрес: все запросы будут начинаться с /contacts
public class ContactController {

    // 2026: constructor injection, like in the service (was an @Autowired field)
    private final ContactService contactService;

    @Autowired
    public ContactController(ContactService contactService) {
        this.contactService = contactService;
    }

    // Метод для получения всех (GET запрос)
    // Адрес будет: GET http://localhost:8080/contacts
    // 2026: optional filters - GET /contacts?q=ivan&tag=family
    @GetMapping
    public List<Contact> getAll(@RequestParam(name = "q", required = false) String text,
                                @RequestParam(name = "tag", required = false) String tag) {
        return contactService.searchContacts(text, tag);
    }

    // Метод для получения одного по ID (GET запрос)
    // Адрес будет: GET http://localhost:8080/contacts/5
    // {id} — это переменная часть пути
    @GetMapping("/{id}")
    public Contact getById(@PathVariable Long id) {
        return contactService.getContactById(id);
    }

    // Метод для создания контакта (POST запрос)
    // @RequestBody — значит "Возьми данные контакта из тела запроса (JSON)"
    // 201 Created + Location: /contacts/{id} + the saved contact (REST convention for creation).
    // Wrong data -> 400, repeated email -> 409 (see RestExceptionHandler).
    // 2026 (CRM): the body is a ContactRequest, not the entity (SonarCloud S4684) - an "id" in the JSON is ignored
    @PostMapping
    public ResponseEntity<Contact> create(@RequestBody ContactRequest request) {
        Contact saved = contactService.createContact(request.toEntity());
        return ResponseEntity.created(URI.create("/contacts/" + saved.getId())).body(saved);
    }

    // 2026 (CRM): replaces all the fields of the contact; the journal is not touched
    @PutMapping("/{id}")
    public Contact update(@PathVariable Long id, @RequestBody ContactRequest request) {
        return contactService.updateContact(id, request.toEntity());
    }

    // 2026 (CRM): 204 No Content; the tags and the journal go with the contact
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        contactService.deleteContact(id);
        return ResponseEntity.noContent().build();
    }

    // 2026 (CRM): the tags in use - the page fills its filter with them
    @GetMapping("/tags")
    public List<String> getTags() {
        return contactService.getAllTags();
    }

    // 2026 (CRM): all the contacts as a CSV file (a backup that opens in Excel); the browser saves it as a file
    @GetMapping("/export.csv")
    public ResponseEntity<byte[]> exportCsv() {
        byte[] csv = CsvExporter.toCsv(contactService.searchContacts(null, null)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"contacts-" + LocalDate.now() + ".csv\"")
                .body(csv);
    }

    // ---------------------------------------------------------------- 2026 (CRM): the journal of a contact

    @GetMapping("/{id}/interactions")
    public List<Interaction> getInteractions(@PathVariable Long id) {
        return contactService.getInteractions(id);
    }

    @PostMapping("/{id}/interactions")
    public ResponseEntity<Interaction> addInteraction(@PathVariable Long id, @RequestBody InteractionRequest request) {
        Interaction saved = contactService.addInteraction(id, request.toEntity());
        return ResponseEntity.created(URI.create("/contacts/" + id + "/interactions/" + saved.getId())).body(saved);
    }

    @DeleteMapping("/{id}/interactions/{interactionId}")
    public ResponseEntity<Void> deleteInteraction(@PathVariable Long id, @PathVariable Long interactionId) {
        contactService.deleteInteraction(id, interactionId);
        return ResponseEntity.noContent().build();
    }
}
