package model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import java.time.LocalDate;

/* Описание (2026): Запись журнала общения с контактом (таблица interactions): тип (звонок, сообщение, встреча,
 * другое), дата и заметка. Много записей у одного контакта — @ManyToOne на стороне записи, внешний ключ
 * contact_id. */
@Entity
@Table(name = "interactions")
public class Interaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // the owner of the relation: this column holds the foreign key. LAZY - a journal entry does not need the whole
    // contact; @JsonIgnore - the entry is always read through its contact (/contacts/{id}/interactions).
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contact_id", nullable = false)
    private Contact contact;

    // STRING, not the default ORDINAL: the table holds "CALL", and a new value in the middle of the enum does not
    // silently change the meaning of the old rows
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private InteractionType type;

    // "2026-12-06" in JSON. Without the pattern plain Spring (unlike Spring Boot) writes a LocalDate as [2026,12,6]
    @JsonFormat(pattern = "yyyy-MM-dd")
    @Column(name = "happened_on", nullable = false)
    private LocalDate happenedOn;

    @Column(name = "note", length = 2000)
    private String note;

    public Interaction() {
    }

    public Interaction(InteractionType type, LocalDate happenedOn, String note) {
        this.type = type;
        this.happenedOn = happenedOn;
        this.note = note;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Contact getContact() {
        return contact;
    }

    public void setContact(Contact contact) {
        this.contact = contact;
    }

    public InteractionType getType() {
        return type;
    }

    public void setType(InteractionType type) {
        this.type = type;
    }

    public LocalDate getHappenedOn() {
        return happenedOn;
    }

    public void setHappenedOn(LocalDate happenedOn) {
        this.happenedOn = happenedOn;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
