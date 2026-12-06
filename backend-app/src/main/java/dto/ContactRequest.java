package dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import model.Contact;

import java.util.HashSet;
import java.util.List;

/* Описание (2026): Тело запросов POST / PUT /contacts — только те поля, которые клиенту разрешено задавать.
 * Раньше контроллер принимал саму сущность Contact (SonarCloud S4684, mass assignment): в JSON можно было прислать
 * любое её поле. Теперь id, журнал и lastInteraction из запроса просто не попадают в сущность.
 * Неизменяемый: Jackson вызывает конструктор (@JsonCreator), геттеры и сеттеры не нужны — класс только переносит
 * значения в новую сущность. */
public final class ContactRequest {

    private final String firstName;
    private final String lastName;
    private final String email;
    private final String phone;
    private final String organization;
    private final String notes;
    private final List<String> tags;

    // @JsonProperty names the JSON fields: Java 8 does not keep parameter names in the class file by default
    @JsonCreator
    public ContactRequest(@JsonProperty("firstName") String firstName,
                          @JsonProperty("lastName") String lastName,
                          @JsonProperty("email") String email,
                          @JsonProperty("phone") String phone,
                          @JsonProperty("organization") String organization,
                          @JsonProperty("notes") String notes,
                          @JsonProperty("tags") List<String> tags) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.organization = organization;
        this.notes = notes;
        this.tags = tags;
    }

    // a new, not yet saved Contact with these values; the service checks and cleans them
    public Contact toEntity() {
        Contact contact = new Contact(firstName, lastName, email, phone, organization);
        contact.setNotes(notes);
        contact.setTags(tags == null ? null : new HashSet<>(tags));
        return contact;
    }
}
