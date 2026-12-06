package model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.hibernate.annotations.Formula;

import javax.persistence.CascadeType;
import javax.persistence.CollectionTable;
import javax.persistence.Column;
import javax.persistence.ElementCollection;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.OneToMany;
import javax.persistence.OrderBy;
import javax.persistence.Table;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/* Описание (2026): Сущность «контакт» личной CRM (таблица contacts) — бывший Employee. Обязательно только имя;
 * email необязательный, но уникальный. Теги — отдельная таблица contact_tags (@ElementCollection), журнал
 * общения — сущность Interaction (@OneToMany). Её же Jackson отдаёт в JSON. */
// @Entity — Самая важная аннотация.
// Она говорит Hibernate-у: "Этот класс — не просто Java-код, это проекция строки в базе данных".
@Entity

// @Table — Говорит: "В базе данных таблица называется 'contacts'".
// Если не написать, он будет искать таблицу с именем класса "Contact".
@Table(name = "contacts")
public class Contact {

    // @Id — Говорит: "Это поле — уникальный ключ (Primary Key)".
    // Без него Hibernate не поймет, как отличать контакты друг от друга.
    @Id
    // @GeneratedValue — Говорит: "Не проси меня придумывать ID вручную (1, 2, 3...).
    // Пусть база данных сама генерирует следующий номер (Auto Increment)".
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // @Column — Настройка колонки.
    // nullable = false — значит поле "Имя" не может быть пустым (NOT NULL в SQL).
    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    // 2026: optional now - a contact is often known by the first name only
    @Column(name = "last_name", length = 100)
    private String lastName;

    // unique = true — значит email не может повторяться у двух разных людей.
    // 2026: optional now (NULL is allowed many times by a unique column in PostgreSQL)
    @Column(name = "email", unique = true)
    private String email;

    // 2026: the fields of the CRM (the old "department" and "salary" made sense only for a company's staff)
    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "organization")
    private String organization;

    @Column(name = "notes", length = 4000)
    private String notes;

    // 2026: tags instead of a status - "family", "doctor", "work"... A set of strings in its own table
    // contact_tags (contact_id, tag); @OrderBy keeps them sorted when they are read back. EAGER: the list shows
    // them for every contact.
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "contact_tags", joinColumns = @JoinColumn(name = "contact_id"))
    @Column(name = "tag", length = 50)
    @OrderBy
    private Set<String> tags = new TreeSet<>();

    // 2026: the journal of the contact. mappedBy - the foreign key lives in Interaction.contact;
    // cascade + orphanRemoval - deleting a contact deletes its journal. Not in the JSON of the contact:
    // the journal has its own endpoint GET /contacts/{id}/interactions.
    @JsonIgnore
    @OneToMany(mappedBy = "contact", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Interaction> interactions = new ArrayList<>();

    // 2026: the date of the latest entry of the journal, calculated by the database on every read (@Formula is
    // read-only SQL). The list shows "last contact: 3 days ago" without loading the journals.
    @Formula("(select max(i.happened_on) from interactions i where i.contact_id = id)")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @JsonFormat(pattern = "yyyy-MM-dd") // "2026-12-06", not [2026,12,6] (see Interaction.happenedOn)
    private LocalDate lastInteraction;

    // --- ОБЯЗАТЕЛЬНО ДЛЯ HIBERNATE ---

    // 1. Пустой конструктор (No-Args Constructor)
    // Hibernate использует его, чтобы создать объект, когда читает данные из базы.
    // Если его не будет — получишь ошибку.
    public Contact() {
    }

    // 2. Конструктор с полями (для нашего удобства, чтобы создавать новые контакты)
    public Contact(String firstName, String lastName, String email, String phone, String organization) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.organization = organization;
    }

    // 3. Геттеры и Сеттеры
    // Hibernate не лезет в поля напрямую (private), он использует эти методы.
    // В IntelliJ IDEA их можно сгенерировать: Правая кнопка -> Generate -> Getter and Setter -> Выбрать всё.

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public Set<String> getTags() {
        return tags;
    }

    public void setTags(Set<String> tags) {
        this.tags = tags == null ? new TreeSet<>() : tags;
    }

    public List<Interaction> getInteractions() {
        return interactions;
    }

    public LocalDate getLastInteraction() {
        return lastInteraction;
    }
}
