package dto;

import model.Contact;

import java.util.HashSet;
import java.util.List;

/* Описание (2026): Тело запросов POST / PUT /contacts — только те поля, которые клиенту разрешено задавать.
 * Раньше контроллер принимал саму сущность Contact (SonarCloud S4684, mass assignment): в JSON можно было прислать
 * любое её поле. Теперь id, журнал и lastInteraction из запроса просто не попадают в сущность. */
public class ContactRequest {

    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String organization;
    private String notes;
    private List<String> tags;

    // a new, not yet saved Contact with these values; the service checks and cleans them
    public Contact toEntity() {
        Contact contact = new Contact(firstName, lastName, email, phone, organization);
        contact.setNotes(notes);
        contact.setTags(tags == null ? null : new HashSet<>(tags));
        return contact;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getOrganization() {
        return organization;
    }

    public void setOrganization(String organization) {
        this.organization = organization;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }
}
